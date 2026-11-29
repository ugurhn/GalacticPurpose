package com.galacticpurpose.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Self-illuminated custom glow particle supporting plasma plumes, re-entry embers,
 * radiation sparks, and drifting Sanctuary aether motes with smooth scale & fade-out curves.
 */
public class GalacticGlowParticle extends TextureSheetParticle {
	private final float startScale;
	private final float endScale;
	private final float drag;
	private final boolean flicker;

	protected GalacticGlowParticle(
		ClientLevel level, double x, double y, double z,
		double vx, double vy, double vz,
		SpriteSet sprites, int lifetime, float startScale, float endScale,
		float gravity, float drag, boolean flicker
	) {
		super(level, x, y, z, vx, vy, vz);
		this.xd = vx;
		this.yd = vy;
		this.zd = vz;
		this.lifetime = lifetime;
		this.startScale = startScale;
		this.endScale = endScale;
		this.gravity = gravity;
		this.drag = drag;
		this.flicker = flicker;
		this.quadSize = startScale;
		this.hasPhysics = false;
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (this.age++ >= this.lifetime) {
			this.remove();
			return;
		}
		this.yd -= 0.04 * this.gravity;
		this.move(this.xd, this.yd, this.zd);
		this.xd *= this.drag;
		this.yd *= this.drag;
		this.zd *= this.drag;

		float frac = this.age / (float) this.lifetime;
		this.quadSize = Mth.lerp(frac, this.startScale, this.endScale);
		float alphaCurve = 1.0f - frac * frac;
		if (this.flicker) {
			alphaCurve *= 0.72f + 0.28f * Mth.sin((this.age + this.random.nextFloat()) * 1.8f);
		}
		this.alpha = Mth.clamp(alphaCurve, 0.02f, 1.0f);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	protected int getLightColor(float partialTick) {
		return 0x00F000F0;
	}

	public static ParticleProvider<SimpleParticleType> plasmaPlume(SpriteSet sprites) {
		return (type, level, x, y, z, vx, vy, vz) ->
			new GalacticGlowParticle(level, x, y, z, vx, vy, vz, sprites, 12 + level.random.nextInt(8), 0.34f, 0.78f, -0.02f, 0.92f, false);
	}

	public static ParticleProvider<SimpleParticleType> reentryEmber(SpriteSet sprites) {
		return (type, level, x, y, z, vx, vy, vz) ->
			new GalacticGlowParticle(level, x, y, z, vx, vy, vz, sprites, 16 + level.random.nextInt(12), 0.24f, 0.05f, 0.05f, 0.96f, true);
	}

	public static ParticleProvider<SimpleParticleType> radiationSpark(SpriteSet sprites) {
		return (type, level, x, y, z, vx, vy, vz) ->
			new GalacticGlowParticle(level, x, y, z, vx, vy, vz, sprites, 18 + level.random.nextInt(14), 0.16f, 0.04f, -0.01f, 0.94f, true);
	}

	public static ParticleProvider<SimpleParticleType> aetherMote(SpriteSet sprites) {
		return (type, level, x, y, z, vx, vy, vz) ->
			new GalacticGlowParticle(level, x, y, z, vx, vy, vz, sprites, 34 + level.random.nextInt(26), 0.14f, 0.06f, -0.008f, 0.98f, true);
	}
}
