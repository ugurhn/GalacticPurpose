package com.galacticpurpose.item;

import com.galacticpurpose.network.ClientSoundEventPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure energy-rate rules and runtime RF consumption helpers for active situational armor suits.
 *
 * <p>Armor shields draw power exclusively from the equipped Chestplate core (500,000 RF capacity)
 * and automatically pull backup power from charged energy cells in the player's inventory while
 * an external hazard is actively threatening the player (0 RF/t when sheltered or on Sanctuary).
 */
public final class SuitEnergyHelper {
	public static final long SUIT_CAPACITY = 500_000L;
	public static final long SUIT_MAX_IO = 8_000L;
	private static final long ALERT_COOLDOWN_TICKS = 60L;
	private static final Map<UUID, Long> LAST_DEPLETED_ALERT_TICK = new ConcurrentHashMap<>();

	public enum HazardMode {
		OVERWORLD_CRITICAL(25L),
		OVERWORLD_TERMINAL(50L),
		MARS_CME_STORM(60L),
		EXOPLANET_THERMAL(75L),
		EXOPLANET_PRESSURE(85L);

		private final long rfPerTick;

		HazardMode(long rfPerTick) {
			this.rfPerTick = rfPerTick;
		}

		public long rfPerTick() {
			return this.rfPerTick;
		}
	}

	private SuitEnergyHelper() {
	}

	/**
	 * Evaluates instantaneous drain per tick (RF/t) for a hazard mode.
	 * Returns 0 RF/t when inactive or when the player is safely sheltered / on Sanctuary.
	 */
	public static long evaluateDrainPerTick(HazardMode mode, boolean hazardActive, boolean shelteredOrSafe) {
		if (mode == null || !hazardActive || shelteredOrSafe) {
			return 0L;
		}
		return mode.rfPerTick();
	}

	/**
	 * Evaluates total RF required for one hazard check interval.
	 */
	public static long computeIntervalCost(
		HazardMode mode,
		boolean hazardActive,
		boolean shelteredOrSafe,
		int intervalTicks
	) {
		long perTick = evaluateDrainPerTick(mode, hazardActive, shelteredOrSafe);
		return perTick <= 0L ? 0L : perTick * Math.max(1, intervalTicks);
	}

	/**
	 * Returns stored RF in the equipped Chestplate if it is a Galactic Purpose suit piece.
	 */
	public static long getChestplateEnergy(LivingEntity entity) {
		if (entity == null) {
			return 0L;
		}
		ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof SituationalArmorItem)) {
			return 0L;
		}
		return SimpleEnergyItem.getStoredEnergyUnchecked(chest);
	}

	/**
	 * Non-mutating check indicating whether the player currently has enough RF in chestplate + inventory cells
	 * to sustain one check interval of the given hazard mode.
	 */
	public static boolean hasAnyAvailableShieldPower(Player player, HazardMode mode, int intervalTicks) {
		if (player == null) {
			return false;
		}
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof SituationalArmorItem)) {
			return false;
		}
		long cost = computeIntervalCost(mode, true, false, intervalTicks);
		if (cost <= 0L) {
			return true;
		}
		long available = SimpleEnergyItem.getStoredEnergyUnchecked(chest);
		if (available >= cost) {
			return true;
		}
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty() || stack.getItem() instanceof SituationalArmorItem) {
				continue;
			}
			if (stack.getItem() instanceof CreativeEnergyCellItem) {
				return true;
			}
			if (stack.getItem() instanceof SimpleEnergyItem sei) {
				available += sei.getStoredEnergy(stack);
				if (available >= cost) {
					return true;
				}
			} else if (stack.getItem() instanceof ExpeditionBackpackItem bp && bp.feedsSuitEnergy()) {
				var bagItems = ExpeditionBackpackItem.loadContents(stack, bp.slotCount());
				for (ItemStack inner : bagItems) {
					if (inner.isEmpty() || inner.getItem() instanceof SituationalArmorItem) {
						continue;
					}
					if (inner.getItem() instanceof CreativeEnergyCellItem) {
						return true;
					}
					if (inner.getItem() instanceof SimpleEnergyItem sei) {
						available += sei.getStoredEnergy(inner);
						if (available >= cost) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	/**
	 * Consumes RF for an active hazard interval, pulling first from the equipped Chestplate core
	 * and topping up automatically from inventory energy cells if the core lacks enough charge.
	 *
	 * @return true if the suit had enough RF to power the shield; false if energy is exhausted
	 */
	public static boolean tryConsumeShieldEnergy(Player player, HazardMode mode, int intervalTicks) {
		if (player == null) {
			return false;
		}
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof SituationalArmorItem)) {
			return false;
		}
		long cost = computeIntervalCost(mode, true, false, intervalTicks);
		if (cost <= 0L) {
			return true;
		}

		long chestRf = SimpleEnergyItem.getStoredEnergyUnchecked(chest);
		if (chestRf < cost) {
			long targetPull = Math.min(SUIT_CAPACITY - chestRf, Math.max(cost - chestRf, cost * 20L));
			long pulled = pullFromInventoryCells(player, targetPull);
			if (pulled > 0L) {
				chestRf = Math.min(SUIT_CAPACITY, chestRf + pulled);
				SimpleEnergyItem.setStoredEnergyUnchecked(chest, chestRf);
			}
		}

		if (chestRf < cost) {
			return false;
		}
		SimpleEnergyItem.setStoredEnergyUnchecked(chest, chestRf - cost);
		return true;
	}

	private static long pullFromInventoryCells(Player player, long maxPull) {
		if (maxPull <= 0L) {
			return 0L;
		}
		Inventory inv = player.getInventory();
		long pulledTotal = 0L;
		InventoryStorage invStorage = null;

		for (int i = 0; i < inv.getContainerSize() && pulledTotal < maxPull; i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty() || stack.getItem() instanceof SituationalArmorItem) {
				continue;
			}
			long needed = maxPull - pulledTotal;
			if (stack.getItem() instanceof CreativeEnergyCellItem) {
				pulledTotal += needed;
				continue;
			}
			if (stack.getItem() instanceof SimpleEnergyItem sei) {
				long stored = sei.getStoredEnergy(stack);
				long move = Math.min(stored, needed);
				if (move > 0L) {
					sei.setStoredEnergy(stack, stored - move);
					pulledTotal += move;
				}
				continue;
			}
			if (stack.getItem() instanceof ExpeditionBackpackItem bp && bp.feedsSuitEnergy()) {
				var bagItems = ExpeditionBackpackItem.loadContents(stack, bp.slotCount());
				boolean bagChanged = false;
				for (int j = 0; j < bagItems.size() && pulledTotal < maxPull; j++) {
					ItemStack inner = bagItems.get(j);
					if (inner.isEmpty() || inner.getItem() instanceof SituationalArmorItem) {
						continue;
					}
					long rem = maxPull - pulledTotal;
					if (inner.getItem() instanceof CreativeEnergyCellItem) {
						pulledTotal += rem;
						continue;
					}
					if (inner.getItem() instanceof SimpleEnergyItem sei) {
						long stored = sei.getStoredEnergy(inner);
						long move = Math.min(stored, rem);
						if (move > 0L) {
							sei.setStoredEnergy(inner, stored - move);
							pulledTotal += move;
							bagChanged = true;
						}
					}
				}
				if (bagChanged) {
					ExpeditionBackpackItem.saveContents(stack, bagItems);
				}
				continue;
			}
			if (!player.level().isClientSide) {
				if (invStorage == null) {
					invStorage = InventoryStorage.of(inv, null);
				}
				ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(invStorage.getSlot(i));
				EnergyStorage cellEnergy = EnergyStorage.ITEM.find(stack, ctx);
				if (cellEnergy != null && cellEnergy.supportsExtraction()) {
					try (Transaction tx = Transaction.openOuter()) {
						long extracted = cellEnergy.extract(needed, tx);
						if (extracted > 0L) {
							tx.commit();
							pulledTotal += extracted;
						}
					}
				}
			}
		}
		return pulledTotal;
	}

	/**
	 * Alerts a survival player on the action bar (rate-limited) when their equipped suit shield runs dry.
	 */
	public static void notifyShieldDepleted(ServerPlayer player, long gameTime) {
		if (player == null) {
			return;
		}
		long prev = LAST_DEPLETED_ALERT_TICK.getOrDefault(player.getUUID(), Long.MIN_VALUE);
		if (gameTime - prev < ALERT_COOLDOWN_TICKS) {
			return;
		}
		LAST_DEPLETED_ALERT_TICK.put(player.getUUID(), gameTime);
		player.displayClientMessage(
			Component.translatable("message.galacticpurpose.suit_energy_depleted")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
			true
		);
		ServerPlayNetworking.send(
			player,
			new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.55f, 1.15f)
		);
	}
}
