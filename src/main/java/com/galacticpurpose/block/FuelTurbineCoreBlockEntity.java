package com.galacticpurpose.block;

import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * 3x3x3 Multiblock Planetary Fuel Turbine Generator:
 * Converts planetary spacecraft fuels & exotic bio-fuel into massive continuous RF output!
 * - Refined Kerosene Cell (Earth): 220 RF/t for 40s (176 kRF)
 * - Exotic Bio-Fuel (Mars): 320 RF/t for 25s (160 kRF)
 * - Starship Fuel Cell (Mars): 600 RF/t for 45s (540 kRF)
 * - Plasma Fuel Cell (Erebus): 1,600 RF/t for 60s (1.92 MRF)
 * - Aether Fuel Cell (Sanctuary): 4,000 RF/t for 75s (6.0 MRF)
 */
public class FuelTurbineCoreBlockEntity extends BlockEntity {
	public static final long CAPACITY = 4_000_000L;
	public static final long MAX_EXTRACT = 25_000L;

	public record FuelSpec(long rfPerTick, int durationTicks) {
	}

	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, 0L, MAX_EXTRACT) {
		@Override
		protected void onFinalCommit() {
			FuelTurbineCoreBlockEntity.this.setChanged();
		}
	};

	private boolean structureValid = false;
	private long activeRfPerTick = 0L;
	private int remainingBurnTicks = 0;

	public FuelTurbineCoreBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FUEL_TURBINE_CORE, pos, state);
	}

	public static FuelSpec fuelSpecFor(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		if (stack.is(ModItems.REFINED_KEROSENE_CELL)) return new FuelSpec(220L, 800);
		if (stack.is(ModItems.EXOTIC_BIO_FUEL)) return new FuelSpec(320L, 500);
		if (stack.is(ModItems.STARSHIP_FUEL_CELL)) return new FuelSpec(600L, 900);
		if (stack.is(ModItems.PLASMA_FUEL_CELL)) return new FuelSpec(1_600L, 1_200);
		if (stack.is(ModItems.AETHER_FUEL_CELL)) return new FuelSpec(4_000L, 1_500);
		return null;
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public boolean isStructureValid() {
		return this.structureValid;
	}

	public long activeRfPerTick() {
		return this.remainingBurnTicks > 0 ? this.activeRfPerTick : 0L;
	}

	public int remainingBurnSeconds() {
		return (this.remainingBurnTicks + 19) / 20;
	}

	public boolean tryInsertFuel(ItemStack stack, boolean consumeAll) {
		FuelSpec spec = fuelSpecFor(stack);
		if (spec == null) {
			return false;
		}
		int maxToUse = consumeAll ? Math.min(stack.getCount(), 8) : 1;
		if (this.remainingBurnTicks > 0 && this.activeRfPerTick != spec.rfPerTick()) {
			// Upgrade or average into new higher-grade fuel smoothly without wasting remaining energy
			long leftoverRf = this.activeRfPerTick * this.remainingBurnTicks;
			long addedRf = spec.rfPerTick() * spec.durationTicks() * maxToUse;
			this.activeRfPerTick = Math.max(this.activeRfPerTick, spec.rfPerTick());
			this.remainingBurnTicks = (int) Math.min(20_000L, (leftoverRf + addedRf) / Math.max(1L, this.activeRfPerTick));
		} else {
			this.activeRfPerTick = spec.rfPerTick();
			this.remainingBurnTicks = Math.min(20_000, this.remainingBurnTicks + spec.durationTicks() * maxToUse);
		}
		stack.shrink(maxToUse);
		this.setChanged();
		return true;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FuelTurbineCoreBlockEntity turbine) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		if (sl.getGameTime() % 20L == 0L) {
			turbine.structureValid = PowerMultiblockValidator.validateFuelTurbine(sl, pos).valid();
		}

		boolean burning = false;
		if (turbine.structureValid && turbine.remainingBurnTicks > 0 && turbine.energyStorage.amount < CAPACITY) {
			turbine.remainingBurnTicks--;
			turbine.energyStorage.amount = Math.min(CAPACITY, turbine.energyStorage.amount + turbine.activeRfPerTick);
			burning = true;
			if (turbine.remainingBurnTicks <= 0) {
				turbine.activeRfPerTick = 0L;
			}
			turbine.setChanged();
		}

		if (state.getValue(FuelTurbineCoreBlock.LIT) != burning) {
			sl.setBlock(pos, state.setValue(FuelTurbineCoreBlock.LIT, burning), Block.UPDATE_CLIENTS);
		}

		if (turbine.energyStorage.amount > 0L) {
			for (Direction dir : Direction.values()) {
				if (dir == Direction.UP) {
					continue;
				}
				EnergyStorage neighbor = EnergyStorage.SIDED.find(sl, pos.relative(dir), dir.getOpposite());
				if (neighbor != null && neighbor.supportsInsertion()) {
					EnergyStorageUtil.move(turbine.energyStorage, neighbor, MAX_EXTRACT, null);
					if (turbine.energyStorage.amount <= 0L) {
						break;
					}
				}
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putLong("BurnRf", this.activeRfPerTick);
		tag.putInt("BurnTicks", this.remainingBurnTicks);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		this.activeRfPerTick = Math.max(0L, tag.getLong("BurnRf"));
		this.remainingBurnTicks = Math.max(0, tag.getInt("BurnTicks"));
	}
}
