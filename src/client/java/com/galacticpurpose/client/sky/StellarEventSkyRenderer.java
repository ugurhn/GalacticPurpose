package com.galacticpurpose.client.sky;

import com.galacticpurpose.client.hud.ClientOrbitalTransitState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.stellar.NewStarSpectrum;
import com.galacticpurpose.stellar.StellarEngineeringCalculator;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.stellar.StellarVantageMode;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Panoramic bridge-window cosmic vista renderer for:
 * 1. Short 4s wormhole warp passages between Sanctuary / Deep Void / Earth Orbit.
 * 2. Deep Void Extraction Station (dark cosmic junk Void -> opening Colossal Extraction Wormhole
 *    revealing Earth's Dying Red Giant on the other side -> destabilization shockwave explosion ->
 *    the captured Dying Red Giant floating exiled in the Void with wormhole gone).
 * 3. Earth Orbit Genesis Station (crisp Earth globe with oceans, continents, clouds, city lights &
 *    atmospheric rim halo -> starless empty solar coordinate -> Star Spawner ignition shockwave ->
 *    newborn Star illuminating recovering Earth).
 */
public final class StellarEventSkyRenderer {
	private static final int JUNK_COUNT = 24;
	private static final float[] JUNK_X = new float[JUNK_COUNT];
	private static final float[] JUNK_Y = new float[JUNK_COUNT];
	private static final float[] JUNK_Z = new float[JUNK_COUNT];
	private static final float[] JUNK_SIZE = new float[JUNK_COUNT];
	private static final float[] JUNK_SPIN = new float[JUNK_COUNT];

	static {
		Random rng = new Random(0x564F4944L);
		for (int i = 0; i < JUNK_COUNT; i++) {
			float angle = (i / (float) JUNK_COUNT) * (float) (Math.PI * 2.0) + (rng.nextFloat() - 0.5f) * 0.4f;
			float dist = 54.0f + rng.nextFloat() * 34.0f;
			JUNK_X[i] = Mth.cos(angle) * dist;
			JUNK_Y[i] = (rng.nextFloat() - 0.5f) * 46.0f;
			JUNK_Z[i] = Mth.sin(angle) * dist;
			JUNK_SIZE[i] = 1.1f + rng.nextFloat() * 2.3f;
			JUNK_SPIN[i] = 0.2f + rng.nextFloat() * 0.8f;
		}
	}

	private StellarEventSkyRenderer() {
	}

	public static void render(
		Matrix4f viewMat,
		Matrix4f workMat,
		Matrix4f scratchMat,
		StellarVantageMode vantage,
		boolean reentry,
		float entry,
		float time
	) {
		boolean warping = !ClientOrbitalTransitState.arrived();
		float warpProg = ClientOrbitalTransitState.approachProgress();

		OrbitalTransitSkyRenderer.drawDeepSpaceStars(viewMat, time, reentry || warping, reentry ? entry : warpProg * 0.7f);

		if (warping && !reentry) {
			renderWarpTransitTunnel(viewMat, workMat, scratchMat, vantage, warpProg, time);
			return;
		}

		StellarStage stage = ClientStellarState.stage();
		NewStarSpectrum spectrum = ClientStellarState.spectrum();
		boolean evActive = ClientStellarState.isEventActive();
		int evKind = ClientStellarState.eventKind();
		float evProg = ClientStellarState.eventProgress();
		boolean locked = ClientStellarState.isStage1TargetLocked();
		float earthRest = ClientStellarState.earthRestorationProgress();

		if (vantage == StellarVantageMode.DEEP_VOID_VANTAGE) {
			renderDeepVoidVantage(
				viewMat, workMat, scratchMat, stage, locked,
				evActive && evKind == StellarEngineeringCalculator.EVENT_SWALLOW, evProg, time
			);
		} else if (vantage == StellarVantageMode.EARTH_ORBIT_GENESIS) {
			renderEarthOrbitGenesis(
				viewMat, workMat, scratchMat, stage, spectrum,
				evActive && evKind == StellarEngineeringCalculator.EVENT_GENESIS, evProg, earthRest, time
			);
		}

		if (reentry) {
			OrbitalTransitSkyRenderer.drawSmoothCircularEntryCorona(viewMat, true, com.galacticpurpose.wormhole.ExoplanetRoute.SANCTUARY, entry, time);
		}
	}

	private static void renderWarpTransitTunnel(
		Matrix4f viewMat, Matrix4f workMat, Matrix4f scratchMat,
		StellarVantageMode destMode, float prog, float time
	) {
		float whZ = Mth.lerp(prog, 94.0f, 18.0f);
		float whScale = Mth.lerp(prog, 4.0f, 22.0f);
		ExoplanetRoute tint = destMode == StellarVantageMode.DEEP_VOID_VANTAGE
			? ExoplanetRoute.NYX_0
			: ExoplanetRoute.SANCTUARY;
		workMat.set(viewMat).translate(0.0f, 3.0f, whZ);
		OrbitalTransitSkyRenderer.drawRelativisticSpaceWormhole(workMat, scratchMat, whScale, false, tint, time * 2.4f);

		if (prog > 0.78f) {
			float flash = (prog - 0.78f) / 0.22f;
			drawShockwaveShell(workMat, viewMat, 0.0f, 3.0f, whZ, 12.0f + flash * 40.0f, 170, 228, 255, Math.round(160 * Mth.sin(flash * (float) Math.PI)));
		}
	}

	private static void renderDeepVoidVantage(
		Matrix4f viewMat,
		Matrix4f workMat,
		Matrix4f scratchMat,
		StellarStage stage,
		boolean locked,
		boolean swallowing,
		float swallowProg,
		float time
	) {
		// 1. Space Junk Graveyard (tumbling cosmic debris rocks & dead metal hulks)
		drawSpaceJunkDebris(viewMat, workMat, time);

		// Target coordinate markers
		float whX = -8.0f;
		float whY = 9.0f;
		float whZ = 78.0f;
		float sunX = 14.0f;
		float sunY = 10.0f;
		float sunZ = 104.0f;

		if (stage == StellarStage.DYING_RED_GIANT && !locked && !swallowing) {
			// Empty Void: NO Sun here, NO opened Extraction Wormhole yet — only calibration reticle
			workMat.set(viewMat).translate(whX, whY, whZ);
			drawCalibrationReticle(workMat, 14.5f, time, 168, 85, 247);
			return;
		}

		// After extraction completes (~86% of swallow animation or later stage), Void holds the exiled Dying Red Giant cleanly with NO leftover wormhole
		boolean detonationDone = stage.isSolarVoided() || stage.hasNewStar() || (swallowing && swallowProg >= 0.86f);
		if (detonationDone) {
			float sunScale = 18.8f;
			workMat.set(viewMat).translate(sunX, sunY, sunZ).rotateY(time * 0.07f);
			drawStarSphere(workMat, sunScale, 255, 72, 20, 255, 192, 62);
			drawStarCorona(viewMat, sunX, sunY, sunZ, sunScale * 2.25f, 255, 76, 18, 138, time);
			return;
		}

		// Locked OR Actively Siphoning (0..0.86)
		boolean postBlastFlash = swallowing && swallowProg >= 0.72f;
		float shake = swallowing ? (0.35f + swallowProg * 1.15f) : 0.10f;
		float jx = shake * Mth.sin(time * 31.0f);
		float jy = shake * Mth.cos(time * 37.0f);

		if (!postBlastFlash) {
			// 2. Open Giant Extraction Wormhole peering across to the Dying Red Giant
			float whRadius = swallowing
				? Mth.lerp(swallowProg / 0.72f, 18.0f, 24.5f)
				: 18.0f;
			workMat.set(viewMat).translate(whX + jx, whY + jy, whZ);
			drawSolarWindowWormhole(workMat, scratchMat, whRadius, time * (swallowing ? 2.8f : 1.0f));
			drawInstabilityRings(workMat, scratchMat, whRadius, swallowing ? (0.72f + 0.28f * swallowProg) : 0.45f, time);

			// 3. During Stabilizer Overload (0..0.72): Solar plasma pours OUT of the Wormhole into the condensing Red Giant in front of us!
			if (swallowing) {
				float grow = Mth.clamp(swallowProg / 0.72f, 0.0f, 1.0f);
				float pulledSunScale = Mth.lerp((float) Math.pow(grow, 0.85), 1.8f, 18.2f);
				drawRocheLobeAccretionStream(viewMat, whX + jx, whY + jy, whZ, sunX, sunY, sunZ, grow, time);
				workMat.set(viewMat).translate(sunX, sunY, sunZ).rotateY(time * 0.14f);
				drawStarSphere(workMat, pulledSunScale, 255, 78, 22, 255, 198, 72);
				drawStarCorona(viewMat, sunX, sunY, sunZ, pulledSunScale * 2.2f, 255, 82, 20, Math.round(145 * grow), time);
			}
		} else {
			// 4. Wormhole Overload Supernova Detonation Shockwave (0.72 -> 0.86) leaving the exiled Sun behind!
			float blastFrac = Mth.clamp((swallowProg - 0.72f) / 0.14f, 0.0f, 1.0f);
			float blastR = Mth.lerp(blastFrac, 8.0f, 84.0f);
			int blastA = Math.round(235.0f * (1.0f - blastFrac * blastFrac));
			workMat.set(viewMat).translate(sunX, sunY, sunZ).rotateY(time * 0.10f);
			drawStarSphere(workMat, 18.6f, 255, 84, 24, 255, 205, 84);
			drawStarCorona(viewMat, sunX, sunY, sunZ, 41.0f, 255, 90, 22, 145, time);

			drawShockwaveShell(workMat, viewMat, whX, whY, whZ, blastR, 255, 218, 165, blastA);
			drawShockwaveRing(workMat, viewMat, whX, whY, whZ, blastR * 1.18f, 244, 63, 94, blastA, time);
		}
	}

	private static void renderEarthOrbitGenesis(
		Matrix4f viewMat,
		Matrix4f workMat,
		Matrix4f scratchMat,
		StellarStage stage,
		NewStarSpectrum spectrum,
		boolean genesisActive,
		float genesisProg,
		float earthRest,
		float time
	) {
		int coreRgb = spectrum.coreRgb();
		int coronaRgb = spectrum.coronaRgb();
		int cr = (coreRgb >> 16) & 0xFF, cg = (coreRgb >> 8) & 0xFF, cb = coreRgb & 0xFF;
		int hr = (coronaRgb >> 16) & 0xFF, hg = (coronaRgb >> 8) & 0xFF, hb = coronaRgb & 0xFF;

		// 1. Radiant Earth Globe (always crisp oceans, continents, clouds, night city lights & atmospheric rim halo)
		float starLight = stage.hasNewStar()
			? (0.72f + 0.28f * earthRest)
			: (stage.isDyingSunPresent()
				? 0.55f
				: (genesisActive && genesisProg > 0.55f ? Mth.clamp((genesisProg - 0.55f) / 0.45f, 0.0f, 0.85f) : 0.16f));
		boolean scorchedPhase = stage.isDyingSunPresent();

		workMat.set(viewMat)
			.translate(0.0f, -21.0f, 92.0f)
			.rotateY(time * 0.045f)
			.rotateZ((float) Math.toRadians(11.0));
		drawEarthGlobe(workMat, scratchMat, 35.5f, starLight, earthRest, scorchedPhase, cr, cg, cb, hr, hg, hb, time);

		// 2. Solar Focal Point Overhead Above Earth
		float starX = 0.0f;
		float starY = 24.0f;
		float starZ = 104.0f;

		if (stage.isDyingSunPresent()) {
			workMat.set(viewMat).translate(starX, starY, starZ).rotateY(time * 0.07f);
			drawStarSphere(workMat, 19.5f, 255, 74, 20, 255, 194, 62);
			drawStarCorona(viewMat, starX, starY, starZ, 41.0f, 255, 76, 18, 135, time);
			return;
		}

		if (stage == StellarStage.SOLAR_VOIDED_DARKNESS && !genesisActive) {
			// Empty starless darkness in the Sun's missing place + faint targeting ring
			workMat.set(viewMat).translate(starX, starY, starZ);
			drawCalibrationReticle(workMat, 12.0f, time, 56, 189, 248);
			return;
		}

		if (genesisActive) {
			if (genesisProg < 0.58f) {
				float gPhase = genesisProg / 0.58f;
				float whOpen = Mth.sin((float) Math.PI * 0.5f * Math.min(1.0f, gPhase * 1.3f));
				workMat.set(viewMat).translate(starX, starY, starZ + 5.0f);
				OrbitalTransitSkyRenderer.drawRelativisticSpaceWormhole(
					workMat, scratchMat, 16.5f * whOpen, false, ExoplanetRoute.SANCTUARY, time * 2.4f
				);
				float seedR = 0.8f + 10.5f * (float) Math.pow(gPhase, 1.3);
				workMat.set(viewMat).translate(starX, starY, starZ).rotateY(time * 0.14f);
				drawStarSphere(workMat, seedR, cr, cg, cb, hr, hg, hb);
				drawStarCorona(viewMat, starX, starY, starZ, seedR * 2.5f, hr, hg, hb, Math.round(165 * gPhase), time);
			} else if (genesisProg < 0.78f) {
				float blastFrac = (genesisProg - 0.58f) / 0.20f;
				float bornR = Mth.lerp(blastFrac, 10.5f, 13.8f);
				int blastA = Math.round(240.0f * (1.0f - blastFrac * blastFrac));
				workMat.set(viewMat).translate(starX, starY, starZ).rotateY(time * 0.10f);
				drawStarSphere(workMat, bornR, cr, cg, cb, hr, hg, hb);
				drawStarCorona(viewMat, starX, starY, starZ, bornR * 2.4f, hr, hg, hb, 165, time);
				drawShockwaveShell(workMat, viewMat, starX, starY, starZ, Mth.lerp(blastFrac, 9.0f, 76.0f), hr, hg, hb, blastA);
				drawShockwaveRing(workMat, viewMat, starX, starY, starZ, Mth.lerp(blastFrac, 12.0f, 88.0f), cr, cg, cb, blastA, time);
			} else {
				workMat.set(viewMat).translate(starX, starY, starZ).rotateY(time * 0.06f);
				drawStarSphere(workMat, 13.8f, cr, cg, cb, hr, hg, hb);
				drawStarCorona(viewMat, starX, starY, starZ, 32.0f, hr, hg, hb, 160, time);
			}
		} else if (stage.hasNewStar()) {
			workMat.set(viewMat).translate(starX, starY, starZ).rotateY(time * 0.06f);
			drawStarSphere(workMat, 13.8f, cr, cg, cb, hr, hg, hb);
			drawStarCorona(viewMat, starX, starY, starZ, 32.0f, hr, hg, hb, 160, time);
		}
	}

	private static void drawSpaceJunkDebris(Matrix4f viewMat, Matrix4f workMat, float time) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		// Single batched draw call for all 24 solid 6-faced tumbling space hulks!
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (int i = 0; i < JUNK_COUNT; i++) {
			workMat.set(viewMat)
				.translate(JUNK_X[i], JUNK_Y[i] + Mth.sin(time * 0.25f + i) * 1.4f, JUNK_Z[i])
				.rotateY(time * JUNK_SPIN[i] + i)
				.rotateX(time * JUNK_SPIN[i] * 0.7f);
			float s = JUNK_SIZE[i];
			boolean metallic = (i % 3 == 0);
			int r = metallic ? 68 : 54, g = metallic ? 74 : 50, b = metallic ? 88 : 58;
			emitBox(bb, workMat, s, s * 0.65f, s * 1.25f, r, g, b);
		}
		OrbitalTransitSkyRenderer.flush(bb);
	}

	private static void emitBox(BufferBuilder b, Matrix4f m, float hx, float hy, float hz, int r, int g, int bl) {
		int darkR = Math.max(8, r - 22), darkG = Math.max(8, g - 22), darkB = Math.max(10, bl - 22);
		int midR = Math.max(8, r - 10), midG = Math.max(8, g - 10), midB = Math.max(10, bl - 10);
		int liteR = Math.min(255, r + 24), liteG = Math.min(255, g + 24), liteB = Math.min(255, bl + 28);
		// +Z front
		b.addVertex(m, -hx, -hy, hz).setColor(r, g, bl, 255);
		b.addVertex(m, hx, -hy, hz).setColor(r, g, bl, 255);
		b.addVertex(m, hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		b.addVertex(m, -hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		// -Z back
		b.addVertex(m, hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, -hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, -hx, hy, -hz).setColor(r, g, bl, 255);
		b.addVertex(m, hx, hy, -hz).setColor(r, g, bl, 255);
		// +X right
		b.addVertex(m, hx, -hy, hz).setColor(midR, midG, midB, 255);
		b.addVertex(m, hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, hx, hy, -hz).setColor(r, g, bl, 255);
		b.addVertex(m, hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		// -X left
		b.addVertex(m, -hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, -hx, -hy, hz).setColor(midR, midG, midB, 255);
		b.addVertex(m, -hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		b.addVertex(m, -hx, hy, -hz).setColor(r, g, bl, 255);
		// +Y top
		b.addVertex(m, -hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		b.addVertex(m, hx, hy, hz).setColor(liteR, liteG, liteB, 255);
		b.addVertex(m, hx, hy, -hz).setColor(liteR, liteG, liteB, 255);
		b.addVertex(m, -hx, hy, -hz).setColor(liteR, liteG, liteB, 255);
		// -Y bottom
		b.addVertex(m, -hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, hx, -hy, -hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, hx, -hy, hz).setColor(darkR, darkG, darkB, 255);
		b.addVertex(m, -hx, -hy, hz).setColor(darkR, darkG, darkB, 255);
	}

	/**
	 * Renders the colossal Extraction Wormhole acting as an astrophysical portal window directly showing
	 * the glowing Dying Red Giant star visible on the Solar-System side of the wormhole aperture.
	 */
	private static void drawSolarWindowWormhole(Matrix4f baseMat, Matrix4f scratch, float radius, float time) {
		OrbitalTransitSkyRenderer.drawRelativisticSpaceWormhole(
			baseMat, scratch, radius, false, ExoplanetRoute.HEPHAESTUS_IV, time
		);
		// Overlay glowing fiery Red Giant portal view right through the lens sphere center!
		scratch.set(baseMat).rotateY(time * 0.25f);
		float portalR = radius * 0.62f;
		drawStarSphere(scratch, portalR, 210, 42, 16, 255, 185, 62);
	}

	private static void drawShockwaveShell(
		Matrix4f workMat, Matrix4f viewMat, float x, float y, float z, float radius, int r, int g, int bl, int alpha
	) {
		if (alpha <= 2) return;
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();
		workMat.set(viewMat).translate(x, y, z);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int lat = OrbitalTransitSkyRenderer.LAT;
		int lon = OrbitalTransitSkyRenderer.LON;
		for (int la = 0; la < lat; la++) {
			for (int lo = 0; lo < lon; lo++) {
				float[] p00 = OrbitalTransitSkyRenderer.SPHERE[la][lo];
				float[] p10 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo];
				float[] p11 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo + 1];
				float[] p01 = OrbitalTransitSkyRenderer.SPHERE[la][lo + 1];
				b.addVertex(workMat, p00[0] * radius, p00[1] * radius, p00[2] * radius).setColor(r, g, bl, alpha);
				b.addVertex(workMat, p01[0] * radius, p01[1] * radius, p01[2] * radius).setColor(r, g, bl, alpha);
				b.addVertex(workMat, p11[0] * radius, p11[1] * radius, p11[2] * radius).setColor(r, g, bl, alpha);
				b.addVertex(workMat, p10[0] * radius, p10[1] * radius, p10[2] * radius).setColor(r, g, bl, alpha);
			}
		}
		OrbitalTransitSkyRenderer.flush(b);
		RenderSystem.defaultBlendFunc();
	}

	private static void drawShockwaveRing(
		Matrix4f workMat, Matrix4f viewMat, float x, float y, float z, float radius, int r, int g, int bl, int alpha, float time
	) {
		if (alpha <= 2) return;
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();
		workMat.set(viewMat).translate(x, y, z).rotateX((float) Math.toRadians(68.0)).rotateY(time * 1.4f);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int segs = 64;
		float r0 = radius * 0.72f, r1 = radius;
		for (int i = 0; i < segs; i++) {
			float a0 = (float) ((i * Math.PI * 2.0) / segs);
			float a1 = (float) (((i + 1) * Math.PI * 2.0) / segs);
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			b.addVertex(workMat, c0 * r0, 0.0f, s0 * r0).setColor(r, g, bl, 0);
			b.addVertex(workMat, c0 * ((r0 + r1) * 0.5f), 0.0f, s0 * ((r0 + r1) * 0.5f)).setColor(255, 255, 255, alpha);
			b.addVertex(workMat, c1 * ((r0 + r1) * 0.5f), 0.0f, s1 * ((r0 + r1) * 0.5f)).setColor(255, 255, 255, alpha);
			b.addVertex(workMat, c1 * r0, 0.0f, s1 * r0).setColor(r, g, bl, 0);

			b.addVertex(workMat, c0 * ((r0 + r1) * 0.5f), 0.0f, s0 * ((r0 + r1) * 0.5f)).setColor(255, 255, 255, alpha);
			b.addVertex(workMat, c0 * r1, 0.0f, s0 * r1).setColor(r, g, bl, 0);
			b.addVertex(workMat, c1 * r1, 0.0f, s1 * r1).setColor(r, g, bl, 0);
			b.addVertex(workMat, c1 * ((r0 + r1) * 0.5f), 0.0f, s1 * ((r0 + r1) * 0.5f)).setColor(255, 255, 255, alpha);
		}
		OrbitalTransitSkyRenderer.flush(b);
		RenderSystem.defaultBlendFunc();
	}

	private static void drawStarSphere(
		Matrix4f mat, float radius, int rEdge, int gEdge, int bEdge, int rCore, int gCore, int bCore
	) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int lat = OrbitalTransitSkyRenderer.LAT;
		int lon = OrbitalTransitSkyRenderer.LON;
		for (int la = 0; la < lat; la++) {
			for (int lo = 0; lo < lon; lo++) {
				float[] p00 = OrbitalTransitSkyRenderer.SPHERE[la][lo];
				float[] p10 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo];
				float[] p11 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo + 1];
				float[] p01 = OrbitalTransitSkyRenderer.SPHERE[la][lo + 1];
				addStarVert(b, mat, p00, radius, rEdge, gEdge, bEdge, rCore, gCore, bCore);
				addStarVert(b, mat, p01, radius, rEdge, gEdge, bEdge, rCore, gCore, bCore);
				addStarVert(b, mat, p11, radius, rEdge, gEdge, bEdge, rCore, gCore, bCore);
				addStarVert(b, mat, p10, radius, rEdge, gEdge, bEdge, rCore, gCore, bCore);
			}
		}
		OrbitalTransitSkyRenderer.flush(b);
	}

	private static void addStarVert(
		BufferBuilder b, Matrix4f m, float[] p, float radius,
		int re, int ge, int be, int rc, int gc, int bc
	) {
		float centerFactor = Mth.clamp(Math.abs(p[2]) * 0.72f + (1.0f - Math.abs(p[1])) * 0.28f, 0.0f, 1.0f);
		int r = Math.round(Mth.lerp(centerFactor, re, rc));
		int g = Math.round(Mth.lerp(centerFactor, ge, gc));
		int bl = Math.round(Mth.lerp(centerFactor, be, bc));
		b.addVertex(m, p[0] * radius, p[1] * radius, p[2] * radius).setColor(r, g, bl, 255);
	}

	private static void drawStarCorona(
		Matrix4f viewMat, float x, float y, float z, float outerR, int r, int g, int bl, int peakAlpha, float time
	) {
		if (peakAlpha <= 2) return;
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int segs = 64;
		float innerR = outerR * 0.42f;
		float midR = outerR * 0.64f;
		for (int i = 0; i < segs; i++) {
			float a0 = (float) ((i * Math.PI * 2.0) / segs + time * 0.15f);
			float a1 = (float) (((i + 1) * Math.PI * 2.0) / segs + time * 0.15f);
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			b.addVertex(viewMat, x + c0 * innerR, y + s0 * innerR, z).setColor(r, g, bl, peakAlpha);
			b.addVertex(viewMat, x + c0 * midR, y + s0 * midR, z).setColor(r, g, bl, peakAlpha / 2);
			b.addVertex(viewMat, x + c1 * midR, y + s1 * midR, z).setColor(r, g, bl, peakAlpha / 2);
			b.addVertex(viewMat, x + c1 * innerR, y + s1 * innerR, z).setColor(r, g, bl, peakAlpha);

			b.addVertex(viewMat, x + c0 * midR, y + s0 * midR, z).setColor(r, g, bl, peakAlpha / 2);
			b.addVertex(viewMat, x + c0 * outerR, y + s0 * outerR, z).setColor(r, g, bl, 0);
			b.addVertex(viewMat, x + c1 * outerR, y + s1 * outerR, z).setColor(r, g, bl, 0);
			b.addVertex(viewMat, x + c1 * midR, y + s1 * midR, z).setColor(r, g, bl, peakAlpha / 2);
		}
		OrbitalTransitSkyRenderer.flush(b);
		RenderSystem.defaultBlendFunc();
	}

	private static void drawInstabilityRings(Matrix4f baseMat, Matrix4f scratch, float radius, float intensity, float time) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();

		for (int ring = 0; ring < 2; ring++) {
			scratch.set(baseMat)
				.rotateZ((float) Math.toRadians(ring == 0 ? -24.0 : 28.0))
				.rotateX((float) Math.toRadians(ring == 0 ? 64.0 : -58.0))
				.rotateY(time * (ring == 0 ? 1.8f : -2.2f));
			BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
			int segs = 64;
			float r0 = radius * (ring == 0 ? 1.18f : 1.38f);
			float r1 = r0 + radius * 0.24f;
			int alpha = Mth.clamp(Math.round(175 * intensity), 20, 220);
			for (int i = 0; i < segs; i++) {
				float a0 = (float) ((i * Math.PI * 2.0) / segs);
				float a1 = (float) (((i + 1) * Math.PI * 2.0) / segs);
				float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
				b.addVertex(scratch, c0 * r0, 0.0f, s0 * r0).setColor(244, 63, 94, 0);
				b.addVertex(scratch, c0 * ((r0 + r1) * 0.5f), 0.0f, s0 * ((r0 + r1) * 0.5f)).setColor(232, 121, 249, alpha);
				b.addVertex(scratch, c1 * ((r0 + r1) * 0.5f), 0.0f, s1 * ((r0 + r1) * 0.5f)).setColor(232, 121, 249, alpha);
				b.addVertex(scratch, c1 * r0, 0.0f, s1 * r0).setColor(244, 63, 94, 0);

				b.addVertex(scratch, c0 * ((r0 + r1) * 0.5f), 0.0f, s0 * ((r0 + r1) * 0.5f)).setColor(232, 121, 249, alpha);
				b.addVertex(scratch, c0 * r1, 0.0f, s0 * r1).setColor(168, 85, 247, 0);
				b.addVertex(scratch, c1 * r1, 0.0f, s1 * r1).setColor(168, 85, 247, 0);
				b.addVertex(scratch, c1 * ((r0 + r1) * 0.5f), 0.0f, s1 * ((r0 + r1) * 0.5f)).setColor(232, 121, 249, alpha);
			}
			OrbitalTransitSkyRenderer.flush(b);
		}
		RenderSystem.defaultBlendFunc();
	}

	private static void drawRocheLobeAccretionStream(
		Matrix4f viewMat,
		float wx, float wy, float wz,
		float sx, float sy, float sz,
		float progress,
		float time
	) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();

		float ctrlX = (wx + sx) * 0.5f + 5.0f * Mth.sin(time * 2.5f);
		float ctrlY = Math.max(wy, sy) + 12.0f;
		float ctrlZ = (wz + sz) * 0.5f - 6.0f;

		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int steps = 36;
		for (int i = 0; i < steps; i++) {
			float t0 = i / (float) steps;
			float t1 = (i + 1) / (float) steps;

			float p0x = quadBezier(t0, wx, ctrlX, sx);
			float p0y = quadBezier(t0, wy, ctrlY, sy);
			float p0z = quadBezier(t0, wz, ctrlZ, sz);
			float p1x = quadBezier(t1, wx, ctrlX, sx);
			float p1y = quadBezier(t1, wy, ctrlY, sy);
			float p1z = quadBezier(t1, wz, ctrlZ, sz);

			float w0 = (1.1f - t0 * 0.45f) * (3.6f + 2.0f * Mth.sin(t0 * 14.0f - time * 11.0f));
			float w1 = (1.1f - t1 * 0.45f) * (3.6f + 2.0f * Mth.sin(t1 * 14.0f - time * 11.0f));

			int r0 = Math.round(Mth.lerp(t0, 232.0f, 255.0f));
			int g0 = Math.round(Mth.lerp(t0, 121.0f, 138.0f));
			int b0 = Math.round(Mth.lerp(t0, 249.0f, 32.0f));
			int r1 = Math.round(Mth.lerp(t1, 232.0f, 255.0f));
			int g1 = Math.round(Mth.lerp(t1, 121.0f, 138.0f));
			int b1 = Math.round(Mth.lerp(t1, 249.0f, 32.0f));
			int a0 = Math.round(225.0f * (0.65f + 0.35f * Mth.sin(t0 * 10.0f - time * 12.0f)));
			int a1 = Math.round(225.0f * (0.65f + 0.35f * Mth.sin(t1 * 10.0f - time * 12.0f)));

			b.addVertex(viewMat, p0x, p0y - w0, p0z).setColor(r0, g0, b0, a0);
			b.addVertex(viewMat, p0x, p0y + w0, p0z).setColor(r0, g0, b0, a0);
			b.addVertex(viewMat, p1x, p1y + w1, p1z).setColor(r1, g1, b1, a1);
			b.addVertex(viewMat, p1x, p1y - w1, p1z).setColor(r1, g1, b1, a1);
		}
		OrbitalTransitSkyRenderer.flush(b);
		RenderSystem.defaultBlendFunc();
	}

	private static float quadBezier(float t, float a, float b, float c) {
		float inv = 1.0f - t;
		return inv * inv * a + 2.0f * inv * t * b + t * t * c;
	}

	private static void drawCalibrationReticle(Matrix4f mat, float radius, float time, int r, int g, int bl) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.disableCull();
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int segs = 48;
		float rIn = radius * 0.90f;
		float rOut = radius * 1.05f;
		int a = Math.round(115 + 45 * Mth.sin(time * 2.5f));
		for (int i = 0; i < segs; i++) {
			if (i % 4 == 3) continue; // clean segmented holo ring dashes!
			float a0 = (float) ((i * Math.PI * 2.0) / segs);
			float a1 = (float) (((i + 1) * Math.PI * 2.0) / segs);
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			b.addVertex(mat, c0 * rIn, s0 * rIn, 0.0f).setColor(r, g, bl, a);
			b.addVertex(mat, c0 * rOut, s0 * rOut, 0.0f).setColor(r, g, bl, 0);
			b.addVertex(mat, c1 * rOut, s1 * rOut, 0.0f).setColor(r, g, bl, 0);
			b.addVertex(mat, c1 * rIn, s1 * rIn, 0.0f).setColor(r, g, bl, a);
		}
		OrbitalTransitSkyRenderer.flush(b);
		RenderSystem.defaultBlendFunc();
	}

	private static void drawEarthGlobe(
		Matrix4f mat, Matrix4f scratch, float radius, float starLight, float rest, boolean scorched,
		int sr, int sg, int sb, int hr, int hg, int hb, float time
	) {
		PlanetTextureBank.PlanetTextures earthTex = PlanetTextureBank.getOrCreateEarth(scorched);
		int lat = OrbitalTransitSkyRenderer.LAT;
		int lon = OrbitalTransitSkyRenderer.LON;

		// Pass 1: Crisp 512x256 Textured Earth Globe with overhead stellar illumination!
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, earthTex.surface());
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int la = 0; la < lat; la++) {
			float v0 = 1.0f - (float) la / lat;
			float v1 = 1.0f - (float) (la + 1) / lat;
			for (int lo = 0; lo < lon; lo++) {
				float u0 = (float) lo / lon;
				float u1 = (float) (lo + 1) / lon;
				float[] p00 = OrbitalTransitSkyRenderer.SPHERE[la][lo];
				float[] p10 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo];
				float[] p11 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo + 1];
				float[] p01 = OrbitalTransitSkyRenderer.SPHERE[la][lo + 1];
				addTexturedEarthVert(b, mat, p00, radius, u0, v0, starLight, sr, sg, sb);
				addTexturedEarthVert(b, mat, p01, radius, u1, v0, starLight, sr, sg, sb);
				addTexturedEarthVert(b, mat, p11, radius, u1, v1, starLight, sr, sg, sb);
				addTexturedEarthVert(b, mat, p10, radius, u0, v1, starLight, sr, sg, sb);
			}
		}
		OrbitalTransitSkyRenderer.flush(b);

		// Pass 2: Drifting Cloud Deck slightly above Earth's surface
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderTexture(0, earthTex.clouds());
		scratch.set(mat).rotateY(time * 0.036f);
		float cloudR = radius * 1.015f;
		BufferBuilder cb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int la = 0; la < lat; la++) {
			float v0 = 1.0f - (float) la / lat;
			float v1 = 1.0f - (float) (la + 1) / lat;
			for (int lo = 0; lo < lon; lo++) {
				float u0 = (float) lo / lon;
				float u1 = (float) (lo + 1) / lon;
				float[] p00 = OrbitalTransitSkyRenderer.SPHERE[la][lo];
				float[] p10 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo];
				float[] p11 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo + 1];
				float[] p01 = OrbitalTransitSkyRenderer.SPHERE[la][lo + 1];
				addTexturedEarthVert(cb, scratch, p00, cloudR, u0, v0, starLight, sr, sg, sb);
				addTexturedEarthVert(cb, scratch, p01, cloudR, u1, v0, starLight, sr, sg, sb);
				addTexturedEarthVert(cb, scratch, p11, cloudR, u1, v1, starLight, sr, sg, sb);
				addTexturedEarthVert(cb, scratch, p10, cloudR, u0, v1, starLight, sr, sg, sb);
			}
		}
		OrbitalTransitSkyRenderer.flush(cb);

		// Pass 3: Translucent Luminous Atmospheric Limb Halo
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		float haloR = radius * 1.055f;
		int ar = starLight < 0.25f ? 56 : Math.round(Mth.lerp(0.45f, 64.0f, hr));
		int ag = starLight < 0.25f ? 148 : Math.round(Mth.lerp(0.45f, 185.0f, hg));
		int ab = starLight < 0.25f ? 255 : Math.round(Mth.lerp(0.45f, 255.0f, hb));
		BufferBuilder h = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (int la = 0; la < lat; la++) {
			for (int lo = 0; lo < lon; lo++) {
				float[] p00 = OrbitalTransitSkyRenderer.SPHERE[la][lo];
				float[] p10 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo];
				float[] p11 = OrbitalTransitSkyRenderer.SPHERE[la + 1][lo + 1];
				float[] p01 = OrbitalTransitSkyRenderer.SPHERE[la][lo + 1];
				h.addVertex(mat, p00[0] * haloR, p00[1] * haloR, p00[2] * haloR).setColor(ar, ag, ab, earthLimbAlpha(p00, starLight));
				h.addVertex(mat, p01[0] * haloR, p01[1] * haloR, p01[2] * haloR).setColor(ar, ag, ab, earthLimbAlpha(p01, starLight));
				h.addVertex(mat, p11[0] * haloR, p11[1] * haloR, p11[2] * haloR).setColor(ar, ag, ab, earthLimbAlpha(p11, starLight));
				h.addVertex(mat, p10[0] * haloR, p10[1] * haloR, p10[2] * haloR).setColor(ar, ag, ab, earthLimbAlpha(p10, starLight));
			}
		}
		OrbitalTransitSkyRenderer.flush(h);
		RenderSystem.defaultBlendFunc();
	}

	private static void addTexturedEarthVert(
		BufferBuilder b, Matrix4f m, float[] p, float radius, float u, float v,
		float starLight, int sr, int sg, int sb
	) {
		float sunDot = Mth.clamp(0.24f + p[1] * 0.76f, 0.12f, 1.0f);
		float visLight = Mth.lerp(starLight, 0.28f, 1.02f) * sunDot;
		int r = Mth.clamp(Math.round(visLight * 245.0f + sr * 0.06f * starLight), 24, 255);
		int g = Mth.clamp(Math.round(visLight * 245.0f + sg * 0.06f * starLight), 28, 255);
		int bl = Mth.clamp(Math.round(visLight * 250.0f + sb * 0.06f * starLight), 38, 255);
		b.addVertex(m, p[0] * radius, p[1] * radius, p[2] * radius).setUv(u, v).setColor(r, g, bl, 255);
	}

	private static int earthLimbAlpha(float[] p, float starLight) {
		float upper = Mth.clamp(0.35f + p[1] * 0.55f + (1.0f - Math.abs(p[2])) * 0.35f, 0.15f, 1.0f);
		return Mth.clamp(Math.round(upper * Mth.lerp(starLight, 68.0f, 128.0f)), 10, 140);
	}
}
