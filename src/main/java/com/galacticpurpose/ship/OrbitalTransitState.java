package com.galacticpurpose.ship;

import com.galacticpurpose.stellar.StellarVantageMode;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Overworld-persisted session state for players (single-player or co-op multiplayer crews) currently walking
 * inside their Starship in galacticpurpose:orbital_transit (survives relogs and supports isolated cabin slots).
 */
public final class OrbitalTransitState extends SavedData {
	private static final String DATA_NAME = "galacticpurpose_orbital_transit";
	private static final SavedData.Factory<OrbitalTransitState> FACTORY =
		new SavedData.Factory<>(OrbitalTransitState::new, OrbitalTransitState::load, null);

	public static final class TransitSession {
		public final UUID playerId;
		public final List<UUID> crewIds = new ArrayList<>();
		public final int slotIndex;
		public final boolean returning;
		public final ExoplanetRoute route;
		public final ResourceLocation originDimId;
		public final BlockPos originCorePos;
		public int fuelUnits;
		public int startFuel;
		public int plannedFuelBurn;
		public long energyStored;
		public CompoundTag cargoTag;
		public int elapsedTicks;
		public boolean reentryActive;
		public int reentryTicks;
		public StellarVantageMode vantageMode = StellarVantageMode.NONE;
		public int vantageWarpTicks = 0;
		public boolean landOnEarth = false;
		public transient int cachedTargetX;
		public transient int cachedTargetZ;
		public transient boolean hasCachedTarget;

		public TransitSession(
			UUID playerId, int slotIndex, boolean returning, ExoplanetRoute route,
			ResourceLocation originDimId, BlockPos originCorePos,
			int fuelUnits, long energyStored, CompoundTag cargoTag
		) {
			this.playerId = playerId;
			this.crewIds.add(playerId);
			this.slotIndex = slotIndex;
			this.returning = returning;
			this.route = route;
			this.originDimId = originDimId;
			this.originCorePos = originCorePos;
			this.fuelUnits = fuelUnits;
			this.startFuel = fuelUnits;
			this.plannedFuelBurn = 0;
			this.energyStored = energyStored;
			this.cargoTag = cargoTag != null ? cargoTag.copy() : new CompoundTag();
		}

		public void setCrewIds(List<UUID> ids) {
			this.crewIds.clear();
			Set<UUID> unique = new LinkedHashSet<>();
			if (this.playerId != null) {
				unique.add(this.playerId);
			}
			if (ids != null) {
				for (UUID id : ids) {
					if (id != null) {
						unique.add(id);
					}
				}
			}
			this.crewIds.addAll(unique);
		}
	}

	private final Map<UUID, TransitSession> sessions = new HashMap<>();
	private final Map<UUID, CompoundTag> bridgeConsoles = new HashMap<>();
	private final Map<ResourceLocation, BlockPos> dimensionLaunchAnchors = new HashMap<>();
	private int nextSlot = 0;

	public static OrbitalTransitState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	public void setDimensionLaunchAnchor(ResourceLocation dimId, BlockPos pos) {
		if (dimId == null || pos == null) {
			return;
		}
		this.dimensionLaunchAnchors.put(dimId, pos.immutable());
		this.setDirty();
	}

	public BlockPos getDimensionLaunchAnchor(ResourceLocation dimId) {
		return dimId != null ? this.dimensionLaunchAnchors.get(dimId) : null;
	}

	public CompoundTag getBridgeConsoleTag(UUID playerId) {
		CompoundTag tag = this.bridgeConsoles.get(playerId);
		return tag != null ? tag.copy() : new CompoundTag();
	}

	public void setBridgeConsoleTag(UUID playerId, CompoundTag tag) {
		if (playerId == null) {
			return;
		}
		if (tag == null || tag.isEmpty()) {
			this.bridgeConsoles.remove(playerId);
		} else {
			this.bridgeConsoles.put(playerId, tag.copy());
		}
		this.setDirty();
	}

	public TransitSession createSession(
		UUID playerId, boolean returning, ExoplanetRoute route,
		ResourceLocation originDimId, BlockPos originCorePos,
		int fuelUnits, long energyStored, CompoundTag cargoTag
	) {
		return createSharedSession(
			Collections.singletonList(playerId), returning, route, originDimId, originCorePos, fuelUnits, energyStored, cargoTag
		);
	}

	public TransitSession createSharedSession(
		List<UUID> crew, boolean returning, ExoplanetRoute route,
		ResourceLocation originDimId, BlockPos originCorePos,
		int fuelUnits, long energyStored, CompoundTag cargoTag
	) {
		if (crew == null || crew.isEmpty()) {
			throw new IllegalArgumentException("Crew must contain at least one player UUID");
		}
		UUID leadId = crew.get(0);
		TransitSession existing = this.sessions.get(leadId);
		int slot = existing != null ? existing.slotIndex : this.nextSlot++;
		TransitSession session = new TransitSession(
			leadId, slot, returning, route, originDimId, originCorePos, fuelUnits, energyStored, cargoTag
		);
		session.setCrewIds(crew);
		for (UUID memberId : session.crewIds) {
			TransitSession prev = this.sessions.get(memberId);
			if (prev != null && prev != session) {
				prev.crewIds.remove(memberId);
			}
			this.sessions.put(memberId, session);
		}
		this.setDirty();
		return session;
	}

	public TransitSession getSession(UUID playerId) {
		return this.sessions.get(playerId);
	}

	public void removeSession(UUID playerId) {
		TransitSession session = this.sessions.get(playerId);
		if (session != null) {
			removeSession(session);
		}
	}

	public void removeSession(TransitSession session) {
		if (session == null) {
			return;
		}
		boolean changed = false;
		for (UUID memberId : new ArrayList<>(session.crewIds)) {
			if (this.sessions.get(memberId) == session) {
				this.sessions.remove(memberId);
				changed = true;
			}
		}
		if (this.sessions.get(session.playerId) == session) {
			this.sessions.remove(session.playerId);
			changed = true;
		}
		if (changed) {
			this.setDirty();
		}
	}

	public Map<UUID, TransitSession> sessions() {
		return this.sessions;
	}

	private static OrbitalTransitState load(CompoundTag tag, HolderLookup.Provider registries) {
		OrbitalTransitState state = new OrbitalTransitState();
		state.nextSlot = tag.getInt("NextSlot");
		ListTag list = tag.getList("Sessions", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag s = list.getCompound(i);
			if (!s.hasUUID("Player")) continue;
			UUID pid = s.getUUID("Player");
			int slot = s.getInt("Slot");
			boolean ret = s.getBoolean("Returning");
			ExoplanetRoute[] routes = ExoplanetRoute.values();
			int rOrd = Math.max(0, Math.min(routes.length - 1, s.getInt("Route")));
			ResourceLocation originDim = ResourceLocation.tryParse(s.getString("OriginDim"));
			BlockPos originPos = s.contains("OriginX")
				? new BlockPos(s.getInt("OriginX"), s.getInt("OriginY"), s.getInt("OriginZ"))
				: null;
			TransitSession ts = new TransitSession(
				pid, slot, ret, routes[rOrd], originDim, originPos,
				s.getInt("Fuel"), s.getLong("Energy"), s.getCompound("Cargo")
			);
			if (s.contains("Crew", Tag.TAG_LIST)) {
				List<UUID> loadedCrew = new ArrayList<>();
				ListTag crewList = s.getList("Crew", Tag.TAG_COMPOUND);
				for (int c = 0; c < crewList.size(); c++) {
					CompoundTag entry = crewList.getCompound(c);
					if (entry.hasUUID("Id")) {
						loadedCrew.add(entry.getUUID("Id"));
					}
				}
				ts.setCrewIds(loadedCrew);
			}
			ts.elapsedTicks = s.getInt("Elapsed");
			ts.startFuel = s.contains("StartFuel") ? s.getInt("StartFuel") : ts.fuelUnits;
			ts.plannedFuelBurn = s.getInt("PlannedBurn");
			ts.reentryActive = s.getBoolean("Reentry");
			ts.reentryTicks = s.getInt("ReentryTicks");
			ts.vantageMode = StellarVantageMode.byOrdinal(s.getInt("VantageMode"));
			ts.vantageWarpTicks = s.getInt("VantageWarpTicks");
			ts.landOnEarth = s.getBoolean("LandOnEarth");
			for (UUID memberId : ts.crewIds) {
				state.sessions.put(memberId, ts);
			}
		}
		ListTag consoles = tag.getList("BridgeConsoles", Tag.TAG_COMPOUND);
		for (int i = 0; i < consoles.size(); i++) {
			CompoundTag entry = consoles.getCompound(i);
			if (entry.hasUUID("Player") && entry.contains("Data", Tag.TAG_COMPOUND)) {
				state.bridgeConsoles.put(entry.getUUID("Player"), entry.getCompound("Data").copy());
			}
		}
		ListTag anchors = tag.getList("LaunchAnchors", Tag.TAG_COMPOUND);
		for (int i = 0; i < anchors.size(); i++) {
			CompoundTag a = anchors.getCompound(i);
			ResourceLocation dim = ResourceLocation.tryParse(a.getString("Dim"));
			if (dim != null) {
				state.dimensionLaunchAnchors.put(dim, new BlockPos(a.getInt("X"), a.getInt("Y"), a.getInt("Z")));
			}
		}
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt("NextSlot", this.nextSlot);
		ListTag list = new ListTag();
		Set<TransitSession> saved = Collections.newSetFromMap(new IdentityHashMap<>());
		for (TransitSession ts : this.sessions.values()) {
			if (!saved.add(ts)) {
				continue;
			}
			CompoundTag s = new CompoundTag();
			s.putUUID("Player", ts.playerId);
			ListTag crewList = new ListTag();
			for (UUID memberId : ts.crewIds) {
				CompoundTag c = new CompoundTag();
				c.putUUID("Id", memberId);
				crewList.add(c);
			}
			s.put("Crew", crewList);
			s.putInt("Slot", ts.slotIndex);
			s.putBoolean("Returning", ts.returning);
			s.putInt("Route", ts.route.ordinal());
			if (ts.originDimId != null) {
				s.putString("OriginDim", ts.originDimId.toString());
			}
			if (ts.originCorePos != null) {
				s.putInt("OriginX", ts.originCorePos.getX());
				s.putInt("OriginY", ts.originCorePos.getY());
				s.putInt("OriginZ", ts.originCorePos.getZ());
			}
			s.putInt("Fuel", ts.fuelUnits);
			s.putInt("StartFuel", ts.startFuel);
			s.putInt("PlannedBurn", ts.plannedFuelBurn);
			s.putLong("Energy", ts.energyStored);
			s.put("Cargo", ts.cargoTag != null ? ts.cargoTag : new CompoundTag());
			s.putInt("Elapsed", ts.elapsedTicks);
			s.putBoolean("Reentry", ts.reentryActive);
			s.putInt("ReentryTicks", ts.reentryTicks);
			s.putInt("VantageMode", ts.vantageMode.ordinal());
			s.putInt("VantageWarpTicks", ts.vantageWarpTicks);
			s.putBoolean("LandOnEarth", ts.landOnEarth);
			list.add(s);
		}
		tag.put("Sessions", list);
		ListTag consoles = new ListTag();
		for (Map.Entry<UUID, CompoundTag> entry : this.bridgeConsoles.entrySet()) {
			CompoundTag c = new CompoundTag();
			c.putUUID("Player", entry.getKey());
			c.put("Data", entry.getValue().copy());
			consoles.add(c);
		}
		tag.put("BridgeConsoles", consoles);
		ListTag anchors = new ListTag();
		for (Map.Entry<ResourceLocation, BlockPos> entry : this.dimensionLaunchAnchors.entrySet()) {
			CompoundTag a = new CompoundTag();
			a.putString("Dim", entry.getKey().toString());
			a.putInt("X", entry.getValue().getX());
			a.putInt("Y", entry.getValue().getY());
			a.putInt("Z", entry.getValue().getZ());
			anchors.add(a);
		}
		tag.put("LaunchAnchors", anchors);
		return tag;
	}
}
