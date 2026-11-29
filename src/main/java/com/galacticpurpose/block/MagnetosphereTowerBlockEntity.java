package com.galacticpurpose.block;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.terraforming.MarsMagnetosphereRules;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Dual-mode Martian Magnetosphere Generator:
 * - Standalone Mode (anywhere on Mars, 320 RF/t): projects a 96-block Local Base Magnetic Dome
 *   blocking ALL CME storm radiation, storm fog, and storm audio around your base!
 * - Full 7x9x7 Multiblock Spire Mode (500 RF/t, Assembler-buildable): locks one of Mars's 6
 *   Global Dipole Sectors AND projects a 140-block glowing orbital plasma sky-beam!
 */
public class MagnetosphereTowerBlockEntity extends BlockEntity {
	public static final long CAPACITY = 4_000_000L;
	public static final long LOCAL_COST_PER_TICK = 320L;
	public static final long SPIRE_COST_PER_TICK = 500L;
	public static final long COST_PER_TICK = SPIRE_COST_PER_TICK;

	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, 250_000L, 0L) {
		@Override
		protected void onFinalCommit() {
			MagnetosphereTowerBlockEntity.this.setChanged();
		}
	};

	private boolean active = false;
	private boolean spireComplete = false;
	private boolean validatedOnce = false;

	public MagnetosphereTowerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MAGNETOSPHERE_TOWER, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public boolean isActive() {
		return this.active;
	}

	public boolean isSpireComplete() {
		return this.spireComplete;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, MagnetosphereTowerBlockEntity tower) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		boolean onMars = SpaceCompatManager.get().isMars(sl);
		boolean prevSpire = tower.spireComplete;
		boolean prevActive = tower.active;

		if (!tower.validatedOnce || sl.getGameTime() % 20L == 0L) {
			tower.validatedOnce = true;
			tower.spireComplete = PowerMultiblockValidator.validateMagnetosphereSpire(sl, pos).valid();
		}

		int sector = onMars ? MarsMagnetosphereRules.sectorIndexForPos(pos.getX(), pos.getZ()) : -1;
		long cost = tower.spireComplete ? SPIRE_COST_PER_TICK : LOCAL_COST_PER_TICK;

		boolean lit = false;
		if (onMars && tower.energyStorage.amount >= cost) {
			tower.energyStorage.amount -= cost;
			lit = true;
			MarsTerraformingState mars = MarsTerraformingState.get(sl);
			// Every powered Magnetosphere unit continuously projects a 96m local CME-free dome around itself!
			mars.heartbeatLocalMagnetosphereDome(pos, sl.getGameTime());
			// Only a full 7x9x7 Multiblock Spire inside a dipole sector locks that Global Sector!
			if (tower.spireComplete && sector >= 0 && (mars.magnetosphereMask() & (1 << sector)) == 0) {
				mars.activateMagnetosphereSector(sl, sector);
			}
			tower.setChanged();
		}
		tower.active = lit;
		if (state.getValue(MagnetosphereTowerBlock.LIT) != lit) {
			sl.setBlock(pos, state.setValue(MagnetosphereTowerBlock.LIT, lit), Block.UPDATE_CLIENTS);
		}
		if (prevSpire != tower.spireComplete || prevActive != tower.active) {
			sl.sendBlockUpdated(pos, sl.getBlockState(pos), sl.getBlockState(pos), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putBoolean("Active", this.active);
		tag.putBoolean("SpireComplete", this.spireComplete);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		this.active = tag.getBoolean("Active");
		this.spireComplete = tag.getBoolean("SpireComplete");
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
