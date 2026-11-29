package com.galacticpurpose.entity;

import com.galacticpurpose.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

/**
 * Sanctuary celestial sky-glider that soars serenely high above Aetherwood groves and Erebus-lit plains.
 */
public class AetherMantaEntity extends FlyingMob {
	public AetherMantaEntity(EntityType<? extends AetherMantaEntity> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 10, true);
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return FlyingMob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.FLYING_SPEED, 0.55)
			.add(Attributes.MOVEMENT_SPEED, 0.35);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new FlyingPathNavigation(this, level);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new SoarAboveCanopyGoal(this));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level().isClientSide && this.tickCount % 6 == 0) {
			this.level().addParticle(
				ParticleTypes.END_ROD,
				this.getRandomX(0.9), this.getY(), this.getRandomZ(0.9),
				0.0, -0.02, 0.0
			);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PHANTOM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PHANTOM_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.35f;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		this.spawnAtLocation(new ItemStack(ModItems.AETHER_FRUIT, 1 + this.random.nextInt(2)));
	}

	private static class SoarAboveCanopyGoal extends Goal {
		private final AetherMantaEntity manta;

		SoarAboveCanopyGoal(AetherMantaEntity manta) {
			this.manta = manta;
			this.setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return !this.manta.getMoveControl().hasWanted() && this.manta.getRandom().nextInt(15) == 0;
		}

		@Override
		public boolean canContinueToUse() {
			return false;
		}

		@Override
		public void start() {
			double tx = this.manta.getX() + (this.manta.getRandom().nextDouble() - 0.5) * 34.0;
			double tz = this.manta.getZ() + (this.manta.getRandom().nextDouble() - 0.5) * 34.0;
			int surfaceY = this.manta.level().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) tx, (int) tz);
			double ty = Math.max(surfaceY + 12.0, this.manta.getY() + (this.manta.getRandom().nextDouble() - 0.4) * 8.0);
			BlockPos target = BlockPos.containing(tx, Math.min(170.0, ty), tz);
			if (this.manta.level().isEmptyBlock(target)) {
				this.manta.getMoveControl().setWantedPosition(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 1.0);
			}
		}
	}
}
