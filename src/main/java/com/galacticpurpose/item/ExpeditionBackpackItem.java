package com.galacticpurpose.item;

import com.galacticpurpose.menu.ExpeditionBackpackMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.List;

/**
 * 3-Tier Astronaut Expedition Backpack storing items in vanilla 1.21.1 DataComponents.CONTAINER:
 * - Tier 1 (Overworld): 27 slots (3x9)
 * - Tier 2 (Mars): 45 slots (5x9) + Automatic Suit RF Power Cell Feeding
 * - Tier 3 (Ark Quantum): 54 slots (6x9) + Automatic Suit RF Feeding + Fire/Lava Proof
 */
public class ExpeditionBackpackItem extends Item {
	public static final int OFFHAND_SLOT = -1;
	public static final int NO_BACKPACK = Integer.MIN_VALUE;

	private final int tier;
	private final int rows;
	private final boolean feedsSuitEnergy;

	public ExpeditionBackpackItem(int tier, int rows, boolean feedsSuitEnergy, Properties properties) {
		super(properties);
		this.tier = tier;
		this.rows = rows;
		this.feedsSuitEnergy = feedsSuitEnergy;
	}

	public int tier() {
		return this.tier;
	}

	public int rows() {
		return this.rows;
	}

	public int slotCount() {
		return this.rows * 9;
	}

	public boolean feedsSuitEnergy() {
		return this.feedsSuitEnergy;
	}

	public static boolean isDisallowedInside(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (stack.getItem() instanceof ExpeditionBackpackItem) {
			return true;
		}
		return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock;
	}

	public static NonNullList<ItemStack> loadContents(ItemStack backpack, int slotCount) {
		NonNullList<ItemStack> items = NonNullList.withSize(slotCount, ItemStack.EMPTY);
		ItemContainerContents container = backpack.get(DataComponents.CONTAINER);
		if (container != null) {
			container.copyInto(items);
		}
		return items;
	}

	public static void saveContents(ItemStack backpack, NonNullList<ItemStack> items) {
		backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
	}

	public static ItemStack resolveStackAtSlot(Player player, int lockedSlot) {
		if (player == null) {
			return ItemStack.EMPTY;
		}
		if (lockedSlot == OFFHAND_SLOT) {
			return player.getOffhandItem();
		}
		Inventory inv = player.getInventory();
		if (lockedSlot >= 0 && lockedSlot < inv.items.size()) {
			return inv.items.get(lockedSlot);
		}
		return ItemStack.EMPTY;
	}

	/**
	 * Finds the highest-tier Expedition Backpack carried in offhand or main inventory for the [B] hotkey.
	 */
	public static int findBestBackpackSlot(Player player) {
		if (player == null) {
			return NO_BACKPACK;
		}
		int bestSlot = NO_BACKPACK;
		int bestTier = -1;
		ItemStack off = player.getOffhandItem();
		if (off.getItem() instanceof ExpeditionBackpackItem bp) {
			bestSlot = OFFHAND_SLOT;
			bestTier = bp.tier();
		}
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.items.size(); i++) {
			ItemStack st = inv.items.get(i);
			if (st.getItem() instanceof ExpeditionBackpackItem bp && bp.tier() > bestTier) {
				bestTier = bp.tier();
				bestSlot = i;
			}
		}
		return bestSlot;
	}

	public static boolean openAtSlot(ServerPlayer player, int lockedSlot) {
		ItemStack stack = resolveStackAtSlot(player, lockedSlot);
		if (!(stack.getItem() instanceof ExpeditionBackpackItem)) {
			return false;
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.85f, 1.12f);
		Component title = stack.getHoverName();
		player.openMenu(new ExtendedScreenHandlerFactory<Integer>() {
			@Override
			public Integer getScreenOpeningData(ServerPlayer sp) {
				return lockedSlot;
			}

			@Override
			public Component getDisplayName() {
				return title;
			}

			@Override
			public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player p) {
				return new ExpeditionBackpackMenu(syncId, inv, lockedSlot);
			}
		});
		return true;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			int slot = hand == InteractionHand.OFF_HAND ? OFFHAND_SLOT : player.getInventory().selected;
			openAtSlot(sp, slot);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		NonNullList<ItemStack> items = loadContents(stack, slotCount());
		int used = 0;
		for (ItemStack s : items) {
			if (!s.isEmpty()) {
				used++;
			}
		}
		tooltip.add(Component.translatable("tooltip.galacticpurpose.backpack_capacity", used, slotCount())
			.withStyle(ChatFormatting.AQUA));
		if (this.feedsSuitEnergy) {
			tooltip.add(Component.translatable("tooltip.galacticpurpose.backpack_suit_feed")
				.withStyle(ChatFormatting.GREEN));
		}
		if (this.tier >= 3) {
			tooltip.add(Component.translatable("tooltip.galacticpurpose.backpack_fireproof")
				.withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		tooltip.add(Component.translatable("tooltip.galacticpurpose.backpack_hotkey_hint")
			.withStyle(ChatFormatting.GRAY));
	}
}
