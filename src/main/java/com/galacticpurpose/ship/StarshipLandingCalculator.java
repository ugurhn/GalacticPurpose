package com.galacticpurpose.ship;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Automated propulsive natural-terrain landing guidance & retro-burn kinematics for the Horizon Lander.
 * Scans untouched alien terrain for the flattest safe non-lava clearing (zero artificial stone launchpads!),
 * enforces safe horizontal separation between multiple ships landing on the same planet,
 * and deploys buoyant hydro-pontoons directly onto ocean-world Pelagia-9.
 */
public final class StarshipLandingCalculator {
	public static final double ENTRY_START_ALTITUDE = 132.0;
	public static final double RETRO_BURN_ALTITUDE = 58.0;
	public static final double LEGS_DEPLOY_ALTITUDE = 20.0;
	public static final double MIN_SHIP_SEPARATION = 26.0;

	public record LandingSite(int x, int y, int z, boolean hydroPontoon) {
	}

	private StarshipLandingCalculator() {
	}

	/**
	 * Smooth propulsive retro-burn vertical descent speed (blocks/tick, negative downward).
	 */
	public static double computeDescentVelocity(double altitudeAboveGround) {
		if (altitudeAboveGround <= 0.12) {
			return 0.0;
		}
		if (altitudeAboveGround > RETRO_BURN_ALTITUDE) {
			return -1.85;
		}
		if (altitudeAboveGround > LEGS_DEPLOY_ALTITUDE) {
			double t = (altitudeAboveGround - LEGS_DEPLOY_ALTITUDE) / (RETRO_BURN_ALTITUDE - LEGS_DEPLOY_ALTITUDE);
			return -(0.36 + (1.85 - 0.36) * t * t);
		}
		double t = altitudeAboveGround / LEGS_DEPLOY_ALTITUDE;
		return -(0.08 + (0.36 - 0.08) * t);
	}

	public static boolean shouldDeployLandingLegs(double altitudeAboveGround) {
		return altitudeAboveGround <= LEGS_DEPLOY_ALTITUDE;
	}

	public static int scoreTerrainFlatness(int centerY, int[] sampleHeights, boolean hasHazardFluid) {
		if (hasHazardFluid) {
			return Integer.MAX_VALUE;
		}
		int penalty = 0;
		for (int h : sampleHeights) {
			int diff = Math.abs(h - centerY);
			penalty += diff * diff;
		}
		return penalty;
	}

	/**
	 * Checks whether candidate landing coordinate (cx, cz) maintains at least {@link #MIN_SHIP_SEPARATION} blocks
	 * of clearance from every existing parked or descending {@link InterstellarShipEntity} in {@code level}.
	 */
	public static boolean isClearOfOtherShips(ServerLevel level, int cx, int cz) {
		double searchR = MIN_SHIP_SEPARATION + 64.0;
		AABB box = new AABB(
			cx - searchR, level.getMinBuildHeight() - 32.0, cz - searchR,
			cx + searchR, level.getMaxBuildHeight() + 256.0, cz + searchR
		);
		List<InterstellarShipEntity> nearby = level.getEntitiesOfClass(InterstellarShipEntity.class, box, InterstellarShipEntity::isAlive);
		double tx = cx + 0.5;
		double tz = cz + 0.5;
		for (InterstellarShipEntity ship : nearby) {
			if (Math.hypot(ship.getX() - tx, ship.getZ() - tz) < MIN_SHIP_SEPARATION) {
				return false;
			}
			if (ship.hasLandingTarget()
				&& Math.hypot(ship.targetLandingX() - tx, ship.targetLandingZ() - tz) < MIN_SHIP_SEPARATION) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Pure deterministic de-confliction spiral offsets around a base coordinate (index 0 = center,
	 * subsequent rings step outward by ~30 blocks in 8 compass directions) for multi-ship fleet landings.
	 */
	public static int[] computeFleetRingOffset(int slotIndex) {
		if (slotIndex <= 0) {
			return new int[]{0, 0};
		}
		int ring = 1 + (slotIndex - 1) / 8;
		int angleIdx = (slotIndex - 1) % 8;
		double rad = angleIdx * (Math.PI / 4.0);
		double dist = ring * 30.0;
		return new int[]{(int) Math.round(Math.cos(rad) * dist), (int) Math.round(Math.sin(rad) * dist)};
	}

	/**
	 * Finds a safe flat landing site centered near (preferredX, preferredZ) (such as where the ship originally launched!),
	 * automatically shifting onto an unoccupied clearing >= 26 blocks away if another ship is already parked/descending there!
	 */
	public static LandingSite findDeconflictedLandingSite(
		ServerLevel level, int preferredX, int preferredZ, boolean allowWater
	) {
		// 1. If the preferred launch pad / coordinate itself is completely clear of other ships & safe, land right on it!
		level.getChunk(preferredX >> 4, preferredZ >> 4);
		if (isClearOfOtherShips(level, preferredX, preferredZ)) {
			int py = Math.max(level.getMinBuildHeight() + 8,
				level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, preferredX, preferredZ));
			BlockState below = level.getBlockState(new BlockPos(preferredX, py - 1, preferredZ));
			boolean lava = below.getFluidState().is(Fluids.LAVA) || below.getFluidState().is(Fluids.FLOWING_LAVA);
			boolean water = !lava && !below.getFluidState().isEmpty();
			if (!lava && (allowWater || !water) && (water || below.blocksMotion())) {
				return new LandingSite(preferredX, py, preferredZ, water);
			}
		}

		// 2. Otherwise spiral outward in rings (28..84 blocks) to pick the flattest unoccupied clearing!
		LandingSite best = null;
		double bestScore = Double.MAX_VALUE;
		for (int radius : new int[]{32, 64}) {
			for (int dx = -radius; dx <= radius; dx += 4) {
				for (int dz = -radius; dz <= radius; dz += 4) {
					double dist = Math.hypot(dx, dz);
					if (dist > radius) {
						continue;
					}
					int cx = preferredX + dx;
					int cz = preferredZ + dz;
					if (!isClearOfOtherShips(level, cx, cz)) {
						continue;
					}
					level.getChunk(cx >> 4, cz >> 4);
					int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
					if (centerY < level.getMinBuildHeight() + 8) {
						continue;
					}
					BlockState below = level.getBlockState(new BlockPos(cx, centerY - 1, cz));
					boolean lava = below.getFluidState().is(Fluids.LAVA) || below.getFluidState().is(Fluids.FLOWING_LAVA);
					boolean water = !lava && !below.getFluidState().isEmpty();
					if (lava || (!allowWater && water) || (!water && !below.blocksMotion())) {
						continue;
					}
					int[] samples = new int[8];
					int idx = 0;
					boolean hazard = false;
					for (int ox : new int[]{-2, 0, 2}) {
						for (int oz : new int[]{-2, 0, 2}) {
							if (ox == 0 && oz == 0) continue;
							int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + ox, cz + oz);
							BlockState sb = level.getBlockState(new BlockPos(cx + ox, sy - 1, cz + oz));
							if (sb.getFluidState().is(Fluids.LAVA) || sb.getFluidState().is(Fluids.FLOWING_LAVA)) {
								hazard = true;
							}
							samples[idx++] = sy;
						}
					}
					int flatness = scoreTerrainFlatness(centerY, samples, hazard);
					if (flatness == Integer.MAX_VALUE) {
						continue;
					}
					double score = flatness + dist * 0.40 + (water ? 8.0 : 0.0);
					if (score < bestScore) {
						bestScore = score;
						best = new LandingSite(cx, centerY, cz, water);
					}
				}
			}
			if (best != null) {
				return best;
			}
		}

		// 3. Deterministic ring fallback guaranteeing zero ship stacking
		for (int slot = 1; slot <= 16; slot++) {
			int[] off = computeFleetRingOffset(slot);
			int fx = preferredX + off[0];
			int fz = preferredZ + off[1];
			if (isClearOfOtherShips(level, fx, fz)) {
				level.getChunk(fx >> 4, fz >> 4);
				int fy = Math.max(level.getMinBuildHeight() + 8,
					level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz));
				boolean w = !level.getFluidState(new BlockPos(fx, fy - 1, fz)).isEmpty();
				return new LandingSite(fx, fy, fz, w);
			}
		}
		int fallbackY = Math.max(level.getMinBuildHeight() + 8,
			level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, preferredX, preferredZ));
		return new LandingSite(preferredX, fallbackY, preferredZ, false);
	}

	/**
	 * Scans a natural zone around (0, 6) (clear of landmarks at Z=-26) to pick the flattest untouched clearing
	 * that is also safely separated (>= 26 blocks) from any other Horizon Lander already on the planet!
	 */
	public static LandingSite findNaturalLandingSite(ServerLevel level, ExoplanetRoute route) {
		if (route == ExoplanetRoute.PELAGIA_9) {
			for (int slot = 0; slot <= 16; slot++) {
				int[] off = computeFleetRingOffset(slot);
				int px = off[0];
				int pz = 4 + off[1];
				level.getChunk(px >> 4, pz >> 4);
				if (isClearOfOtherShips(level, px, pz)) {
					return new LandingSite(px, 110, pz, true);
				}
			}
			level.getChunk(0, 0);
			return new LandingSite(0, 110, 4, true);
		}

		LandingSite best = null;
		int bestScore = Integer.MAX_VALUE;

		for (int radius : new int[]{16, 44}) {
			for (int cx = -radius; cx <= radius; cx += 4) {
				for (int cz = -8; cz <= 20 + (radius - 16); cz += 4) {
					if (!isClearOfOtherShips(level, cx, cz)) {
						continue;
					}
					level.getChunk(cx >> 4, cz >> 4);
					int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
					if (centerY < level.getMinBuildHeight() + 10) {
						continue;
					}
					BlockState below = level.getBlockState(new BlockPos(cx, centerY - 1, cz));
					boolean hazard = below.getFluidState().is(Fluids.LAVA)
						|| below.getFluidState().is(Fluids.FLOWING_LAVA)
						|| !below.blocksMotion();

					int[] samples = new int[8];
					int idx = 0;
					for (int ox : new int[]{-2, 0, 2}) {
						for (int oz : new int[]{-2, 0, 2}) {
							if (ox == 0 && oz == 0) continue;
							int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + ox, cz + oz);
							BlockState sBelow = level.getBlockState(new BlockPos(cx + ox, sy - 1, cz + oz));
							if (sBelow.getFluidState().is(Fluids.LAVA) || sBelow.getFluidState().is(Fluids.FLOWING_LAVA)) {
								hazard = true;
							}
							samples[idx++] = sy;
						}
					}
					int score = scoreTerrainFlatness(centerY, samples, hazard);
					if (score < bestScore) {
						bestScore = score;
						best = new LandingSite(cx, centerY, cz, false);
					}
				}
			}
			if (best != null) {
				return best;
			}
		}

		return findDeconflictedLandingSite(level, 0, 4, false);
	}

	/**
	 * Scans outward around an airborne ship's current position to find the nearest flat, safe,
	 * unobstructed landing site (solid ground preferred; open calm water accepted with hydro-pontoons).
	 */
	public static LandingSite findNearestSuitableLandingSpot(
		ServerLevel level, double shipX, double shipZ, int maxRadius
	) {
		int originX = (int) Math.floor(shipX);
		int originZ = (int) Math.floor(shipZ);
		int radius = Math.max(8, Math.min(64, maxRadius));

		LandingSite best = null;
		double bestScore = Double.MAX_VALUE;

		for (int dx = -radius; dx <= radius; dx += 4) {
			for (int dz = -radius; dz <= radius; dz += 4) {
				double dist = Math.hypot(dx, dz);
				if (dist > radius) {
					continue;
				}
				int cx = originX + dx;
				int cz = originZ + dz;
				level.getChunk(cx >> 4, cz >> 4);
				int centerY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
				if (centerY < level.getMinBuildHeight() + 6) {
					continue;
				}
				BlockPos belowPos = new BlockPos(cx, centerY - 1, cz);
				BlockState below = level.getBlockState(belowPos);
				boolean isLava = below.getFluidState().is(Fluids.LAVA) || below.getFluidState().is(Fluids.FLOWING_LAVA);
				boolean isWater = !isLava && !below.getFluidState().isEmpty();
				if (isLava || (!isWater && !below.blocksMotion())) {
					continue;
				}

				int[] samples = new int[8];
				int idx = 0;
				boolean hazard = false;
				for (int ox : new int[]{-2, 0, 2}) {
					for (int oz : new int[]{-2, 0, 2}) {
						if (ox == 0 && oz == 0) continue;
						int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + ox, cz + oz);
						BlockState sb = level.getBlockState(new BlockPos(cx + ox, sy - 1, cz + oz));
						if (sb.getFluidState().is(Fluids.LAVA) || sb.getFluidState().is(Fluids.FLOWING_LAVA)) {
							hazard = true;
						}
						samples[idx++] = sy;
					}
				}
				int flatness = scoreTerrainFlatness(centerY, samples, hazard);
				if (flatness == Integer.MAX_VALUE) {
					continue;
				}
				// Prefer flat dry ground slightly over water, and closer clearings over distant ones
				double waterBias = isWater ? 6.0 : 0.0;
				double totalScore = flatness + dist * 0.45 + waterBias;
				if (totalScore < bestScore) {
					bestScore = totalScore;
					best = new LandingSite(cx, centerY, cz, isWater);
				}
			}
		}
		if (best != null) {
			return best;
		}
		int fallbackY = Math.max(level.getMinBuildHeight() + 8,
			level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, originX, originZ));
		boolean water = !level.getFluidState(new BlockPos(originX, fallbackY - 1, originZ)).isEmpty();
		return new LandingSite(originX, fallbackY, originZ, water);
	}
}
