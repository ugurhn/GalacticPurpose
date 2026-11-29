package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.stellar.NewStarSpectrum;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.terraforming.SolarStormPhase;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dynamically updates sky color, cloud tint, ambient skylight darkness, and daytime star visibility
 * for Overworld collapse, Starless Solar Void darkness, Newborn Star spectrum, and Mars terraforming,
 * and suppresses polar-biome ambient snowflakes once Mars warms above freezing!
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Unique
	private static boolean galacticpurpose$isSolarSystemVoided() {
		boolean inSolar = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
		return inSolar && ClientStellarState.stage() == StellarStage.SOLAR_VOIDED_DARKNESS;
	}

	@Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$suppressWarmMarsSnowflakes(
		ParticleOptions particleData, double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci
	) {
		if (particleData.getType() == ParticleTypes.SNOWFLAKE
			&& ClientMarsState.isActiveInDimension()
			&& ClientMarsState.snapshot().liquidWaterReady()) {
			ci.cancel();
		}
	}

	@Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$suppressWarmMarsSnowflakesForced(
		ParticleOptions particleData, boolean forceAlwaysRender, double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci
	) {
		if (particleData.getType() == ParticleTypes.SNOWFLAKE
			&& ClientMarsState.isActiveInDimension()
			&& ClientMarsState.snapshot().liquidWaterReady()) {
			ci.cancel();
		}
	}

	@Inject(method = "getSkyDarken", at = @At("RETURN"), cancellable = true)
	private void galacticpurpose$darkenStarlessSkyLight(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (galacticpurpose$isSolarSystemVoided()) {
			// True cosmic starless eclipse across grass, trees, water, and terrain
			cir.setReturnValue(0.18F);
		}
	}

	@Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true)
	private void galacticpurpose$showFullStarsWithoutSun(float partialTick, CallbackInfoReturnable<Float> cir) {
		if (galacticpurpose$isSolarSystemVoided()) {
			cir.setReturnValue(1.0F);
		}
	}

	@Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
	private void galacticpurpose$darkenStarlessClouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
		if (galacticpurpose$isSolarSystemVoided()) {
			cir.setReturnValue(new Vec3(0.015, 0.018, 0.032));
			return;
		}
		boolean inSolar = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
		if (inSolar && ClientStellarState.stage().hasNewStar()) {
			NewStarSpectrum spec = ClientStellarState.spectrum();
			Vec3 base = cir.getReturnValue();
			Vec3 tinted = new Vec3(base.x * spec.skyTintR(), base.y * spec.skyTintG(), base.z * spec.skyTintB());
			cir.setReturnValue(base.lerp(tinted, 0.45));
		}
	}

	@Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
	private void galacticpurpose$tintDynamicPlanetarySky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
		if (galacticpurpose$isSolarSystemVoided()) {
			cir.setReturnValue(new Vec3(0.004, 0.006, 0.015));
			return;
		}

		Vec3 base = cir.getReturnValue();

		if (ClientMarsState.isActiveInDimension()) {
			float progress = Math.min(1.0f, Math.max(0.0f, ClientMarsState.snapshot().overallPercent() / 100.0f));
			double luminance = Math.max(0.08, Math.min(1.0, (base.x + base.y + base.z) / 2.1));

			Vec3 barrenMars = new Vec3(0.72 * luminance, 0.28 * luminance, 0.16 * luminance);
			Vec3 terraformedBlue = new Vec3(0.42 * luminance, 0.72 * luminance, 0.98 * luminance);
			Vec3 sky = barrenMars.lerp(terraformedBlue, progress);

			if (ClientMarsState.isRedGiantActive()) {
				float stormSmooth = ClientMarsState.smoothStormIntensity();
				Vec3 redGiantAmber = new Vec3(0.86 * luminance, 0.30 * luminance, 0.10 * luminance);
				Vec3 stormCrimson = new Vec3(0.95 * luminance, 0.24 * luminance, 0.28 * luminance);
				Vec3 redGiantTarget = redGiantAmber.lerp(stormCrimson, stormSmooth);
				float redShift = 0.52f + 0.28f * stormSmooth;
				sky = sky.lerp(redGiantTarget, redShift);
			}
			cir.setReturnValue(sky);
			return;
		}

		if (!ClientClimateState.isActiveInDimension()) {
			return;
		}

		if (ClientStellarState.stage().hasNewStar()) {
			NewStarSpectrum spec = ClientStellarState.spectrum();
			Vec3 spectrumSky = new Vec3(base.x * spec.skyTintR(), base.y * spec.skyTintG(), base.z * spec.skyTintB());
			cir.setReturnValue(base.lerp(spectrumSky, 0.55));
			return;
		}

		float severity = ClientClimateState.getSeverity();
		if (severity <= 0.01f) {
			return;
		}

		float blend = Math.min(0.65f, severity * 0.65f);
		double luminance = Math.max(0.05, Math.min(1.0, (base.x + base.y + base.z) / 2.2));
		Vec3 scorchedTarget = new Vec3(0.82 * luminance, 0.23 * luminance, 0.10 * luminance);
		cir.setReturnValue(base.lerp(scorchedTarget, blend));
	}
}
