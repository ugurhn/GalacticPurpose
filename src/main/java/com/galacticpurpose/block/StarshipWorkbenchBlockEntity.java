package com.galacticpurpose.block;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.item.CreativeEnergyCellItem;
import com.galacticpurpose.item.StarshipFuelCellItem;
import com.galacticpurpose.menu.StarshipWorkbenchMenu;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.progression.MissionProgress;
import com.galacticpurpose.progression.PlayerProgressionState;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModParticles;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyItem;
import team.reborn.energy.api.base.SimpleEnergyStorage;

import java.util.List;

/**
 * Controller BlockEntity for the 9x6x9 Multiblock Starship Shipyard (Drydock Gantry):
 * - Stores 8 spacecraft modules + Slot 8 RF Power Cell intake + 250,000 RF capacitor
 * - Accepts RF directly on all 6 console faces AND along the entire 9x9 Shipyard deck rim!
 * - Executes an 8-second (160-tick) 4-phase holographic & 4-beam gantry laser-welding spectacle
 *   with live 3D progressive Horizon Lander assembly, sparks, steam venting, and layered audio!
 * - Automatically repairs hull integrity & recharges RF of any Horizon Lander parked on its drydock pad!
 */
public class StarshipWorkbenchBlockEntity extends BlockEntity
	implements Container, ExtendedScreenHandlerFactory<BlockPos> {

	public static final int SLOT_COUNT = 9; // 0..7 ship modules, 8 = Power Cell intake
	public static final int POWER_SLOT = 8;
	public static final long CAPACITY = 250_000L;
	public static final long MAX_INSERT = 10_000L;
	public static final long FABRICATION_RF_COST = 100_000L;
	public static final int FABRICATION_TICKS = 160; // 8-second 4-stage 3D laser-welding spectacle

	private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_INSERT, 0L) {
		@Override
		protected void onFinalCommit() {
			StarshipWorkbenchBlockEntity.this.setChanged();
		}
	};

	private boolean multiblockValid = false;
	private boolean bayOccupied = false;
	private boolean fabricating = false;
	private int fabTicks = 0;
	private int pendingFuel = 1000;
	private float targetYaw = 0.0f;
	private BlockPos missingOffset = BlockPos.ZERO;
	private String missingBlockKey = "";
	private int tickCounter = 0;

	// Smooth client-side animation interpolation (400+ FPS silky laser/hologram rendering)
	private float clientFabTicks = 0.0f;
	private float clientFabTicksO = 0.0f;

	private final ContainerData dataAccess = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> (int) Math.min(30_000L, energyStorage.amount / 1_000L);
				case 1 -> (int) (CAPACITY / 1_000L);
				case 2 -> multiblockValid ? 1 : 0;
				case 3 -> fabricating ? 1 : 0;
				case 4 -> fabTicks;
				case 5 -> bayOccupied ? 1 : 0;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return 6;
		}
	};

	public StarshipWorkbenchBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STARSHIP_WORKBENCH, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public ContainerData dataAccess() {
		return this.dataAccess;
	}

	public long storedEnergy() {
		return this.energyStorage.amount;
	}

	public void addEnergyForTesting(long amount) {
		this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, this.energyStorage.amount + amount));
		this.setChanged();
	}

	public boolean isMultiblockValid() {
		return this.multiblockValid;
	}

	public boolean isBayOccupied() {
		return this.bayOccupied;
	}

	public boolean isFabricating() {
		return this.fabricating;
	}

	public int fabTicks() {
		return this.fabTicks;
	}

	public float targetYaw() {
		return this.targetYaw;
	}

	public BlockPos missingOffset() {
		return this.missingOffset;
	}

	public String missingBlockKey() {
		return this.missingBlockKey;
	}

	public float clientFabProgress(float partialTick) {
		float ticks = Mth.lerp(partialTick, this.clientFabTicksO, this.clientFabTicks);
		return Mth.clamp(ticks / (float) FABRICATION_TICKS, 0.0f, 1.0f);
	}

	public Direction consoleFacing() {
		BlockState st = getBlockState();
		return st.hasProperty(StarshipWorkbenchBlock.FACING)
			? st.getValue(StarshipWorkbenchBlock.FACING)
			: Direction.NORTH;
	}

	public BlockPos padCenterPos() {
		return PowerMultiblockValidator.shipyardPadCenter(this.worldPosition, consoleFacing());
	}

	public boolean hasAllModules() {
		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			ItemStack st = this.items.get(i);
			if (!StarshipWorkbenchMenu.matchesSlot(i, st) || st.getCount() < StarshipWorkbenchMenu.REQUIRED_COUNTS[i]) {
				return false;
			}
		}
		return true;
	}

	public boolean checkAndRefreshStatus(ServerLevel level) {
		PowerMultiblockValidator.ValidationResult res =
			PowerMultiblockValidator.validateShipyard(level, this.worldPosition, consoleFacing());
		boolean prevValid = this.multiblockValid;
		BlockPos prevMissing = this.missingOffset;
		String prevKey = this.missingBlockKey;

		this.multiblockValid = res.valid();
		this.missingOffset = res.valid() ? BlockPos.ZERO : res.missingOffset();
		this.missingBlockKey = res.valid() ? "" : res.expectedBlockKey();
		this.bayOccupied = !findShipsOnPad(level).isEmpty();

		if (prevValid != this.multiblockValid
			|| !prevMissing.equals(this.missingOffset)
			|| !prevKey.equals(this.missingBlockKey)) {
			syncToClients(level);
		}
		return this.multiblockValid;
	}

	private void syncToClients(ServerLevel level) {
		this.setChanged();
		BlockState st = getBlockState();
		level.sendBlockUpdated(this.worldPosition, st, st, Block.UPDATE_CLIENTS);
	}

	private List<InterstellarShipEntity> findShipsOnPad(ServerLevel level) {
		BlockPos center = padCenterPos();
		AABB bayBox = new AABB(center.above()).inflate(4.5, 4.0, 4.5);
		return level.getEntitiesOfClass(InterstellarShipEntity.class, bayBox, InterstellarShipEntity::isAlive);
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, StarshipWorkbenchBlockEntity be) {
		be.clientFabTicksO = be.clientFabTicks;
		if (be.fabricating) {
			// Advance smoothly every client tick while gently staying locked to server sync
			if (be.clientFabTicks < FABRICATION_TICKS) {
				be.clientFabTicks = Math.min((float) FABRICATION_TICKS, be.clientFabTicks + 1.0f);
			}
			float diff = be.fabTicks - be.clientFabTicks;
			if (Math.abs(diff) > 3.5f) {
				be.clientFabTicks = be.fabTicks;
			} else {
				be.clientFabTicks += diff * 0.25f;
			}
		} else {
			be.clientFabTicks = 0.0f;
			be.clientFabTicksO = 0.0f;
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, StarshipWorkbenchBlockEntity be) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}

		// 1. Drain RF from Power Cell intake slot (Slot 8)
		ItemStack cell = be.items.get(POWER_SLOT);
		if (!cell.isEmpty() && be.energyStorage.amount < CAPACITY) {
			if (cell.getItem() instanceof CreativeEnergyCellItem) {
				be.energyStorage.amount = CAPACITY;
				be.setChanged();
			} else if (cell.getItem() instanceof SimpleEnergyItem sei) {
				long avail = sei.getStoredEnergy(cell);
				long move = Math.min(avail, Math.min(MAX_INSERT, CAPACITY - be.energyStorage.amount));
				if (move > 0L) {
					sei.setStoredEnergy(cell, avail - move);
					be.energyStorage.amount += move;
					be.setChanged();
				}
			} else {
				ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(InventoryStorage.of(be, null).getSlot(POWER_SLOT));
				EnergyStorage itemEnergy = EnergyStorage.ITEM.find(cell, ctx);
				if (itemEnergy != null && itemEnergy.supportsExtraction()) {
					long moved = EnergyStorageUtil.move(itemEnergy, be.energyStorage, MAX_INSERT, null);
					if (moved > 0L) {
						be.setChanged();
					}
				}
			}
		}

		// 2. Refresh multiblock & bay occupancy every 15 ticks
		be.tickCounter++;
		if (be.tickCounter % 15 == 0) {
			be.checkAndRefreshStatus(sl);
		}

		// 2B. Perimeter Rim Power Conduction: cables/generators touching ANY edge of the 9x9 Shipyard deck charge the console!
		if (be.energyStorage.amount < CAPACITY && be.tickCounter % 2 == 0) {
			be.pullPerimeterPower(sl);
		}

		// 3. Animated 8-second 4-Phase Holographic & Laser-Welding Ship Fabrication Spectacle!
		if (be.fabricating) {
			if (!be.multiblockValid) {
				return; // Pause safely until gantry structure is restored
			}
			be.fabTicks++;
			be.spawnWeldingChoreography(sl);
			be.playWeldingAudio(sl);
			if (be.fabTicks % 4 == 1) {
				be.broadcastPhaseActionBar(sl);
			}
			if (be.fabTicks % 5 == 0 || be.fabTicks == 1) {
				be.syncToClients(sl);
			}
			if (be.fabTicks >= FABRICATION_TICKS) {
				be.completeFabrication(sl);
			}
			be.setChanged();
			return;
		}

		// 4. Drydock Auto-Service: repair hull & recharge RF for any parked ship sitting on the Shipyard pad!
		if (be.multiblockValid && be.tickCounter % 10 == 0 && be.energyStorage.amount >= 500L) {
			List<InterstellarShipEntity> ships = be.findShipsOnPad(sl);
			for (InterstellarShipEntity ship : ships) {
				if (ship.shipMode() != InterstellarShipEntity.MODE_PARKED) {
					continue;
				}
				boolean serviced = false;
				if (ship.hullIntegrity() < InterstellarShipEntity.MAX_HULL_INTEGRITY && be.energyStorage.amount >= 500L) {
					float repaired = ship.repairHull(2.0f);
					if (repaired > 0.0f) {
						be.energyStorage.amount -= 500L;
						serviced = true;
						sl.sendParticles(
							ParticleTypes.ELECTRIC_SPARK,
							ship.getX(), ship.getY() + 1.8, ship.getZ(),
							8, 2.2, 0.8, 2.2, 0.06
						);
					}
				}
				if (ship.energyStored() < InterstellarShipEntity.MAX_ENERGY && be.energyStorage.amount >= 1_000L) {
					long offer = Math.min(5_000L, be.energyStorage.amount);
					long added = ship.addEnergy(offer);
					if (added > 0L) {
						be.energyStorage.amount -= added;
						serviced = true;
						sl.sendParticles(
							ParticleTypes.END_ROD,
							ship.getX(), ship.getY() + 2.2, ship.getZ(),
							4, 1.8, 0.5, 1.8, 0.03
						);
					}
				}
				if (serviced) {
					be.setChanged();
				}
			}
		}
	}

	/**
	 * Pulls RF from any Flux Cable or extractable EnergyStorage touching ANY outer edge of the
	 * 9x9 Shipyard platform rim (so players wiring power to the platform border OR console get instant RF!).
	 */
	private void pullPerimeterPower(ServerLevel level) {
		Direction facing = consoleFacing();
		Direction back = facing.getOpposite();
		Direction right = facing.getClockWise();
		long budget = MAX_INSERT;

		// Check front & rear outer borders (depth = -1 and depth = 9, side = -4..4)
		for (int depth : new int[]{-1, 9}) {
			Direction pullSide = depth == -1 ? back : facing;
			for (int side = -4; side <= 4; side++) {
				if (budget <= 0L || this.energyStorage.amount >= CAPACITY) {
					return;
				}
				BlockPos p = this.worldPosition.offset(
					back.getStepX() * depth + right.getStepX() * side,
					0,
					back.getStepZ() * depth + right.getStepZ() * side
				);
				budget -= pullEnergyFromPos(level, p, pullSide, budget);
			}
		}
		// Check left & right outer borders (side = -5 and side = +5, depth = 0..8)
		for (int side : new int[]{-5, 5}) {
			Direction pullSide = side == -5 ? right : right.getOpposite();
			for (int depth = 0; depth <= 8; depth++) {
				if (budget <= 0L || this.energyStorage.amount >= CAPACITY) {
					return;
				}
				BlockPos p = this.worldPosition.offset(
					back.getStepX() * depth + right.getStepX() * side,
					0,
					back.getStepZ() * depth + right.getStepZ() * side
				);
				budget -= pullEnergyFromPos(level, p, pullSide, budget);
			}
		}
		// Also check directly underneath console
		if (budget > 0L && this.energyStorage.amount < CAPACITY) {
			pullEnergyFromPos(level, this.worldPosition.below(), Direction.UP, budget);
		}
	}

	private long pullEnergyFromPos(ServerLevel level, BlockPos sourcePos, Direction side, long maxAmount) {
		if (maxAmount <= 0L) {
			return 0L;
		}
		EnergyStorage src = EnergyStorage.SIDED.find(level, sourcePos, side);
		if (src == null || !src.supportsExtraction() || src.getAmount() <= 0L) {
			return 0L;
		}
		long moved = EnergyStorageUtil.move(src, this.energyStorage, maxAmount, null);
		if (moved > 0L) {
			this.setChanged();
		}
		return moved;
	}

	/**
	 * Shared deterministic welding focal point math used by BOTH server particles and the client 3D laser renderer!
	 */
	public static double[] computeWeldFocalOffset(double progress, int beamIndex) {
		double angle = progress * Math.PI * 10.0 + beamIndex * (Math.PI * 0.5);
		double radius;
		double y;
		if (progress < 0.28) {
			// Phase 1: Landing skids & underside heatshield
			radius = 2.4 + 0.6 * Math.sin(angle * 1.5);
			y = 0.6 + (progress / 0.28) * 1.2;
		} else if (progress < 0.58) {
			// Phase 2: Main composite fuselage & forward nose cone
			double p2 = (progress - 0.28) / 0.30;
			radius = 2.0 + 1.4 * Math.abs(Math.cos(angle));
			y = 1.6 + p2 * 2.3;
		} else if (progress < 0.84) {
			// Phase 3: Wide delta wings, rear thruster pods & panoramic glass canopy
			double p3 = (progress - 0.58) / 0.26;
			radius = 3.2 + 2.2 * Math.sin(angle * 0.8);
			y = 1.8 + 1.9 * Math.sin(p3 * Math.PI);
		} else {
			// Phase 4: Reactor ignition core convergence
			double p4 = (progress - 0.84) / 0.16;
			radius = (1.0 - p4) * 3.0;
			y = 2.2 + 0.8 * Math.sin(p4 * Math.PI);
		}
		return new double[]{
			Math.cos(angle) * radius,
			y,
			Math.sin(angle) * radius
		};
	}

	private void spawnWeldingChoreography(ServerLevel level) {
		BlockPos center = padCenterPos();
		double cx = center.getX() + 0.5;
		double cy = center.getY() + 1.0;
		double cz = center.getZ() + 0.5;
		double progress = Math.min(1.0, this.fabTicks / (double) FABRICATION_TICKS);

		// Hot welding sparks + plasma embers erupting RIGHT at the 4 sweeping laser focal points!
		for (int b = 0; b < 4; b++) {
			double[] off = computeWeldFocalOffset(progress, b);
			double fx = cx + off[0];
			double fy = cy + off[1];
			double fz = cz + off[2];
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, fx, fy, fz, 4, 0.25, 0.25, 0.25, 0.14);
			if ((this.fabTicks + b) % 3 == 0) {
				level.sendParticles(ParticleTypes.FLAME, fx, fy, fz, 2, 0.12, 0.12, 0.12, 0.04);
			}
			if ((this.fabTicks + b) % 6 == 0) {
				level.sendParticles(ParticleTypes.LAVA, fx, fy, fz, 1, 0.08, 0.08, 0.08, 0.02);
			}
		}

		// Cool drydock venting steam rising through the 7x7 metal grate floor
		if (this.fabTicks % 4 == 0) {
			double rx = (level.random.nextDouble() - 0.5) * 6.0;
			double rz = (level.random.nextDouble() - 0.5) * 6.0;
			level.sendParticles(ParticleTypes.CLOUD, cx + rx, cy + 0.15, cz + rz, 1, 0.0, 0.08, 0.0, 0.01);
		}

		// Expanding holographic energy rings on major phase lock transitions!
		if (this.fabTicks == 1 || this.fabTicks == 45 || this.fabTicks == 93 || this.fabTicks == 135) {
			for (int i = 0; i < 28; i++) {
				double a = (Math.PI * 2.0 * i) / 28.0;
				double r = 3.8;
				level.sendParticles(
					ModParticles.PLASMA_PLUME,
					cx + Math.cos(a) * r, cy + 1.4, cz + Math.sin(a) * r,
					1, Math.cos(a) * 0.12, 0.06, Math.sin(a) * 0.12, 0.05
				);
			}
		}

		// Phase 4: Thruster test-fire plasma plumes sweeping out behind the stern!
		if (progress >= 0.84) {
			double yawRad = Math.toRadians(this.targetYaw);
			double backX = Math.sin(yawRad);
			double backZ = -Math.cos(yawRad);
			double sternX = cx + backX * 5.2;
			double sternZ = cz + backZ * 5.2;
			level.sendParticles(ModParticles.PLASMA_PLUME, sternX, cy + 1.8, sternZ, 6, 1.4, 0.35, 1.4, 0.10);
			level.sendParticles(ParticleTypes.END_ROD, cx, cy + 2.2, cz, 8, 2.8, 1.2, 2.8, 0.08);
		}
	}

	private void playWeldingAudio(ServerLevel level) {
		BlockPos center = padCenterPos();
		float progress = Math.min(1.0f, this.fabTicks / (float) FABRICATION_TICKS);

		// Heavy hydraulic & structural lock chimes at phase milestones
		if (this.fabTicks == 45 || this.fabTicks == 93 || this.fabTicks == 135) {
			level.playSound(null, center, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.1f, 0.78f + progress * 0.35f);
			level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.3f, 0.9f + progress * 0.6f);
			level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.9f, 1.0f + progress * 0.4f);
		}
		// Rhythmic metallic arc welding & plasma sizzle
		if (this.fabTicks % 11 == 2) {
			float pitch = 0.85f + 0.65f * progress;
			level.playSound(null, center, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45f, pitch);
		}
		if (this.fabTicks % 7 == 0) {
			level.playSound(null, center, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 0.42f, 1.15f + 0.55f * progress);
		}
		if (this.fabTicks == 138) {
			level.playSound(null, center, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.4f, 1.35f);
		}
	}

	private void broadcastPhaseActionBar(ServerLevel level) {
		BlockPos center = padCenterPos();
		int pct = Math.min(100, Math.round((this.fabTicks / (float) FABRICATION_TICKS) * 100.0f));
		String phaseKey;
		if (pct < 28) {
			phaseKey = "actionbar.galacticpurpose.shipyard_phase_1";
		} else if (pct < 58) {
			phaseKey = "actionbar.galacticpurpose.shipyard_phase_2";
		} else if (pct < 84) {
			phaseKey = "actionbar.galacticpurpose.shipyard_phase_3";
		} else {
			phaseKey = "actionbar.galacticpurpose.shipyard_phase_4";
		}
		int filled = Math.min(12, Math.round((pct / 100.0f) * 12.0f));
		String bar = "[" + "█".repeat(filled) + "░".repeat(12 - filled) + "] ";
		Component msg = Component.literal(bar)
			.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
			.append(Component.translatable(phaseKey, pct).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		for (ServerPlayer sp : level.players()) {
			if (sp.distanceToSqr(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5) <= 48.0 * 48.0) {
				sp.displayClientMessage(msg, true);
			}
		}
	}

	public boolean tryStartFabrication(ServerPlayer player) {
		if (!(this.level instanceof ServerLevel sl)) {
			return false;
		}
		checkAndRefreshStatus(sl);
		if (!this.multiblockValid) {
			if (player != null) {
				BlockPos absMissing = this.worldPosition.offset(this.missingOffset);
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.multiblock_incomplete",
						Component.translatable(this.missingBlockKey),
						absMissing.getX(), absMissing.getY(), absMissing.getZ()
					).withStyle(ChatFormatting.RED),
					false
				);
			}
			return false;
		}
		if (this.fabricating) {
			return false;
		}
		if (this.bayOccupied) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_pad_occupied").withStyle(ChatFormatting.YELLOW),
					false
				);
			}
			return false;
		}
		if (!hasAllModules()) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.shipyard_missing_modules").withStyle(ChatFormatting.GOLD),
					false
				);
			}
			return false;
		}
		boolean creative = player != null && player.isCreative();
		if (!creative && this.energyStorage.amount < FABRICATION_RF_COST) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.shipyard_need_rf",
						this.energyStorage.amount / 1_000L,
						FABRICATION_RF_COST / 1_000L
					).withStyle(ChatFormatting.GOLD),
					false
				);
			}
			return false;
		}

		ItemStack fuelStack = this.items.get(7);
		int fuelPerCell = fuelStack.getItem() instanceof StarshipFuelCellItem f ? f.fuelValue() : 250;
		this.pendingFuel = Math.min(InterstellarShipEntity.MAX_FUEL, Math.max(500, fuelPerCell * StarshipWorkbenchMenu.REQUIRED_COUNTS[7]));
		this.targetYaw = ShipAssemblyPadBlock.resolveLaunchYaw(sl, padCenterPos(), consoleFacing());

		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			this.items.get(i).shrink(StarshipWorkbenchMenu.REQUIRED_COUNTS[i]);
		}
		if (!creative) {
			this.energyStorage.amount = Math.max(0L, this.energyStorage.amount - FABRICATION_RF_COST);
		}
		this.fabricating = true;
		this.fabTicks = 0;
		syncToClients(sl);

		sl.playSound(null, this.worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5f, 1.05f);
		sl.playSound(null, padCenterPos(), SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.3f, 0.85f);
		if (player != null) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.shipyard_fabrication_started").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return true;
	}

	private void completeFabrication(ServerLevel level) {
		this.fabricating = false;
		this.fabTicks = 0;
		BlockPos padCenter = padCenterPos();
		float yaw = this.targetYaw;
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level,
			padCenter.getX() + 0.5,
			padCenter.getY() + 1.0,
			padCenter.getZ() + 0.5,
			yaw,
			this.pendingFuel,
			InterstellarShipEntity.MAX_ENERGY / 4L,
			false
		);
		this.bayOccupied = true;
		syncToClients(level);

		double cx = padCenter.getX() + 0.5;
		double cy = padCenter.getY() + 2.0;
		double cz = padCenter.getZ() + 0.5;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 85, 3.8, 1.6, 3.8, 0.22);
		level.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.6, cz, 52, 3.2, 1.5, 3.2, 0.14);
		level.sendParticles(ModParticles.PLASMA_PLUME, cx, cy, cz, 36, 3.5, 1.0, 3.5, 0.16);
		level.sendParticles(ParticleTypes.FLASH, cx, cy + 0.8, cz, 1, 0.0, 0.0, 0.0, 0.0);
		level.playSound(null, padCenter, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.2f, 1.15f);
		level.playSound(null, padCenter, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.2f, 1.05f);
		PlayerProgressionState.grantServer(level.getServer(), MissionProgress.BIT_SHIP_BUILT);
		Component doneMsg = Component.translatable("message.galacticpurpose.ship_assembled", ship.fuelUnits())
			.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
		for (ServerPlayer sp : level.players()) {
			if (sp.distanceToSqr(cx, cy, cz) <= 48.0 * 48.0) {
				sp.displayClientMessage(doneMsg, false);
				sp.displayClientMessage(doneMsg, true);
			}
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = super.getUpdateTag(registries);
		tag.putBoolean("MultiblockValid", this.multiblockValid);
		tag.putBoolean("BayOccupied", this.bayOccupied);
		tag.putBoolean("Fabricating", this.fabricating);
		tag.putInt("FabTicks", this.fabTicks);
		tag.putFloat("TargetYaw", this.targetYaw);
		tag.putInt("MissingDx", this.missingOffset.getX());
		tag.putInt("MissingDy", this.missingOffset.getY());
		tag.putInt("MissingDz", this.missingOffset.getZ());
		tag.putString("MissingKey", this.missingBlockKey);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, this.items, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putBoolean("Fabricating", this.fabricating);
		tag.putInt("FabTicks", this.fabTicks);
		tag.putInt("PendingFuel", this.pendingFuel);
		tag.putFloat("TargetYaw", this.targetYaw);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains("Items")) {
			this.items.clear();
			ContainerHelper.loadAllItems(tag, this.items, registries);
		}
		if (tag.contains("Energy")) {
			this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, tag.getLong("Energy")));
		}
		if (tag.contains("MultiblockValid")) {
			this.multiblockValid = tag.getBoolean("MultiblockValid");
		}
		if (tag.contains("BayOccupied")) {
			this.bayOccupied = tag.getBoolean("BayOccupied");
		}
		this.fabricating = tag.getBoolean("Fabricating");
		this.fabTicks = tag.getInt("FabTicks");
		if (this.level != null && this.level.isClientSide) {
			if (!this.fabricating) {
				this.clientFabTicks = 0.0f;
				this.clientFabTicksO = 0.0f;
			} else if (this.clientFabTicks == 0.0f && this.fabTicks > 0) {
				this.clientFabTicks = this.fabTicks;
				this.clientFabTicksO = this.fabTicks;
			}
		}
		if (tag.contains("PendingFuel")) {
			this.pendingFuel = tag.getInt("PendingFuel");
		}
		if (tag.contains("TargetYaw")) {
			this.targetYaw = tag.getFloat("TargetYaw");
		}
		if (tag.contains("MissingKey")) {
			this.missingOffset = new BlockPos(tag.getInt("MissingDx"), tag.getInt("MissingDy"), tag.getInt("MissingDz"));
			this.missingBlockKey = tag.getString("MissingKey");
		}
	}

	@Override
	public int getContainerSize() {
		return this.items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack st : this.items) {
			if (!st.isEmpty()) return false;
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
		if (!res.isEmpty()) setChanged();
		return res;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(this.items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.items.set(slot, stack);
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		this.items.clear();
		setChanged();
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return this.worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.galacticpurpose.starship_workbench");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
		return new StarshipWorkbenchMenu(syncId, inv, this, this.dataAccess);
	}
}
