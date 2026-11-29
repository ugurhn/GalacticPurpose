package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.stellar.EarthWorldTerraformer;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarStage;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Powered by RF & Sanctuary catalysts to accelerate Overworld rehabilitation once a newborn star is ignited.
 */
public class ArkBiosphereCoreBlockEntity extends BlockEntity {
	public static final long CAPACITY = 1_000_000L;
	public static final long MAX_INSERT = 25_000L;
	public static final long RF_PER_TICK = 1_500L;
	public static final double RESTORATION_PER_TICK = 12.5;
	public static final int WORK_RADIUS = 20;

	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_INSERT, 0L) {
		@Override
		protected void onFinalCommit() {
			ArkBiosphereCoreBlockEntity.this.setChanged();
		}
	};

	private int boostTicksRemaining = 0;

	public ArkBiosphereCoreBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ARK_BIOSPHERE_CORE, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public long storedRf() {
		return this.energyStorage.amount;
	}

	public void addEnergyForTesting(long amount) {
		this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, this.energyStorage.amount + amount));
		this.setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ArkBiosphereCoreBlockEntity be) {
		if (!(level instanceof ServerLevel sl) || !sl.dimension().equals(Level.OVERWORLD)) {
			return;
		}
		StellarEngineeringState stellar = StellarEngineeringState.get(sl.getServer());
		if (stellar.stage() != StellarStage.NEW_STAR_IGNITED || be.energyStorage.amount < RF_PER_TICK) {
			if (state.getValue(ArkBiosphereCoreBlock.LIT)) {
				sl.setBlock(pos, state.setValue(ArkBiosphereCoreBlock.LIT, false), Block.UPDATE_CLIENTS);
			}
			return;
		}

		be.energyStorage.amount -= RF_PER_TICK;
		double speedMul = be.boostTicksRemaining > 0 ? 2.5 : 1.0;
		if (be.boostTicksRemaining > 0) {
			be.boostTicksRemaining--;
		}
		be.setChanged();

		if (!state.getValue(ArkBiosphereCoreBlock.LIT)) {
			sl.setBlock(pos, state.setValue(ArkBiosphereCoreBlock.LIT, true), Block.UPDATE_CLIENTS);
		}

		int ops = be.boostTicksRemaining > 0 ? 4 : 2;
		for (int i = 0; i < ops; i++) {
			int rx = pos.getX() + sl.random.nextInt(WORK_RADIUS * 2 + 1) - WORK_RADIUS;
			int rz = pos.getZ() + sl.random.nextInt(WORK_RADIUS * 2 + 1) - WORK_RADIUS;
			EarthWorldTerraformer.tryRehabilitateAt(sl, new BlockPos(rx, pos.getY(), rz), sl.random);
		}

		if (sl.getGameTime() % 8L == 0L) {
			sl.sendParticles(
				ParticleTypes.HAPPY_VILLAGER,
				pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
				3, 0.45, 0.3, 0.45, 0.02
			);
		}

		stellar.addRestorationPoints(RESTORATION_PER_TICK * speedMul, sl.getServer());
	}

	public boolean tryConsumeCatalystOrCharge(ItemStack stack, Player player) {
		return tryConsumeCatalystOrCharge(stack, player, InteractionHand.MAIN_HAND);
	}

	public boolean tryConsumeCatalystOrCharge(ItemStack stack, Player player, InteractionHand hand) {
		if (stack.isEmpty() || !(this.level instanceof ServerLevel sl)) {
			return false;
		}
		EnergyStorage itemEnergy = EnergyStorage.ITEM.find(stack, ContainerItemContext.forPlayerInteraction(player, hand));
		if (itemEnergy != null && itemEnergy.supportsExtraction() && this.energyStorage.amount < CAPACITY) {
			long moved = EnergyStorageUtil.move(itemEnergy, this.energyStorage, MAX_INSERT * 4L, null);
			if (moved > 0L) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.biosphere_charged", moved, this.energyStorage.amount)
						.withStyle(ChatFormatting.AQUA),
					true
				);
				return true;
			}
		}
		boolean isCatalyst = stack.is(ModItems.AETHERIUM_CRYSTAL)
			|| stack.is(ModBlocks.SANCTUARY_BLOSSOM.asItem())
			|| stack.is(ModItems.AETHER_FRUIT);
		if (isCatalyst && StellarEngineeringState.get(sl.getServer()).stage() == StellarStage.NEW_STAR_IGNITED) {
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
			// Catalysts supercharge powered restoration rate (2.5x) rather than bypassing RF requirements!
			this.boostTicksRemaining = Math.min(2400, this.boostTicksRemaining + 400);
			this.setChanged();
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.biosphere_catalyst_applied")
					.withStyle(ChatFormatting.GREEN),
				true
			);
			return true;
		}
		return false;
	}

	public void reportStatus(Player player) {
		if (!(this.level instanceof ServerLevel sl)) {
			return;
		}
		StellarEngineeringState stellar = StellarEngineeringState.get(sl.getServer());
		int pct = Math.round(stellar.earthRestorationProgress() * 100.0f);
		player.displayClientMessage(
			Component.translatable("message.galacticpurpose.biosphere_status", pct, this.energyStorage.amount / 1_000L, CAPACITY / 1_000L)
				.withStyle(stellar.stage() == StellarStage.EARTH_SELF_SUSTAINING ? ChatFormatting.GREEN : ChatFormatting.AQUA),
			true
		);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putInt("BoostTicks", this.boostTicksRemaining);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		this.boostTicksRemaining = Math.max(0, tag.getInt("BoostTicks"));
	}
}
