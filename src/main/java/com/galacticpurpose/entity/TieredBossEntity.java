package com.galacticpurpose.entity;

import com.galacticpurpose.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared 3+1 Tiered Boss controller backing Ignis Foundry Warden, Charybdis Leviathan,
 * Orpheus Singularity Sentinel, and the endgame Erebus Ark Colossus.
 * Includes telegraphed windups, aquatic navigation for Charybdis, synced combat animation states,
 * and narrative awakening/enrage/defeat broadcasts.
 */
public class TieredBossEntity extends Monster {
	public static final int PHASE_IDLE = 0;
	public static final int PHASE_WINDUP = 1;
	public static final int PHASE_CASTING = 2;
	public static final int PHASE_ROAR = 3;
	public static final int WINDUP_DURATION_TICKS = 24;

	private static final EntityDataAccessor<Integer> DATA_COMBAT_PHASE =
		SynchedEntityData.defineId(TieredBossEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WINDUP_TICKS =
		SynchedEntityData.defineId(TieredBossEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_ENRAGED =
		SynchedEntityData.defineId(TieredBossEntity.class, EntityDataSerializers.BOOLEAN);

	private static final Map<EntityType<?>, BossProgressionRules.BossTier> TIER_MAP = new HashMap<>();

	public final AnimationState windupAnimationState = new AnimationState();
	public final AnimationState castAnimationState = new AnimationState();
	public final AnimationState roarAnimationState = new AnimationState();

	private final ServerBossEvent bossEvent;
	private int specialTimer = 50;
	private int windupRemaining = 0;
	private int castAnimRemaining = 0;
	private int attackPattern = 0;
	private boolean phase2Announced = false;

	public TieredBossEntity(EntityType<? extends TieredBossEntity> type, Level level) {
		super(type, level);
		BossProgressionRules.BossTier tier = bossTier();
		if (tier == BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN) {
			this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.08f, 0.12f, true);
		}
		BossEvent.BossBarColor color = switch (tier) {
			case MARTIAN_DUST_LEVIATHAN -> BossEvent.BossBarColor.YELLOW;
			case IGNIS_FOUNDRY_WARDEN -> BossEvent.BossBarColor.RED;
			case CHARYBDIS_LEVIATHAN -> BossEvent.BossBarColor.BLUE;
			case ORPHEUS_SINGULARITY_SENTINEL -> BossEvent.BossBarColor.PURPLE;
			case EREBUS_ARK_COLOSSUS -> BossEvent.BossBarColor.WHITE;
		};
		this.bossEvent = new ServerBossEvent(
			this.getDisplayName(),
			color,
			BossEvent.BossBarOverlay.NOTCHED_10
		);
		this.xpReward = 65 * Math.max(1, tier.tierRank());
		this.setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COMBAT_PHASE, PHASE_IDLE);
		builder.define(DATA_WINDUP_TICKS, 0);
		builder.define(DATA_ENRAGED, false);
	}

	public int combatPhase() {
		return this.entityData.get(DATA_COMBAT_PHASE);
	}

	public int windupTicks() {
		return this.entityData.get(DATA_WINDUP_TICKS);
	}

	public boolean isEnragedSynced() {
		return this.entityData.get(DATA_ENRAGED);
	}

	public static void bindTier(EntityType<? extends TieredBossEntity> type, BossProgressionRules.BossTier tier) {
		TIER_MAP.put(type, tier);
	}

	public BossProgressionRules.BossTier bossTier() {
		return TIER_MAP.getOrDefault(this.getType(), BossProgressionRules.BossTier.IGNIS_FOUNDRY_WARDEN);
	}

	public static AttributeSupplier.Builder createAttributesFor(BossProgressionRules.BossTier tier) {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, tier.maxHealth())
			.add(Attributes.ATTACK_DAMAGE, tier.attackDamage())
			.add(Attributes.ARMOR, tier.armor())
			.add(Attributes.MOVEMENT_SPEED, tier.moveSpeed())
			.add(Attributes.FOLLOW_RANGE, 42.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		if (bossTier() == BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN) {
			return new WaterBoundPathNavigation(this, level);
		}
		return super.createNavigation(level);
	}

	@Override
	protected void registerGoals() {
		if (bossTier() == BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN) {
			this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.35, true));
			this.goalSelector.addGoal(4, new RandomSwimmingGoal(this, 1.0, 24));
		} else {
			this.goalSelector.addGoal(0, new FloatGoal(this));
			this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.12, false));
			this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.75));
		}
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean isPushedByFluid() {
		return bossTier() != BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN && super.isPushedByFluid();
	}

	@Override
	public boolean fireImmune() {
		BossProgressionRules.BossTier t = bossTier();
		return t == BossProgressionRules.BossTier.IGNIS_FOUNDRY_WARDEN
			|| t == BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS
			|| super.fireImmune();
	}

	@Override
	public void baseTick() {
		int air = this.getAirSupply();
		super.baseTick();
		if (bossTier() == BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN) {
			this.setAirSupply(300);
		} else {
			this.setAirSupply(air);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide) {
			int phase = combatPhase();
			this.windupAnimationState.animateWhen(phase == PHASE_WINDUP, this.tickCount);
			this.castAnimationState.animateWhen(phase == PHASE_CASTING, this.tickCount);
			this.roarAnimationState.animateWhen(phase == PHASE_ROAR, this.tickCount);
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		this.bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossEvent.removePlayer(player);
	}

	@Override
	public void customServerAiStep() {
		super.customServerAiStep();
		this.bossEvent.setName(this.getDisplayName());
		this.bossEvent.setProgress(Math.max(0.0f, Math.min(1.0f, this.getHealth() / this.getMaxHealth())));

		if (!(this.level() instanceof ServerLevel sl)) {
			return;
		}
		boolean phase2 = BossProgressionRules.isEnragedPhase(this.getHealth(), this.getMaxHealth());
		if (phase2 != isEnragedSynced()) {
			this.entityData.set(DATA_ENRAGED, phase2);
		}
		if (phase2 && !this.phase2Announced) {
			this.phase2Announced = true;
			this.castAnimRemaining = 26;
			this.entityData.set(DATA_COMBAT_PHASE, PHASE_ROAR);
			this.playSound(SoundEvents.WARDEN_ROAR, 1.35f, getVoicePitch());
			sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.8, this.getZ(), 8, 1.5, 1.0, 1.5, 0.12);
			broadcastNearby(sl, "message.galacticpurpose.boss." + bossTier().id() + ".phase2", ChatFormatting.RED);
		}
		if (phase2 && this.tickCount % 5 == 0) {
			sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.5, this.getZ(), 3, 1.0, 0.9, 1.0, 0.04);
		}

		if (this.castAnimRemaining > 0) {
			this.castAnimRemaining--;
			if (this.castAnimRemaining == 0 && this.windupRemaining <= 0) {
				this.entityData.set(DATA_COMBAT_PHASE, PHASE_IDLE);
			}
		}

		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive()) {
			this.windupRemaining = 0;
			this.entityData.set(DATA_WINDUP_TICKS, 0);
			if (this.castAnimRemaining <= 0) {
				this.entityData.set(DATA_COMBAT_PHASE, PHASE_IDLE);
			}
			return;
		}

		// Telegraphed windup before special ability fires so players can react, block, or dodge!
		if (this.windupRemaining > 0) {
			this.windupRemaining--;
			int elapsed = WINDUP_DURATION_TICKS - this.windupRemaining;
			this.entityData.set(DATA_COMBAT_PHASE, PHASE_WINDUP);
			this.entityData.set(DATA_WINDUP_TICKS, elapsed);
			emitWindupTelegraph(sl, elapsed, phase2);
			if (this.windupRemaining == 0) {
				this.entityData.set(DATA_WINDUP_TICKS, 0);
				this.entityData.set(DATA_COMBAT_PHASE, PHASE_CASTING);
				this.castAnimRemaining = 18;
				executeTieredAbility(sl, target, phase2);
			}
			return;
		}

		if (this.specialTimer-- <= 0) {
			this.specialTimer = phase2 ? 65 : 105;
			this.windupRemaining = WINDUP_DURATION_TICKS;
			this.entityData.set(DATA_COMBAT_PHASE, PHASE_WINDUP);
			this.playSound(SoundEvents.BEACON_ACTIVATE, 1.1f, phase2 ? 1.35f : 0.95f);
		}
	}

	private void emitWindupTelegraph(ServerLevel sl, int elapsed, boolean phase2) {
		if (elapsed % 3 != 0) {
			return;
		}
		double radius = (phase2 ? 9.0 : 7.0) * (elapsed / (double) WINDUP_DURATION_TICKS);
		var particle = switch (bossTier()) {
			case MARTIAN_DUST_LEVIATHAN -> ParticleTypes.ASH;
			case IGNIS_FOUNDRY_WARDEN -> ParticleTypes.FLAME;
			case CHARYBDIS_LEVIATHAN -> ParticleTypes.BUBBLE_POP;
			case ORPHEUS_SINGULARITY_SENTINEL -> ParticleTypes.REVERSE_PORTAL;
			case EREBUS_ARK_COLOSSUS -> ParticleTypes.ELECTRIC_SPARK;
		};
		for (int i = 0; i < 12; i++) {
			double ang = (i / 12.0) * Math.PI * 2.0 + elapsed * 0.18;
			sl.sendParticles(
				particle,
				this.getX() + Math.cos(ang) * radius,
				this.getY() + 0.4 + (elapsed * 0.05),
				this.getZ() + Math.sin(ang) * radius,
				1, 0.05, 0.1, 0.05, 0.02
			);
		}
	}

	private void executeTieredAbility(ServerLevel sl, LivingEntity target, boolean phase2) {
		BossProgressionRules.BossTier tier = bossTier();
		double radius = phase2 ? 10.5 : 8.0;
		boolean altPattern = (this.attackPattern++ % 2) == 1;

		switch (tier) {
			case MARTIAN_DUST_LEVIATHAN -> {
				sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.6, this.getZ(), 10, 2.6, 0.5, 2.6, 0.12);
				sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.2, this.getZ(), 55, 4.0, 1.4, 4.0, 0.14);
				this.playSound(SoundEvents.RAVAGER_ROAR, 1.3f, 0.62f);
				if (altPattern) {
					Vec3 lunge = target.position().subtract(this.position()).normalize().scale(1.25);
					this.setDeltaMovement(lunge.x, 0.42, lunge.z);
					this.hurtMarked = true;
				}
				for (Player p : findNearbyPlayers(sl, radius)) {
					p.hurt(this.damageSources().mobAttack(this), phase2 ? 10.0f : 7.5f);
					p.push((p.getX() - this.getX()) * 0.25, 0.48, (p.getZ() - this.getZ()) * 0.25);
					p.hurtMarked = true;
					p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 55, 0));
				}
			}
			case IGNIS_FOUNDRY_WARDEN -> {
				sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.6, this.getZ(), 48, 3.0, 0.6, 3.0, 0.16);
				sl.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 1.2, this.getZ(), 24, 2.6, 0.7, 2.6, 0.12);
				this.playSound(SoundEvents.BLAZE_SHOOT, 1.35f, 0.66f);
				if (altPattern) {
					// Molten Leap Slam straight toward target with volcanic ring impact
					Vec3 leap = target.position().subtract(this.position()).normalize().scale(1.15);
					this.setDeltaMovement(leap.x, 0.58, leap.z);
					this.hurtMarked = true;
					sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.4, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
				}
				Vec3 toTarget = target.getEyePosition().subtract(this.getEyePosition()).normalize();
				int shots = phase2 ? 5 : 3;
				for (int i = 0; i < shots; i++) {
					double spread = (i - (shots - 1) * 0.5) * 0.16;
					Vec3 dir = toTarget.yRot((float) spread);
					SmallFireball bolt = new SmallFireball(sl, this, dir);
					bolt.setPos(this.getX(), this.getEyeY() - 0.2, this.getZ());
					sl.addFreshEntity(bolt);
				}
				for (Player p : findNearbyPlayers(sl, radius)) {
					p.hurt(this.damageSources().mobAttack(this), phase2 ? 11.0f : 8.0f);
					p.igniteForSeconds(4.0f);
				}
			}
			case CHARYBDIS_LEVIATHAN -> {
				sl.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 1.0, this.getZ(), 56, 3.8, 1.4, 3.8, 0.16);
				sl.sendParticles(ParticleTypes.SONIC_BOOM, this.getX(), this.getY() + 1.0, this.getZ(), 2, 0.8, 0.4, 0.8, 0.0);
				this.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.0f, 0.75f);
				for (Player p : findNearbyPlayers(sl, radius + 3.0)) {
					if (altPattern) {
						p.hurt(this.damageSources().magic(), phase2 ? 11.0f : 8.5f);
						p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0));
					} else {
						Vec3 pull = this.position().subtract(p.position()).normalize().scale(1.10);
						p.push(pull.x, 0.15, pull.z);
						p.hurtMarked = true;
						p.hurt(this.damageSources().mobAttack(this), phase2 ? 11.5f : 8.5f);
					}
				}
			}
			case ORPHEUS_SINGULARITY_SENTINEL -> {
				sl.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.4, this.getZ(), 55, 2.6, 1.3, 2.6, 0.26);
				this.playSound(SoundEvents.SHULKER_TELEPORT, 1.25f, 0.55f);
				this.randomTeleport(
					target.getX() + (this.random.nextDouble() - 0.5) * 4.5,
					target.getY() + 0.5,
					target.getZ() + (this.random.nextDouble() - 0.5) * 4.5,
					true
				);
				sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.4, this.getZ(), 42, 2.8, 1.4, 2.8, 0.14);
				for (Player p : findNearbyPlayers(sl, radius + 1.5)) {
					if (altPattern) {
						Vec3 pull = this.position().subtract(p.position()).normalize().scale(0.90);
						p.push(pull.x, 0.25, pull.z);
						p.hurtMarked = true;
						p.hurt(this.damageSources().magic(), phase2 ? 12.0f : 9.0f);
					} else {
						p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 36, 1));
						p.hurt(this.damageSources().magic(), phase2 ? 11.0f : 8.0f);
					}
				}
			}
			case EREBUS_ARK_COLOSSUS -> {
				sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.8, this.getZ(), 70, 4.0, 1.8, 4.0, 0.20);
				sl.sendParticles(ParticleTypes.SONIC_BOOM, this.getX(), this.getY() + 2.0, this.getZ(), 3, 1.2, 0.6, 1.2, 0.0);
				this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.15f, 0.78f);
				if (altPattern) {
					Vec3 toTarget = target.getEyePosition().subtract(this.getEyePosition()).normalize();
					for (int i = 0; i < 4; i++) {
						double spread = (i - 1.5) * 0.18;
						SmallFireball bolt = new SmallFireball(sl, this, toTarget.yRot((float) spread));
						bolt.setPos(this.getX(), this.getEyeY(), this.getZ());
						sl.addFreshEntity(bolt);
					}
				}
				for (Player p : findNearbyPlayers(sl, radius + 2.5)) {
					Vec3 repulse = p.position().subtract(this.position()).normalize().scale(1.30);
					p.push(repulse.x, 0.62, repulse.z);
					p.hurtMarked = true;
					p.hurt(this.damageSources().mobAttack(this), phase2 ? 15.0f : 11.5f);
				}
				if (phase2) {
					this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 55, 0));
				}
			}
		}
	}

	private List<Player> findNearbyPlayers(ServerLevel sl, double radius) {
		return sl.getEntitiesOfClass(
			Player.class,
			new AABB(this.blockPosition()).inflate(radius),
			p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
		);
	}

	public void announceAwakening(ServerLevel sl) {
		broadcastNearby(sl, "message.galacticpurpose.boss." + bossTier().id() + ".awake", ChatFormatting.GOLD);
	}

	private void broadcastNearby(ServerLevel sl, String key, ChatFormatting color) {
		Component line = Component.translatable(key).withStyle(color, ChatFormatting.BOLD);
		for (ServerPlayer sp : sl.players()) {
			if (sp.distanceToSqr(this) <= 72.0 * 72.0) {
				sp.displayClientMessage(line, false);
			}
		}
	}

	@Override
	public void die(DamageSource damageSource) {
		if (this.level() instanceof ServerLevel sl) {
			BossProgressionRules.BossTier tier = bossTier();
			broadcastNearby(sl, "message.galacticpurpose.boss." + tier.id() + ".defeat", ChatFormatting.AQUA);
			int milestoneBit = switch (tier) {
				case MARTIAN_DUST_LEVIATHAN -> com.galacticpurpose.progression.MissionProgress.BIT_MARS_VISITED;
				case IGNIS_FOUNDRY_WARDEN -> com.galacticpurpose.progression.MissionProgress.BIT_BOSS_IGNIS;
				case CHARYBDIS_LEVIATHAN -> com.galacticpurpose.progression.MissionProgress.BIT_BOSS_CHARYBDIS;
				case ORPHEUS_SINGULARITY_SENTINEL -> com.galacticpurpose.progression.MissionProgress.BIT_BOSS_ORPHEUS;
				case EREBUS_ARK_COLOSSUS -> com.galacticpurpose.progression.MissionProgress.BIT_BOSS_COLOSSUS;
			};
			com.galacticpurpose.progression.PlayerProgressionState.grantNearby(sl, this.position(), 72.0, milestoneBit);
			for (ServerPlayer sp : sl.players()) {
				if (sp.distanceToSqr(this) > 72.0 * 72.0) {
					continue;
				}
				if (tier == BossProgressionRules.BossTier.MARTIAN_DUST_LEVIATHAN) {
					sp.displayClientMessage(
						Component.translatable("message.galacticpurpose.radio_mars_boss_next")
							.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
						false
					);
				} else if (tier == BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS) {
					sp.displayClientMessage(
						Component.translatable("message.galacticpurpose.radio_colossus_next")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						false
					);
				} else {
					int flags = sl.getServer() != null
						? com.galacticpurpose.progression.PlayerProgressionState.get(sl.getServer()).getFlags(sp.getUUID())
						: milestoneBit;
					int count = com.galacticpurpose.progression.MissionProgress.guardianDefeatCount(flags);
					if (count >= 3) {
						sp.displayClientMessage(
							Component.translatable("message.galacticpurpose.radio_guardians_all_done")
								.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
							false
						);
					} else {
						var next = com.galacticpurpose.progression.MissionProgress.nextUndefeatedGuardianRoute(flags);
						sp.displayClientMessage(
							Component.translatable(
								"message.galacticpurpose.radio_guardian_progress",
								count,
								Component.translatable(next.translationKey())
							).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
							false
						);
					}
				}
			}
		}
		super.die(damageSource);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		// Prevent huge aquatic/towering bosses from suffocating inside dungeon architecture!
		if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
			return false;
		}
		return super.hurt(source, amount);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return switch (this.bossTier()) {
			case MARTIAN_DUST_LEVIATHAN -> SoundEvents.WARDEN_AMBIENT;
			case IGNIS_FOUNDRY_WARDEN -> SoundEvents.BLAZE_AMBIENT;
			case CHARYBDIS_LEVIATHAN -> SoundEvents.ELDER_GUARDIAN_AMBIENT;
			case ORPHEUS_SINGULARITY_SENTINEL -> SoundEvents.BEACON_AMBIENT;
			case EREBUS_ARK_COLOSSUS -> SoundEvents.WARDEN_AMBIENT;
		};
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (this.bossTier()) {
			case MARTIAN_DUST_LEVIATHAN -> SoundEvents.IRON_GOLEM_HURT;
			case IGNIS_FOUNDRY_WARDEN, EREBUS_ARK_COLOSSUS -> SoundEvents.IRON_GOLEM_HURT;
			case CHARYBDIS_LEVIATHAN -> SoundEvents.ELDER_GUARDIAN_HURT;
			case ORPHEUS_SINGULARITY_SENTINEL -> SoundEvents.AMETHYST_BLOCK_BREAK;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return switch (this.bossTier()) {
			case MARTIAN_DUST_LEVIATHAN -> SoundEvents.WARDEN_DEATH;
			case IGNIS_FOUNDRY_WARDEN -> SoundEvents.IRON_GOLEM_DEATH;
			case CHARYBDIS_LEVIATHAN -> SoundEvents.ELDER_GUARDIAN_DEATH;
			case ORPHEUS_SINGULARITY_SENTINEL, EREBUS_ARK_COLOSSUS -> SoundEvents.WARDEN_DEATH;
		};
	}

	@Override
	public float getVoicePitch() {
		return switch (this.bossTier()) {
			case MARTIAN_DUST_LEVIATHAN -> 0.65f;
			case IGNIS_FOUNDRY_WARDEN -> 0.78f;
			case CHARYBDIS_LEVIATHAN -> 0.72f;
			case ORPHEUS_SINGULARITY_SENTINEL -> 1.12f;
			case EREBUS_ARK_COLOSSUS -> 0.68f;
		};
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof LivingEntity living && bossTier() == BossProgressionRules.BossTier.IGNIS_FOUNDRY_WARDEN) {
			living.igniteForSeconds(4.0f);
		}
		return hit;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		BossProgressionRules.BossTier tier = bossTier();
		Item primary = resolveItemById(tier.primaryDropId());
		Item bonus = resolveItemById(tier.bonusDropId());
		if (primary != null) {
			this.spawnAtLocation(new ItemStack(primary, 1));
		}
		if (bonus != null) {
			this.spawnAtLocation(new ItemStack(bonus, tier.bonusCount()));
		}
		if (tier == BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS) {
			this.spawnAtLocation(new ItemStack(ModItems.EXPEDITION_LOG_5, 1));
		}
	}

	private static Item resolveItemById(String id) {
		return switch (id) {
			case "martian_magneto_core" -> ModItems.MARTIAN_MAGNETO_CORE;
			case "lead_ingot" -> ModItems.LEAD_INGOT;
			case "fusion_core" -> ModItems.FUSION_CORE;
			case "ignis_ingot" -> ModItems.IGNIS_INGOT;
			case "bio_stabilizer" -> ModItems.BIO_STABILIZER;
			case "abyssal_scale" -> ModItems.ABYSSAL_SCALE;
			case "singularity_lens" -> ModItems.SINGULARITY_LENS;
			case "quantum_core" -> ModItems.QUANTUM_CORE;
			case "quantum_crystal" -> ModItems.QUANTUM_CRYSTAL;
			case "stellar_singularity_matrix" -> ModItems.STELLAR_SINGULARITY_MATRIX;
			case "aetherium_crystal" -> ModItems.AETHERIUM_CRYSTAL;
			default -> null;
		};
	}
}
