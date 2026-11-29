package com.galacticpurpose.terraforming;

import com.galacticpurpose.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * High-performance planetary Mars Terraforming engine:
 * - Writes directly to {@link LevelChunkSection} (zero cascading block/fluid update storms, zero OOM!)
 * - Calibrated to Mars's real elevation profile (mars.json midpoint Y=42: valleys Y=24..43, plains Y=44..62, ridges Y=63..95)
 *   so Stage 1 fills natural crater lakes/canyons (Y<=40), Stage 2 raises coastal seas (Y<=44) and greens dry plains
 *   while leaving steep cliffs as natural Martian basalt/iron-oxide rock, and Stage 3 peaks at Y<=46!
 * - Strictly preserves every player-built structure, bunker, chest, machine, and roofed interior!
 * - Resends at most ONE {@link ClientboundLevelChunkWithLightPacket} per modified live chunk.
 */
public final class MarsWorldTerraformer {
	public static final int STAGE1_WATER_Y = 40;
	public static final int STAGE2_WATER_Y = 44;
	public static final int STAGE3_WATER_Y = 46;

	private MarsWorldTerraformer() {
	}

	/**
	 * Discrete planetary Mars stage:
	 * 0 = Frozen Red Desert, 1 = Liquid Water Basins (Y<=40), 2 = Green Biosphere & Seas (Y<=44), 3 = Habitable Mars (Y<=46).
	 */
	public static int stageForSnapshot(MarsProgressSnapshot snap) {
		if (snap.breathable() && snap.heatPercent() >= 95.0f && snap.pressurePercent() >= 95.0f) {
			return 3;
		}
		if (snap.floraReady()) {
			return 2;
		}
		if (snap.liquidWaterReady()) {
			return 1;
		}
		return 0;
	}

	public static int waterLevelForStage(int stage) {
		return switch (stage) {
			case 1 -> STAGE1_WATER_Y;
			case 2 -> STAGE2_WATER_Y;
			case 3 -> STAGE3_WATER_Y;
			default -> -64;
		};
	}

	/**
	 * Transforms an entire 16x16 Mars chunk directly inside its {@link LevelChunkSection}s.
	 *
	 * @param resendToClients true during live stage transitions (sends 1 batched chunk packet to viewers);
	 *                        false during {@code CHUNK_LOAD} so newly generated chunks arrive already evolved.
	 * @return true if at least one block changed in this chunk.
	 */
	public static boolean transformChunkToStage(ServerLevel level, LevelChunk chunk, int targetStage, boolean resendToClients) {
		if (targetStage <= 0) {
			return false;
		}
		int seaLevel = waterLevelForStage(targetStage);
		ChunkPos cp = chunk.getPos();
		RandomSource rand = RandomSource.create(cp.toLong() ^ (targetStage * 341873128712L));

		int minY = level.getMinBuildHeight();
		int maxY = level.getMaxBuildHeight() - 1;
		Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE);
		Heightmap motionBlocking = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING);
		Heightmap motionNoLeaves = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);
		Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR);

		// Precompute surface heights per column for fast slope detection & player-structure safety!
		int[][] topHeights = new int[16][16];
		boolean[][] playerProtected = new boolean[16][16];
		// For columns underneath a floating structure/vault (e.g. overhanging roof above seaLevel),
		// store the underlying open natural ground Y when the sea/air cavity beneath is NOT a walled bunker!
		int[][] underOverhangGroundY = new int[16][16];
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				underOverhangGroundY[lx][lz] = Integer.MIN_VALUE;
				int topY = Math.min(maxY - 2, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz));
				topHeights[lx][lz] = topY;
				if (topY <= minY + 4) {
					playerProtected[lx][lz] = true;
					continue;
				}
				BlockState topState = getBlockFast(chunk, lx, topY, lz);
				BlockState aboveState = getBlockFast(chunk, lx, topY + 1, lz);
				if (!isNaturalMarsColumnTop(topState) || (!aboveState.isAir() && !isNaturalMarsFoliage(aboveState))) {
					playerProtected[lx][lz] = true;
				}
			}
		}

		// Second pass: detect open-air natural valleys/seabeds beneath floating structures (like elevated vaults/bridges)
		// while strictly preserving walled bunkers & player interiors!
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				if (!playerProtected[lx][lz]) {
					continue;
				}
				int topY = topHeights[lx][lz];
				if (topY <= seaLevel + 2) {
					continue;
				}
				int openGround = findOpenNaturalGroundUnderOverhang(chunk, lx, lz, topY, seaLevel, minY);
				if (openGround != Integer.MIN_VALUE && !isEnclosedByWallsAt(chunk, lx, lz, Math.max(seaLevel, openGround + 1))) {
					underOverhangGroundY[lx][lz] = openGround;
				}
			}
		}

		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		BlockState dirt = Blocks.DIRT.defaultBlockState();
		BlockState sand = Blocks.SAND.defaultBlockState();
		BlockState gravel = Blocks.GRAVEL.defaultBlockState();
		BlockState clay = Blocks.CLAY.defaultBlockState();

		boolean modified = false;

		// Pre-pass (Stage 1+): Cleanly melt elevated Polar Ice / Snow caps ABOVE seaLevel into AIR and thaw
		// Mars Permafrost into soil — NEVER leaving floating water hills above seaLevel!
		// Also heals legacy elevated water-hill blocks left over in existing worlds when resting on Mars terrain/ice.
		if (targetStage >= 1) {
			for (int lx = 0; lx < 16; lx++) {
				for (int lz = 0; lz < 16; lz++) {
					if (playerProtected[lx][lz]) {
						continue;
					}
					int topY = topHeights[lx][lz];
					BlockState cap = getBlockFast(chunk, lx, topY + 1, lz);
					if (cap.is(Blocks.SNOW)) {
						if (setBlockFast(chunk, lx, topY + 1, lz, air, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
							modified = true;
						}
					}

					if (topY > seaLevel) {
						int scanFloor = Math.max(seaLevel + 1, topY - 8);
						for (int y = topY; y >= scanFloor; y--) {
							BlockState st = getBlockFast(chunk, lx, y, lz);
							if (isPureIceOrSnow(st)) {
								if (setBlockFast(chunk, lx, y, lz, air, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
									modified = true;
								}
							} else if (st.is(ModBlocks.MARS_PERMAFROST)) {
								// Frozen Martian soil thaws into earthy dirt/soil above seaLevel (ready for grass at Stage 2+)!
								if (setBlockFast(chunk, lx, y, lz, dirt, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
									modified = true;
								}
							} else if (st.is(Blocks.WATER) && isElevatedWaterHillBlock(chunk, lx, y, lz, seaLevel, minY)) {
								if (setBlockFast(chunk, lx, y, lz, air, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
									modified = true;
								}
							} else if (!st.isAir()) {
								// Reached solid bedrock/stone/regolith below the polar cap
								break;
							}
						}
						// Recompute actual solid surface topY after melting elevated ice/snow/water cap!
						int newTopY = topY;
						while (newTopY > minY + 4 && getBlockFast(chunk, lx, newTopY, lz).isAir()) {
							newTopY--;
						}
						topHeights[lx][lz] = newTopY;
					}
				}
			}
		}

		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				boolean underOverhang = false;
				int topY;
				if (playerProtected[lx][lz]) {
					if (underOverhangGroundY[lx][lz] == Integer.MIN_VALUE) {
						continue;
					}
					underOverhang = true;
					topY = underOverhangGroundY[lx][lz];
				} else {
					topY = topHeights[lx][lz];
				}

				// 1. Stage 1+: Melt ice/permafrost AT OR BELOW seaLevel & fill open valleys/basins cleanly up to flat seaLevel
				if (targetStage >= 1) {
					int meltFloor = Math.max(minY + 4, Math.min(topY, seaLevel) - 3);
					int meltCeiling = Math.min(topY, seaLevel);
					for (int y = meltFloor; y <= meltCeiling; y++) {
						BlockState st = getBlockFast(chunk, lx, y, lz);
						if (isPureIceOrSnow(st)) {
							if (setBlockFast(chunk, lx, y, lz, water, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
						} else if (st.is(ModBlocks.MARS_PERMAFROST)) {
							BlockState thawed = y < seaLevel ? sand : dirt;
							if (setBlockFast(chunk, lx, y, lz, thawed, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
						}
					}
					if (topY < seaLevel) {
						// Verify no low player-built roof sits right at/touching seaLevel (elevated overhangs are already validated!)
						boolean lowRoof = false;
						if (!underOverhang) {
							for (int ry = topY + 1; ry <= Math.min(maxY, seaLevel + 2); ry++) {
								BlockState rs = getBlockFast(chunk, lx, ry, lz);
								if (!rs.isAir() && !rs.is(Blocks.WATER) && !isMartianIce(rs)) {
									lowRoof = true;
									break;
								}
							}
						}
						if (!lowRoof) {
							// Replace submerged Martian regolith/rock/permafrost lakebed with realistic Sand / Gravel / Clay sediments!
							int bedHash = Math.abs((cp.x * 31 + lx) * 17 ^ (cp.z * 37 + lz) * 13) % 10;
							BlockState lakebed = bedHash < 5 ? sand : (bedHash < 8 ? gravel : clay);
							for (int by = topY; by >= Math.max(minY + 4, topY - 1); by--) {
								BlockState bs = getBlockFast(chunk, lx, by, lz);
								if (isMarsConvertibleSurface(bs) || bs.is(ModBlocks.MARS_PERMAFROST) || bs.is(Blocks.DIRT)) {
									if (setBlockFast(chunk, lx, by, lz, lakebed, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
										modified = true;
									}
								}
							}
							for (int y = topY + 1; y <= seaLevel; y++) {
								BlockState cur = getBlockFast(chunk, lx, y, lz);
								if (cur.isAir() || isPureIceOrSnow(cur)) {
									if (setBlockFast(chunk, lx, y, lz, water, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
										modified = true;
									}
								}
							}
						}
						continue; // Submerged column: do not plant grass underwater
					}
					// If top block is already water (at seaLevel from Stage 1), also convert its underwater Martian bed on Stage 2+!
					if (getBlockFast(chunk, lx, topY, lz).is(Blocks.WATER)) {
						int bedHash = Math.abs((cp.x * 31 + lx) * 17 ^ (cp.z * 37 + lz) * 13) % 10;
						BlockState lakebed = bedHash < 5 ? sand : (bedHash < 8 ? gravel : clay);
						for (int by = topY - 1; by >= Math.max(minY + 4, topY - 24); by--) {
							BlockState bs = getBlockFast(chunk, lx, by, lz);
							if (bs.is(Blocks.WATER)) {
								continue;
							}
							if (isMarsConvertibleSurface(bs) || bs.is(ModBlocks.MARS_PERMAFROST) || bs.is(Blocks.DIRT)) {
								if (setBlockFast(chunk, lx, by, lz, lakebed, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
									modified = true;
								}
							}
							break;
						}
						continue;
					}
				}

				// 2. Stage 2+: Green dry Martian plains/hills above seaLevel (leaving only steep vertical cliffs rocky!)
				if (targetStage >= 2 && topY >= seaLevel) {
					BlockState surface = getBlockFast(chunk, lx, topY, lz);
					BlockState above = getBlockFast(chunk, lx, topY + 1, lz);
					boolean canGreenSurface = isMarsConvertibleSurface(surface)
						|| surface.is(ModBlocks.MARS_PERMAFROST)
						|| surface.is(Blocks.DIRT);
					if (canGreenSurface && above.isAir()) {
						int slope = localSlope(topHeights, lx, lz, topY);
						if (topY == seaLevel && slope <= 2) {
							// Natural Martian shoreline sand rim right at sea level
							if (setBlockFast(chunk, lx, topY, lz, sand, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
						} else if (slope <= 5 && topY <= 118) {
							if (setBlockFast(chunk, lx, topY, lz, grass, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
							if (topY - 1 > minY + 4) {
								BlockState sub = getBlockFast(chunk, lx, topY - 1, lz);
								if (isMarsConvertibleSurface(sub) || sub.is(ModBlocks.MARS_PERMAFROST)) {
									setBlockFast(chunk, lx, topY - 1, lz, dirt, worldSurface, motionBlocking, motionNoLeaves, oceanFloor);
								}
							}
							if (!underOverhang) {
								BlockState flora = pickMarsFlora(targetStage, rand);
								if (flora != null) {
									setBlockFast(chunk, lx, topY + 1, lz, flora, worldSurface, motionBlocking, motionNoLeaves, oceanFloor);
								}
							}
						}
					} else if (!underOverhang && targetStage >= 3 && surface.is(Blocks.GRASS_BLOCK) && above.isAir() && rand.nextInt(18) == 0) {
						BlockState extra = pickMarsFlora(3, rand);
						if (extra != null) {
							if (setBlockFast(chunk, lx, topY + 1, lz, extra, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
						}
					}

					// Also convert exposed regolith ledges 1-3 blocks beneath slight terrain overhangs (eliminates stray red patches on slopes!)
					for (int ly = topY - 1; ly >= Math.max(seaLevel + 1, topY - 3); ly--) {
						BlockState ledge = getBlockFast(chunk, lx, ly, lz);
						if ((isMarsConvertibleSurface(ledge) || ledge.is(ModBlocks.MARS_PERMAFROST) || ledge.is(Blocks.DIRT))
							&& getBlockFast(chunk, lx, ly + 1, lz).isAir()) {
							if (setBlockFast(chunk, lx, ly, lz, grass, worldSurface, motionBlocking, motionNoLeaves, oceanFloor)) {
								modified = true;
							}
						}
					}
				}
			}
		}

		if (modified) {
			chunk.setUnsaved(true);
			if (resendToClients) {
				List<ServerPlayer> trackers = level.getChunkSource().chunkMap.getPlayers(cp, false);
				if (!trackers.isEmpty()) {
					ClientboundLevelChunkWithLightPacket pkt =
						new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);
					for (ServerPlayer sp : trackers) {
						sp.connection.send(pkt);
					}
				}
			}
		}
		return modified;
	}

	private static BlockState getBlockFast(LevelChunk chunk, int lx, int y, int lz) {
		int secIdx = chunk.getSectionIndex(y);
		if (secIdx < 0 || secIdx >= chunk.getSectionsCount()) {
			return Blocks.AIR.defaultBlockState();
		}
		LevelChunkSection section = chunk.getSection(secIdx);
		if (section.hasOnlyAir()) {
			return Blocks.AIR.defaultBlockState();
		}
		return section.getBlockState(lx, y & 15, lz);
	}

	private static boolean setBlockFast(
		LevelChunk chunk,
		int lx,
		int y,
		int lz,
		BlockState next,
		Heightmap worldSurface,
		Heightmap motionBlocking,
		Heightmap motionNoLeaves,
		Heightmap oceanFloor
	) {
		int secIdx = chunk.getSectionIndex(y);
		if (secIdx < 0 || secIdx >= chunk.getSectionsCount()) {
			return false;
		}
		LevelChunkSection section = chunk.getSection(secIdx);
		BlockState prev = section.getBlockState(lx, y & 15, lz);
		if (prev == next) {
			return false;
		}
		section.setBlockState(lx, y & 15, lz, next, false);
		worldSurface.update(lx, y, lz, next);
		motionBlocking.update(lx, y, lz, next);
		motionNoLeaves.update(lx, y, lz, next);
		oceanFloor.update(lx, y, lz, next);
		return true;
	}

	private static int localSlope(int[][] heights, int lx, int lz, int centerY) {
		int maxDiff = 0;
		if (lx > 0) maxDiff = Math.max(maxDiff, Math.abs(heights[lx - 1][lz] - centerY));
		if (lx < 15) maxDiff = Math.max(maxDiff, Math.abs(heights[lx + 1][lz] - centerY));
		if (lz > 0) maxDiff = Math.max(maxDiff, Math.abs(heights[lx][lz - 1] - centerY));
		if (lz < 15) maxDiff = Math.max(maxDiff, Math.abs(heights[lx][lz + 1] - centerY));
		return maxDiff;
	}

	private static boolean isPureIceOrSnow(BlockState state) {
		return state.is(Blocks.ICE)
			|| state.is(Blocks.PACKED_ICE)
			|| state.is(Blocks.BLUE_ICE)
			|| state.is(Blocks.SNOW_BLOCK)
			|| state.is(Blocks.SNOW);
	}

	private static boolean isMartianIce(BlockState state) {
		return isPureIceOrSnow(state) || state.is(ModBlocks.MARS_PERMAFROST);
	}

	/**
	 * Detects legacy elevated water-hill blocks (created when polar glacier hills above seaLevel
	 * were replaced 1:1 with water without fluid updates) while strictly leaving flat enclosed
	 * player-built ponds/farms intact.
	 */
	private static boolean isElevatedWaterHillBlock(
		LevelChunk chunk, int lx, int y, int lz, int seaLevel, int minY
	) {
		if (y <= seaLevel) {
			return false;
		}
		boolean exposedEdge = false;
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] d : dirs) {
			int nx = lx + d[0];
			int nz = lz + d[1];
			if (nx < 0 || nx > 15 || nz < 0 || nz > 15) {
				continue;
			}
			BlockState ns = getBlockFast(chunk, nx, y, nz);
			if (ns.isAir()) {
				exposedEdge = true;
				break;
			}
		}
		// Walk down through stacked water to verify natural Mars ground/ice directly underneath
		boolean marsBaseBelow = false;
		boolean permafrostBelow = false;
		for (int by = y - 1; by >= Math.max(minY + 4, y - 8); by--) {
			BlockState bs = getBlockFast(chunk, lx, by, lz);
			if (bs.is(Blocks.WATER) || isPureIceOrSnow(bs)) {
				continue;
			}
			permafrostBelow = bs.is(ModBlocks.MARS_PERMAFROST);
			marsBaseBelow = permafrostBelow || isMarsConvertibleSurface(bs);
			break;
		}
		return marsBaseBelow && (exposedEdge || permafrostBelow);
	}

	/**
	 * When an elevated structure/vault hovers above seaLevel (leaving >= 2 air blocks above the waterline
	 * and pure natural Mars ground underneath), returns the underlying natural ground Y so ocean water
	 * and seabed sediments fill cleanly underneath instead of leaving a dry square pit surrounded by water walls.
	 */
	private static int findOpenNaturalGroundUnderOverhang(
		LevelChunk chunk, int lx, int lz, int overhangTopY, int seaLevel, int minY
	) {
		// Require open air at seaLevel and seaLevel+1 (any solid block touching/below waterline stays protected)
		BlockState atSea = getBlockFast(chunk, lx, seaLevel, lz);
		BlockState aboveSea = getBlockFast(chunk, lx, seaLevel + 1, lz);
		if ((!atSea.isAir() && !atSea.is(Blocks.WATER)) || !aboveSea.isAir()) {
			return Integer.MIN_VALUE;
		}
		// Find bottom of the overhead structure; must sit at least 2 blocks above waterline
		int ceilingY = -1;
		for (int ry = seaLevel + 2; ry <= overhangTopY; ry++) {
			if (!getBlockFast(chunk, lx, ry, lz).isAir()) {
				ceilingY = ry;
				break;
			}
		}
		if (ceilingY < seaLevel + 2) {
			return Integer.MIN_VALUE;
		}
		// Scan downward from seaLevel to find the natural Mars seabed/floor with zero man-made blocks in between
		for (int y = seaLevel; y >= Math.max(minY + 4, seaLevel - 40); y--) {
			BlockState st = getBlockFast(chunk, lx, y, lz);
			if (st.isAir() || st.is(Blocks.WATER) || isPureIceOrSnow(st)) {
				continue;
			}
			if (isNaturalMarsColumnTop(st)) {
				return y;
			}
			// Hit a non-Mars floor/machine/chest/torch -> player interior! Protect it.
			return Integer.MIN_VALUE;
		}
		return Integer.MIN_VALUE;
	}

	/**
	 * Returns true if all 4 cardinal directions at {@code checkY} hit solid non-Mars wall blocks within the chunk,
	 * distinguishing a walled player bunker from an open floating vault/bridge hovering over the ocean.
	 */
	private static boolean isEnclosedByWallsAt(LevelChunk chunk, int lx, int lz, int checkY) {
		int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		int walledSides = 0;
		for (int[] d : dirs) {
			int x = lx + d[0];
			int z = lz + d[1];
			boolean hitWall = false;
			while (x >= 0 && x < 16 && z >= 0 && z < 16) {
				BlockState st = getBlockFast(chunk, x, checkY, z);
				if (st.is(Blocks.WATER)) {
					// Reached open ocean -> NOT enclosed!
					hitWall = false;
					break;
				}
				if (!st.isAir() && !isNaturalMarsColumnTop(st)) {
					hitWall = true;
					break;
				}
				x += d[0];
				z += d[1];
			}
			if (hitWall) {
				walledSides++;
			}
		}
		return walledSides >= 4;
	}

	private static boolean isNaturalMarsColumnTop(BlockState state) {
		return isMarsConvertibleSurface(state)
			|| isMartianIce(state)
			|| state.is(Blocks.WATER)
			|| state.is(Blocks.GRASS_BLOCK)
			|| state.is(Blocks.DIRT)
			|| state.is(Blocks.SAND)
			|| state.is(Blocks.GRAVEL)
			|| state.is(Blocks.SNOW_BLOCK);
	}

	private static boolean isNaturalMarsFoliage(BlockState state) {
		return state.is(Blocks.SHORT_GRASS)
			|| state.is(Blocks.FERN)
			|| state.is(Blocks.DANDELION)
			|| state.is(Blocks.POPPY)
			|| state.is(ModBlocks.MARS_BIO_BLOOM)
			|| state.is(Blocks.SNOW);
	}

	/**
	 * Single-block helper retained for targeted tests and external compat triggers.
	 */
	public static boolean tryTransformAt(
		ServerLevel level,
		BlockPos samplePos,
		MarsProgressSnapshot snapshot,
		RandomSource random
	) {
		if (snapshot.liquidWaterReady()) {
			BlockState state = level.getBlockState(samplePos);
			if (isMartianIce(state)) {
				level.setBlock(samplePos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				return true;
			}
		}

		if (snapshot.floraReady()) {
			BlockPos topEmpty = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, samplePos);
			BlockPos groundPos = topEmpty.below();
			BlockState groundState = level.getBlockState(groundPos);
			if (isMarsConvertibleSurface(groundState) && level.isEmptyBlock(topEmpty)) {
				level.setBlock(groundPos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
				BlockState flora = pickMarsFlora(2, random);
				if (flora != null) {
					level.setBlock(topEmpty, flora, Block.UPDATE_CLIENTS);
				}
				return true;
			}
		}
		return false;
	}

	private static boolean isMarsConvertibleSurface(BlockState state) {
		if (state.is(ModBlocks.MARS_REGOLITH)
			|| state.is(ModBlocks.MARS_IRON_OXIDE_STONE)
			|| state.is(ModBlocks.MARS_BASALT)
			|| state.is(Blocks.RED_SAND)
			|| state.is(Blocks.RED_SANDSTONE)
			|| state.is(Blocks.TERRACOTTA)
			|| state.is(Blocks.ORANGE_TERRACOTTA)
			|| state.is(Blocks.RED_TERRACOTTA)) {
			return true;
		}
		String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return (path.contains("mars_surface")
			|| path.contains("mars_subsurface")
			|| path.equals("mars_sand")
			|| path.equals("mars_stone")) && !path.contains("ore");
	}

	/**
	 * Keeps Mars Bio-Bloom genuinely rare and rewarding (~1/68 in Stage 2, ~1/52 in Stage 3).
	 */
	private static BlockState pickMarsFlora(int stage, RandomSource random) {
		int roll = random.nextInt(stage >= 3 ? 52 : 68);
		if (roll == 0) {
			return ModBlocks.MARS_BIO_BLOOM.defaultBlockState();
		}
		if (roll <= 14) {
			return Blocks.SHORT_GRASS.defaultBlockState();
		}
		if (roll <= 19) {
			return Blocks.FERN.defaultBlockState();
		}
		if (stage >= 3 && roll == 20) {
			return Blocks.DANDELION.defaultBlockState();
		}
		return null;
	}
}
