package com.galacticpurpose.client.render;

import com.galacticpurpose.entity.TieredBossEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * Unified custom-geometry HierarchicalModel supporting 14 distinct alien creature and boss rigs
 * with procedural gait, wing-flap, melee attack swings, boss windup/cast/roar choreography,
 * aquatic banking, and fixed anatomical joint hierarchies.
 */
public class ExoCreatureModel<T extends Mob> extends HierarchicalModel<T> {
	public enum RigType {
		SOLAR_SCORCHER,
		DUST_BURROWER,
		BASALT_STALKER,
		PYROCLAST_GOLEM,
		ABYSSAL_LURKER,
		LUMINOUS_SEA_DRIFTER,
		CRYO_PHASE_WISP,
		VOID_CRAWLER,
		LUMINOUS_GRAZER,
		AETHER_MANTA,
		IGNIS_FOUNDRY_WARDEN,
		CHARYBDIS_LEVIATHAN,
		ORPHEUS_SINGULARITY_SENTINEL,
		EREBUS_ARK_COLOSSUS
	}

	private final ModelPart root;
	private final RigType rigType;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart neck;
	private final ModelPart armL;
	private final ModelPart armR;
	private final ModelPart legFL;
	private final ModelPart legFR;
	private final ModelPart legBL;
	private final ModelPart legBR;
	private final ModelPart wingL;
	private final ModelPart wingR;
	private final ModelPart tail;
	private final ModelPart orbitA;
	private final ModelPart orbitB;
	private final ModelPart core;

	private final float orbitABaseY;
	private final float coreBaseY;

	public ExoCreatureModel(ModelPart root, RigType rigType) {
		this.root = root;
		this.rigType = rigType;
		this.body = optional(root, "body");
		this.neck = optional(root, "neck");
		// Support head nested under neck (e.g. LuminousGrazer) as well as direct root child
		ModelPart h = optional(root, "head");
		if (h == null && this.neck != null) {
			h = optional(this.neck, "head");
		}
		this.head = h;
		this.armL = optional(root, "armL");
		this.armR = optional(root, "armR");
		this.legFL = optional(root, "legFL");
		this.legFR = optional(root, "legFR");
		this.legBL = optional(root, "legBL");
		this.legBR = optional(root, "legBR");
		this.wingL = optional(root, "wingL");
		this.wingR = optional(root, "wingR");
		this.tail = optional(root, "tail");
		this.orbitA = optional(root, "orbitA");
		this.orbitB = optional(root, "orbitB");
		this.core = optional(root, "core");
		this.orbitABaseY = this.orbitA != null ? this.orbitA.y : 0.0f;
		this.coreBaseY = this.core != null ? this.core.y : 0.0f;
	}

	private static ModelPart optional(ModelPart parent, String name) {
		return parent.hasChild(name) ? parent.getChild(name) : null;
	}

	@Override
	public ModelPart root() {
		return this.root;
	}

	@Override
	public void setupAnim(
		T entity,
		float limbSwing,
		float limbSwingAmount,
		float ageInTicks,
		float netHeadYaw,
		float headPitch
	) {
		this.root.getAllParts().forEach(ModelPart::resetPose);

		float headYawRad = netHeadYaw * ((float) Math.PI / 180.0f);
		float headPitchRad = headPitch * ((float) Math.PI / 180.0f);
		float swing = Mth.sin(this.attackTime * (float) Math.PI);

		int bossPhase = TieredBossEntity.PHASE_IDLE;
		float windupFrac = 0.0f;
		boolean bossEnraged = false;
		if (entity instanceof TieredBossEntity boss) {
			bossPhase = boss.combatPhase();
			windupFrac = Mth.clamp(boss.windupTicks() / (float) TieredBossEntity.WINDUP_DURATION_TICKS, 0.0f, 1.0f);
			bossEnraged = boss.isEnragedSynced();
		}

		// Subtle breathing / hovering body motion + aquatic/soaring banking
		if (this.body != null) {
			this.body.xRot = 0.035f * Mth.sin(ageInTicks * 0.11f);
			if (this.rigType == RigType.AETHER_MANTA || this.rigType == RigType.ABYSSAL_LURKER || this.rigType == RigType.CHARYBDIS_LEVIATHAN) {
				this.body.zRot = Mth.clamp(-headYawRad * 0.35f, -0.35f, 0.35f);
				this.body.xRot += Mth.clamp(headPitchRad * 0.35f, -0.30f, 0.30f);
			}
		}

		if (this.neck != null) {
			this.neck.yRot = headYawRad * 0.42f;
			this.neck.xRot = 0.08f * Mth.sin(ageInTicks * 0.10f) + headPitchRad * 0.25f;
			if (this.head != null) {
				this.head.yRot = headYawRad * 0.48f;
				this.head.xRot = headPitchRad * 0.45f;
			}
		} else if (this.head != null) {
			this.head.yRot = headYawRad * 0.72f;
			this.head.xRot = headPitchRad * 0.62f;
			if (bossPhase == TieredBossEntity.PHASE_ROAR) {
				this.head.xRot -= 0.45f + 0.12f * Mth.sin(ageInTicks * 1.4f);
			} else if (bossPhase == TieredBossEntity.PHASE_WINDUP) {
				this.head.xRot -= 0.25f * windupFrac;
			} else if (swing > 0.01f) {
				this.head.xRot += swing * 0.38f;
			}
		}

		float strideA = Mth.cos(limbSwing * 0.6662f) * 1.1f * limbSwingAmount;
		float strideB = Mth.cos(limbSwing * 0.6662f + (float) Math.PI) * 1.1f * limbSwingAmount;

		if (this.armL != null) {
			float baseL = strideB * 0.85f + (isHoveringRig() ? -0.32f + 0.12f * Mth.sin(ageInTicks * 0.15f) : 0.0f);
			if (bossPhase == TieredBossEntity.PHASE_WINDUP) {
				this.armL.xRot = Mth.lerp(windupFrac, baseL, -2.55f);
				this.armL.zRot = -0.35f * windupFrac;
			} else if (bossPhase == TieredBossEntity.PHASE_CASTING) {
				this.armL.xRot = -0.95f;
				this.armL.zRot = -0.55f;
			} else if (bossPhase == TieredBossEntity.PHASE_ROAR) {
				this.armL.xRot = -1.75f + 0.18f * Mth.sin(ageInTicks * 1.2f);
				this.armL.zRot = -0.68f;
			} else {
				this.armL.xRot = baseL - swing * 1.65f;
				this.armL.zRot = -swing * 0.28f;
			}
		}
		if (this.armR != null) {
			float baseR = strideA * 0.85f + (isHoveringRig() ? -0.32f - 0.12f * Mth.sin(ageInTicks * 0.15f) : 0.0f);
			if (bossPhase == TieredBossEntity.PHASE_WINDUP) {
				this.armR.xRot = Mth.lerp(windupFrac, baseR, -2.55f);
				this.armR.zRot = 0.35f * windupFrac;
			} else if (bossPhase == TieredBossEntity.PHASE_CASTING) {
				this.armR.xRot = -0.95f;
				this.armR.zRot = 0.55f;
			} else if (bossPhase == TieredBossEntity.PHASE_ROAR) {
				this.armR.xRot = -1.75f + 0.18f * Mth.sin(ageInTicks * 1.2f);
				this.armR.zRot = 0.68f;
			} else {
				this.armR.xRot = baseR - swing * 1.45f;
				this.armR.zRot = swing * 0.28f;
			}
		}
		if (this.legFL != null) {
			this.legFL.xRot = strideA;
		}
		if (this.legFR != null) {
			this.legFR.xRot = strideB;
		}
		if (this.legBL != null) {
			this.legBL.xRot = strideB;
		}
		if (this.legBR != null) {
			this.legBR.xRot = strideA;
		}

		float wingSpeed = (this.rigType == RigType.AETHER_MANTA) ? 0.22f : (bossEnraged ? 0.44f : 0.32f);
		float wingAmp = (bossPhase == TieredBossEntity.PHASE_WINDUP || bossPhase == TieredBossEntity.PHASE_CASTING) ? 0.68f : 0.42f;
		float wingWave = Mth.sin(ageInTicks * wingSpeed) * wingAmp;
		if (this.rigType == RigType.LUMINOUS_SEA_DRIFTER) {
			// Gentle dangling jellyfish side tentacles swaying instead of rigid flapping
			if (this.wingL != null) {
				this.wingL.xRot = Mth.sin(ageInTicks * 0.14f) * 0.22f;
				this.wingL.zRot = 0.12f + Mth.cos(ageInTicks * 0.12f) * 0.14f;
			}
			if (this.wingR != null) {
				this.wingR.xRot = Mth.cos(ageInTicks * 0.14f) * 0.22f;
				this.wingR.zRot = -0.12f - Mth.sin(ageInTicks * 0.12f) * 0.14f;
			}
		} else {
			if (this.wingL != null) {
				this.wingL.zRot = wingWave;
			}
			if (this.wingR != null) {
				this.wingR.zRot = -wingWave;
			}
		}

		if (this.tail != null) {
			if (this.rigType == RigType.LUMINOUS_SEA_DRIFTER) {
				// Natural jellyfish central tentacle sway (never spins like a drill!)
				this.tail.xRot = Mth.sin(ageInTicks * 0.16f) * 0.24f;
				this.tail.zRot = Mth.cos(ageInTicks * 0.13f) * 0.18f;
			} else {
				float tailRate = bossEnraged ? 0.38f : 0.28f;
				this.tail.yRot = Mth.sin(ageInTicks * tailRate + limbSwing * 0.5f) * 0.38f;
			}
		}

		float orbitSpeed = bossPhase == TieredBossEntity.PHASE_WINDUP
			? (0.09f + windupFrac * 0.26f)
			: (bossEnraged ? 0.16f : 0.09f);
		if (this.orbitA != null) {
			this.orbitA.yRot = ageInTicks * orbitSpeed;
			// Relative to initial pose Y so Colossus shoulder pylons & Orpheus stay properly aligned!
			this.orbitA.y = this.orbitABaseY + Mth.sin(ageInTicks * 0.14f) * 1.35f
				- (bossPhase == TieredBossEntity.PHASE_WINDUP ? windupFrac * 2.5f : 0.0f);
		}
		if (this.orbitB != null) {
			this.orbitB.yRot = -ageInTicks * (orbitSpeed * 1.4f);
			this.orbitB.zRot = Mth.sin(ageInTicks * 0.08f) * 0.28f;
		}
		if (this.core != null) {
			if (this.rigType == RigType.CRYO_PHASE_WISP
				|| this.rigType == RigType.ORPHEUS_SINGULARITY_SENTINEL
				|| this.rigType == RigType.PYROCLAST_GOLEM) {
				// True hovering floating-core rigs tumble smoothly in space
				this.core.yRot = ageInTicks * (bossEnraged ? 0.24f : 0.14f);
				this.core.xRot = ageInTicks * 0.07f;
				this.core.y = this.coreBaseY + Mth.sin(ageInTicks * 0.12f) * 0.9f;
			} else if (this.rigType == RigType.LUMINOUS_SEA_DRIFTER) {
				// Bioluminescent jellyfish bell pulses vertically without somersaulting
				this.core.y = this.coreBaseY + Mth.sin(ageInTicks * 0.16f) * 0.85f;
			} else if (this.rigType == RigType.EREBUS_ARK_COLOSSUS) {
				// Chest reactor stays anchored in torso socket with subtle spin on Z
				this.core.zRot = ageInTicks * (bossEnraged ? 0.16f : 0.07f);
			}
		}
	}

	private boolean isHoveringRig() {
		return this.rigType == RigType.CRYO_PHASE_WISP
			|| this.rigType == RigType.ORPHEUS_SINGULARITY_SENTINEL
			|| this.rigType == RigType.PYROCLAST_GOLEM;
	}

	public static LayerDefinition createLayer(RigType rig) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		switch (rig) {
			case SOLAR_SCORCHER -> buildScorcher(root);
			case DUST_BURROWER -> buildBurrower(root);
			case BASALT_STALKER -> buildTripod(root);
			case PYROCLAST_GOLEM -> buildPyroclast(root);
			case ABYSSAL_LURKER -> buildLurker(root);
			case LUMINOUS_SEA_DRIFTER -> buildSeaDrifter(root);
			case CRYO_PHASE_WISP -> buildCryoWisp(root);
			case VOID_CRAWLER -> buildVoidCrawler(root);
			case LUMINOUS_GRAZER -> buildGrazer(root);
			case AETHER_MANTA -> buildManta(root);
			case IGNIS_FOUNDRY_WARDEN -> buildIgnisWarden(root);
			case CHARYBDIS_LEVIATHAN -> buildCharybdis(root);
			case ORPHEUS_SINGULARITY_SENTINEL -> buildOrpheus(root);
			case EREBUS_ARK_COLOSSUS -> buildArkColossus(root);
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	private static void buildScorcher(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-4.0f, -3.0f, -7.0f, 8, 6, 14)
				.texOffs(68, 26).addBox(-1.0f, -6.0f, -5.0f, 2, 3, 10),
			PartPose.offset(0.0f, 14.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-3.5f, -3.5f, -7.0f, 7, 6, 8)
				.texOffs(64, 0).addBox(-2.5f, -6.0f, -3.0f, 5, 3, 2),
			PartPose.offset(0.0f, 12.0f, -7.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 10),
			PartPose.offset(0.0f, 13.0f, 7.0f));
		addQuadLegs(root, 4.0f, 17.0f, -5.0f, 5.0f, 3, 7);
	}

	private static void buildBurrower(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-5.0f, -3.0f, -6.0f, 10, 5, 11)
				.texOffs(68, 26).addBox(-4.0f, -4.0f, -4.0f, 8, 2, 8),
			PartPose.offset(0.0f, 20.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -2.5f, -5.0f, 8, 5, 5)
				.texOffs(64, 0).addBox(-4.5f, 0.0f, -8.0f, 2, 2, 4)
				.texOffs(96, 0).addBox(2.5f, 0.0f, -8.0f, 2, 2, 4),
			PartPose.offset(0.0f, 20.5f, -6.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-3.5f, -2.0f, 0.0f, 7, 4, 9),
			PartPose.offset(0.0f, 20.5f, 5.0f));
		addQuadLegs(root, 5.0f, 20.0f, -4.0f, 4.0f, 3, 4);
	}

	private static void buildTripod(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-5.0f, -4.0f, -5.0f, 10, 7, 10),
			PartPose.offset(0.0f, 9.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-3.5f, -5.0f, -5.0f, 7, 6, 7),
			PartPose.offset(0.0f, 4.5f, -1.0f));
		root.addOrReplaceChild("legFL",
			CubeListBuilder.create().texOffs(56, 89).addBox(-1.5f, 0.0f, -1.5f, 3, 13, 3),
			PartPose.offset(-4.0f, 11.0f, -3.5f));
		root.addOrReplaceChild("legFR",
			CubeListBuilder.create().texOffs(56, 89).addBox(-1.5f, 0.0f, -1.5f, 3, 13, 3),
			PartPose.offset(4.0f, 11.0f, -3.5f));
		root.addOrReplaceChild("legBL",
			CubeListBuilder.create().texOffs(82, 89).addBox(-2.0f, 0.0f, -1.5f, 4, 13, 4),
			PartPose.offset(0.0f, 11.0f, 4.5f));
	}

	private static void buildPyroclast(PartDefinition root) {
		root.addOrReplaceChild("core",
			CubeListBuilder.create().texOffs(0, 58).addBox(-4.5f, -4.5f, -4.5f, 9, 9, 9),
			PartPose.offset(0.0f, 11.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -4.0f, -4.0f, 8, 7, 8)
				.texOffs(64, 0).addBox(-6.0f, -6.0f, -1.0f, 2, 4, 2)
				.texOffs(96, 0).addBox(4.0f, -6.0f, -1.0f, 2, 4, 2),
			PartPose.offset(0.0f, 3.0f, 0.0f));
		root.addOrReplaceChild("armL",
			CubeListBuilder.create().texOffs(0, 89).addBox(-2.5f, 0.0f, -2.5f, 5, 11, 5),
			PartPose.offset(-7.5f, 7.0f, 0.0f));
		root.addOrReplaceChild("armR",
			CubeListBuilder.create().texOffs(28, 89).addBox(-2.5f, 0.0f, -2.5f, 5, 11, 5),
			PartPose.offset(7.5f, 7.0f, 0.0f));
		root.addOrReplaceChild("orbitA",
			CubeListBuilder.create().texOffs(84, 89).addBox(-9.0f, -2.0f, -2.0f, 3, 6, 4)
				.texOffs(104, 89).addBox(6.0f, -2.0f, -2.0f, 3, 6, 4),
			PartPose.offset(0.0f, 11.0f, 0.0f));
	}

	private static void buildLurker(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-4.5f, -3.5f, -7.0f, 9, 7, 15)
				.texOffs(68, 26).addBox(-1.0f, -8.5f, -3.0f, 2, 5, 9),
			PartPose.offset(0.0f, 15.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -3.0f, -7.0f, 8, 6, 7),
			PartPose.offset(0.0f, 15.0f, -7.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-2.5f, -2.5f, 0.0f, 5, 5, 10)
				.texOffs(56, 89).addBox(-0.5f, -5.0f, 8.0f, 1, 10, 5),
			PartPose.offset(0.0f, 15.0f, 8.0f));
		root.addOrReplaceChild("wingL",
			CubeListBuilder.create().texOffs(56, 58).addBox(-8.0f, -0.5f, -3.0f, 8, 1, 7),
			PartPose.offset(-4.5f, 15.0f, -1.0f));
		root.addOrReplaceChild("wingR",
			CubeListBuilder.create().texOffs(56, 73).addBox(0.0f, -0.5f, -3.0f, 8, 1, 7),
			PartPose.offset(4.5f, 15.0f, -1.0f));
	}

	private static void buildSeaDrifter(PartDefinition root) {
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-7.0f, -5.0f, -7.0f, 14, 7, 14),
			PartPose.offset(0.0f, 12.0f, 0.0f));
		root.addOrReplaceChild("core",
			CubeListBuilder.create().texOffs(0, 58).addBox(-3.5f, 0.0f, -3.5f, 7, 5, 7),
			PartPose.offset(0.0f, 14.0f, 0.0f));
		root.addOrReplaceChild("wingL",
			CubeListBuilder.create().texOffs(56, 58).addBox(-2.0f, 0.0f, -2.0f, 3, 9, 3),
			PartPose.offset(-4.5f, 14.0f, 0.0f));
		root.addOrReplaceChild("wingR",
			CubeListBuilder.create().texOffs(56, 73).addBox(-1.0f, 0.0f, -2.0f, 3, 9, 3),
			PartPose.offset(4.5f, 14.0f, 0.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-2.0f, 0.0f, -2.0f, 4, 10, 4),
			PartPose.offset(0.0f, 14.5f, 0.0f));
	}

	private static void buildCryoWisp(PartDefinition root) {
		root.addOrReplaceChild("core",
			CubeListBuilder.create().texOffs(0, 58).addBox(-4.0f, -4.0f, -4.0f, 8, 8, 8),
			PartPose.offset(0.0f, 11.0f, 0.0f));
		root.addOrReplaceChild("orbitA",
			CubeListBuilder.create().texOffs(84, 89).addBox(-9.0f, -3.0f, -1.5f, 3, 6, 3)
				.texOffs(104, 89).addBox(6.0f, -3.0f, -1.5f, 3, 6, 3),
			PartPose.offset(0.0f, 11.0f, 0.0f));
		root.addOrReplaceChild("orbitB",
			CubeListBuilder.create().texOffs(84, 105).addBox(-1.5f, -2.5f, -9.0f, 3, 5, 3)
				.texOffs(104, 105).addBox(-1.5f, -2.5f, 6.0f, 3, 5, 3),
			PartPose.offset(0.0f, 11.0f, 0.0f));
	}

	private static void buildVoidCrawler(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-5.5f, -3.0f, -5.5f, 11, 5, 11)
				.texOffs(68, 26).addBox(-2.5f, -7.0f, -2.0f, 5, 4, 7),
			PartPose.offset(0.0f, 18.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -3.0f, -5.0f, 8, 5, 5),
			PartPose.offset(0.0f, 18.0f, -5.5f));
		addQuadLegs(root, 5.5f, 18.0f, -4.0f, 4.0f, 3, 6);
	}

	private static void buildGrazer(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-6.0f, -5.0f, -9.0f, 12, 10, 18),
			PartPose.offset(0.0f, 10.0f, 1.0f));
		PartDefinition neck = root.addOrReplaceChild("neck",
			CubeListBuilder.create().texOffs(0, 58).addBox(-2.5f, -11.0f, -3.0f, 5, 12, 6),
			PartPose.offset(0.0f, 8.0f, -7.0f));
		// Child of neck so head pivots anatomically at the top of the neck without detaching!
		neck.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-3.5f, -3.0f, -7.0f, 7, 5, 8),
			PartPose.offset(0.0f, -11.0f, 0.0f));
		addQuadLegs(root, 4.0f, 15.0f, -6.0f, 6.0f, 4, 9);
	}

	private static void buildManta(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-5.0f, -2.0f, -9.0f, 10, 4, 18),
			PartPose.offset(0.0f, 14.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -2.0f, -5.0f, 8, 4, 5),
			PartPose.offset(0.0f, 14.0f, -9.0f));
		root.addOrReplaceChild("wingL",
			CubeListBuilder.create().texOffs(56, 58).addBox(-15.0f, -1.0f, -6.0f, 15, 2, 12),
			PartPose.offset(-5.0f, 14.0f, -1.0f));
		root.addOrReplaceChild("wingR",
			CubeListBuilder.create().texOffs(56, 73).addBox(0.0f, -1.0f, -6.0f, 15, 2, 12),
			PartPose.offset(5.0f, 14.0f, -1.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-1.0f, -1.0f, 0.0f, 2, 2, 15),
			PartPose.offset(0.0f, 14.0f, 9.0f));
	}

	private static void buildIgnisWarden(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-8.0f, -8.0f, -5.0f, 16, 15, 10)
				.texOffs(68, 26).addBox(-5.0f, -11.0f, 1.0f, 3, 4, 3)
				.texOffs(102, 26).addBox(2.0f, -11.0f, 1.0f, 3, 4, 3),
			PartPose.offset(0.0f, 2.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -5.0f, -5.0f, 10, 9, 10),
			PartPose.offset(0.0f, -10.0f, -1.0f));
		root.addOrReplaceChild("armL",
			CubeListBuilder.create().texOffs(0, 89).addBox(-3.5f, -2.0f, -3.5f, 6, 18, 7),
			PartPose.offset(-10.5f, -3.0f, 0.0f));
		root.addOrReplaceChild("armR",
			CubeListBuilder.create().texOffs(28, 89).addBox(-2.5f, -2.0f, -3.5f, 6, 18, 7),
			PartPose.offset(10.5f, -3.0f, 0.0f));
		root.addOrReplaceChild("legFL",
			CubeListBuilder.create().texOffs(56, 89).addBox(-3.0f, 0.0f, -3.0f, 6, 15, 6),
			PartPose.offset(-4.5f, 9.0f, 0.0f));
		root.addOrReplaceChild("legFR",
			CubeListBuilder.create().texOffs(56, 89).addBox(-3.0f, 0.0f, -3.0f, 6, 15, 6),
			PartPose.offset(4.5f, 9.0f, 0.0f));
	}

	private static void buildCharybdis(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-7.0f, -5.0f, -9.0f, 14, 10, 18)
				.texOffs(68, 26).addBox(-1.5f, -11.0f, -5.0f, 3, 6, 12),
			PartPose.offset(0.0f, 13.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-6.0f, -4.5f, -9.0f, 12, 9, 9),
			PartPose.offset(0.0f, 13.0f, -9.0f));
		root.addOrReplaceChild("wingL",
			CubeListBuilder.create().texOffs(56, 58).addBox(-13.0f, -1.0f, -4.0f, 13, 2, 10),
			PartPose.offset(-7.0f, 13.0f, -1.0f));
		root.addOrReplaceChild("wingR",
			CubeListBuilder.create().texOffs(56, 73).addBox(0.0f, -1.0f, -4.0f, 13, 2, 10),
			PartPose.offset(7.0f, 13.0f, -1.0f));
		root.addOrReplaceChild("tail",
			CubeListBuilder.create().texOffs(0, 89).addBox(-3.5f, -3.5f, 0.0f, 7, 7, 16),
			PartPose.offset(0.0f, 13.0f, 9.0f));
	}

	private static void buildOrpheus(PartDefinition root) {
		root.addOrReplaceChild("core",
			CubeListBuilder.create().texOffs(0, 58).addBox(-5.5f, -5.5f, -5.5f, 11, 11, 11),
			PartPose.offset(0.0f, 5.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -5.0f, -4.0f, 8, 8, 8),
			PartPose.offset(0.0f, -4.5f, 0.0f));
		root.addOrReplaceChild("orbitA",
			CubeListBuilder.create().texOffs(84, 89).addBox(-13.0f, -2.0f, -2.0f, 4, 9, 4)
				.texOffs(104, 89).addBox(9.0f, -2.0f, -2.0f, 4, 9, 4),
			PartPose.offset(0.0f, 5.0f, 0.0f));
		root.addOrReplaceChild("orbitB",
			CubeListBuilder.create().texOffs(84, 105).addBox(-2.0f, -2.0f, -13.0f, 4, 9, 4)
				.texOffs(104, 105).addBox(-2.0f, -2.0f, 9.0f, 4, 9, 4),
			PartPose.offset(0.0f, 5.0f, 0.0f));
	}

	private static void buildArkColossus(PartDefinition root) {
		root.addOrReplaceChild("body",
			CubeListBuilder.create().texOffs(0, 26).addBox(-9.0f, -9.0f, -5.5f, 18, 17, 11),
			PartPose.offset(0.0f, 0.0f, 0.0f));
		root.addOrReplaceChild("core",
			CubeListBuilder.create().texOffs(0, 58).addBox(-3.5f, -3.5f, -6.5f, 7, 7, 3),
			PartPose.offset(0.0f, 0.0f, 0.0f));
		root.addOrReplaceChild("head",
			CubeListBuilder.create().texOffs(0, 0).addBox(-5.0f, -6.0f, -5.0f, 10, 10, 10)
				.texOffs(64, 0).addBox(-7.0f, -10.0f, -2.0f, 3, 5, 4)
				.texOffs(96, 0).addBox(4.0f, -10.0f, -2.0f, 3, 5, 4),
			PartPose.offset(0.0f, -12.0f, 0.0f));
		root.addOrReplaceChild("armL",
			CubeListBuilder.create().texOffs(0, 89).addBox(-4.0f, -2.0f, -3.5f, 6, 18, 7),
			PartPose.offset(-12.0f, -6.0f, 0.0f));
		root.addOrReplaceChild("armR",
			CubeListBuilder.create().texOffs(28, 89).addBox(-2.0f, -2.0f, -3.5f, 6, 18, 7),
			PartPose.offset(12.0f, -6.0f, 0.0f));
		root.addOrReplaceChild("legFL",
			CubeListBuilder.create().texOffs(56, 89).addBox(-3.0f, 0.0f, -3.0f, 6, 16, 6),
			PartPose.offset(-5.0f, 8.0f, 0.0f));
		root.addOrReplaceChild("legFR",
			CubeListBuilder.create().texOffs(56, 89).addBox(-3.0f, 0.0f, -3.0f, 6, 16, 6),
			PartPose.offset(5.0f, 8.0f, 0.0f));
		root.addOrReplaceChild("orbitA",
			CubeListBuilder.create().texOffs(84, 89).addBox(-14.0f, -14.0f, -1.5f, 3, 6, 3)
				.texOffs(104, 89).addBox(11.0f, -14.0f, -1.5f, 3, 6, 3),
			PartPose.offset(0.0f, 0.0f, 0.0f));
	}

	private static void addQuadLegs(
		PartDefinition root, float spreadX, float yOffset, float zFront, float zBack, int width, int height
	) {
		CubeListBuilder leg = CubeListBuilder.create().texOffs(56, 89).addBox(-width * 0.5f, 0.0f, -width * 0.5f, width, height, width);
		root.addOrReplaceChild("legFL", leg, PartPose.offset(-spreadX, yOffset, zFront));
		root.addOrReplaceChild("legFR", leg, PartPose.offset(spreadX, yOffset, zFront));
		root.addOrReplaceChild("legBL", leg, PartPose.offset(-spreadX, yOffset, zBack));
		root.addOrReplaceChild("legBR", leg, PartPose.offset(spreadX, yOffset, zBack));
	}
}
