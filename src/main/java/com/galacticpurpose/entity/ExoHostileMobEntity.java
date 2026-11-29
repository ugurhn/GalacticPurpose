package com.galacticpurpose.entity;

import com.galacticpurpose.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Shared AI & planetary combat traits for terrestrial and floating hostile exoplanet lifeforms.
 */
public class ExoHostileMobEntity extends Monster {
	public enum Archetype {
		SOLAR_SCORCHER(26.0, 5.5, 0.34, 24.0, true, true, false, false),
		DUST_BURROWER(22.0, 4.5, 0.36, 22.0, true, false, false, false),
		BASALT_STALKER(34.0, 7.0, 0.29, 26.0, true, true, false, false),
		PYROCLAST_GOLEM(50.0, 9.0, 0.22, 24.0, true, true, true, false),
		CRYO_PHASE_WISP(28.0, 6.0, 0.31, 28.0, false, false, false, true),
		VOID_CRAWLER(36.0, 8.0, 0.33, 26.0, false, false, false, true);

		private final double hp;
		private final double damage;
		private final double speed;
		private final double followRange;
		private final boolean fireResistant;
		private final boolean igniteOnHit;
		private final boolean moltenPulse;
		private final boolean cryoChill;

		Archetype(
			double hp, double damage, double speed, double followRange,
			boolean fireResistant, boolean igniteOnHit, boolean moltenPulse, boolean cryoChill
		) {
			this.hp = hp;
			this.damage = damage;
			this.speed = speed;
			this.followRange = followRange;
			this.fireResistant = fireResistant;
			this.igniteOnHit = igniteOnHit;
			this.moltenPulse = moltenPulse;
			this.cryoChill = cryoChill;
		}
	}

	private static final Map<EntityType<?>, Archetype> ARCHETYPE_MAP = new HashMap<>();
	private int specialCooldown = 0;

	public ExoHostileMobEntity(EntityType<? extends ExoHostileMobEntity> type, Level level) {
		super(type, level);
		this.xpReward = 10;
		if (archetype() == Archetype.CRYO_PHASE_WISP) {
			this.moveControl = new FlyingMoveControl(this, 20, true);
		}
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		if (archetype() == Archetype.CRYO_PHASE_WISP) {
			FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
			nav.setCanOpenDoors(false);
			nav.setCanFloat(true);
			nav.setCanPassDoors(true);
			return nav;
		}
		return super.createNavigation(level);
	}

	public static void bindArchetype(EntityType<? extends ExoHostileMobEntity> type, Archetype archetype) {
		ARCHETYPE_MAP.put(type, archetype);
	}

	public Archetype archetype() {
		return ARCHETYPE_MAP.getOrDefault(this.getType(), Archetype.DUST_BURROWER);
	}

	public static AttributeSupplier.Builder createAttributesFor(Archetype arch) {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, arch.hp)
			.add(Attributes.ATTACK_DAMAGE, arch.damage)
			.add(Attributes.MOVEMENT_SPEED, arch.speed)
			.add(Attributes.FLYING_SPEED, arch.speed * 1.45)
			.add(Attributes.FOLLOW_RANGE, arch.followRange)
			.add(Attributes.ARMOR, arch == Archetype.PYROCLAST_GOLEM ? 8.0 : 2.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
		if (archetype() == Archetype.CRYO_PHASE_WISP) {
			this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
		} else {
			this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.85));
		}
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean fireImmune() {
		return this.archetype().fireResistant || super.fireImmune();
	}

	@Override
	public boolean isNoGravity() {
		return this.archetype() == Archetype.CRYO_PHASE_WISP;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		if (this.archetype() != Archetype.CRYO_PHASE_WISP) {
			super.checkFallDamage(y, onGround, state, pos);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		Archetype arch = this.archetype();
		if (this.level().isClientSide) {
			if (this.tickCount % 4 == 0) {
				if (arch.igniteOnHit || arch == Archetype.PYROCLAST_GOLEM) {
					this.level().addParticle(
						ParticleTypes.FLAME,
						this.getRandomX(0.45), this.getRandomY(), this.getRandomZ(0.45),
						0.0, 0.02, 0.0
					);
				} else if (arch == Archetype.CRYO_PHASE_WISP || arch == Archetype.VOID_CRAWLER) {
					this.level().addParticle(
						ParticleTypes.SNOWFLAKE,
						this.getRandomX(0.55), this.getRandomY(), this.getRandomZ(0.55),
						0.0, 0.01, 0.0
					);
				}
			}
			return;
		}

		if (this.specialCooldown > 0) {
			this.specialCooldown--;
		}

		LivingEntity target = this.getTarget();
		if (target != null && this.hasLineOfSight(target) && this.specialCooldown <= 0) {
			double distSq = this.distanceToSqr(target);
			if (arch == Archetype.CRYO_PHASE_WISP && distSq > 25.0 && distSq < 256.0) {
				// Short-range phase blink closer to prey
				double tx = target.getX() + (this.random.nextDouble() - 0.5) * 4.0;
				double ty = target.getY() + 0.5;
				double tz = target.getZ() + (this.random.nextDouble() - 0.5) * 4.0;
				if (this.randomTeleport(tx, ty, tz, true)) {
					this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.25f);
					this.specialCooldown = 90;
				}
			} else if (arch.moltenPulse && distSq < 18.0 && this.level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.9, this.getZ(), 10, 1.2, 0.4, 1.2, 0.05);
				target.hurt(this.damageSources().mobAttack(this), 4.0f);
				target.igniteForSeconds(2.5f);
				this.specialCooldown = 75;
			}
		}
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof LivingEntity living) {
			Archetype arch = this.archetype();
			if (arch.igniteOnHit) {
				living.igniteForSeconds(3.0f);
			}
			if (arch.cryoChill) {
				living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
				living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze(), living.getTicksFrozen() + 50));
			}
		}
		return hit;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		switch (this.archetype()) {
			case SOLAR_SCORCHER -> this.spawnAtLocation(new ItemStack(Items.BLAZE_POWDER, 1 + this.random.nextInt(2)));
			case DUST_BURROWER -> {
				this.spawnAtLocation(new ItemStack(ModItems.BIO_CHITIN, 1 + this.random.nextInt(2)));
				if (this.random.nextBoolean()) {
					this.spawnAtLocation(new ItemStack(ModItems.MARS_BIO_ESSENCE, 1));
				}
			}
			case BASALT_STALKER -> this.spawnAtLocation(new ItemStack(Items.MAGMA_CREAM, 1));
			case PYROCLAST_GOLEM -> this.spawnAtLocation(new ItemStack(ModItems.RAW_IGNIS, 1 + this.random.nextInt(2)));
			case CRYO_PHASE_WISP, VOID_CRAWLER -> {
				if (this.random.nextFloat() < 0.65f) {
					this.spawnAtLocation(new ItemStack(ModItems.QUANTUM_CRYSTAL, 1));
				}
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return switch (this.archetype()) {
			case SOLAR_SCORCHER -> SoundEvents.BLAZE_AMBIENT;
			case BASALT_STALKER -> SoundEvents.BASALT_STEP;
			case CRYO_PHASE_WISP -> SoundEvents.AMETHYST_BLOCK_CHIME;
			case PYROCLAST_GOLEM -> SoundEvents.IRON_GOLEM_STEP;
			case VOID_CRAWLER -> SoundEvents.SCULK_CLICKING;
			case DUST_BURROWER -> SoundEvents.SAND_STEP;
		};
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (this.archetype()) {
			case SOLAR_SCORCHER -> SoundEvents.BLAZE_HURT;
			case BASALT_STALKER -> SoundEvents.BASALT_HIT;
			case PYROCLAST_GOLEM -> SoundEvents.IRON_GOLEM_HURT;
			case CRYO_PHASE_WISP -> SoundEvents.AMETHYST_BLOCK_BREAK;
			case VOID_CRAWLER -> SoundEvents.AMETHYST_BLOCK_HIT;
			case DUST_BURROWER -> SoundEvents.SAND_BREAK;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return switch (this.archetype()) {
			case SOLAR_SCORCHER -> SoundEvents.BLAZE_DEATH;
			case BASALT_STALKER -> SoundEvents.BASALT_BREAK;
			case PYROCLAST_GOLEM -> SoundEvents.IRON_GOLEM_DEATH;
			case CRYO_PHASE_WISP -> SoundEvents.GLASS_BREAK;
			case VOID_CRAWLER -> SoundEvents.SCULK_SHRIEKER_BREAK;
			case DUST_BURROWER -> SoundEvents.GRAVEL_BREAK;
		};
	}
}
