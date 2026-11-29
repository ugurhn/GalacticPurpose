package com.galacticpurpose.ship;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Pure 3D Hybrid VTOL + Aerodynamic Spaceplane flight physics solver (20 TPS, zero world dependencies).
 * Matches InterstellarShipRenderer's exact orientation transform: M = R_y(-yaw) * R_x(-pitch) * R_z(+roll).
 *
 * Conventions:
 * - Local +Z = Nose Forward, Local +Y = Dorsal Up, Local -X = Starboard (Right)
 * - pitchDeg > 0 = Nose Up, pitchDeg < 0 = Nose Down
 * - rollDeg  > 0 = Right Bank (curves yaw positive / right), rollDeg < 0 = Left Bank (curves yaw negative / left)
 * - vectorAngleDeg = 0° (aft exhaust -> forward jet thrust) .. 90° (downward exhaust -> upward VTOL thrust)
 */
public final class StarshipManualFlightPhysics {
	public static final double BASE_GRAVITY_PER_TICK = 0.032; // ~1.0g physical pull in Minecraft blocks/tick^2
	public static final double MAX_THRUST_ACCEL = 0.050;      // ~1.56 T/W at 1.0g -> Earth hover ~64%, Mars hover ~25%
	public static final double LIFT_COEFF = 0.074;            // Level 1.0g cruise around ~1.0 b/t (20 m/s)
	public static final double BASE_STALL_SPEED = 0.46;       // ~9.2 m/s aerodynamic stall threshold in 1.0g/1.0atmo
	public static final double MAX_SPEED_CAP = 1.95;          // ~39 m/s safety ceiling for smooth chunk loading
	public static final float MAX_PITCH_DEG = 65.0f;
	public static final float MAX_ROLL_DEG = 68.0f;
	public static final float HOVER_TRIM_PITCH_DEG = 9.0f;   // Nose-up balance stance to align aft thrusters with CoM
	public static final float VTOL_NOZZLE_ANGLE_DEG = 81.0f;  // 90° - 9° trim: exhaust fires straight down at +9° pitch!
	public static final float AFT_THRUSTER_COM_TORQUE = 0.110f; // Nose-down torque from rear-mounted downward jets
	public static final float VECTOR_SLEW_DEG_PER_TICK = 4.5f;
	public static final float THROTTLE_RATE_PER_TICK = 0.028f; // ~1.8s full 0->100% throttle travel

	public record PlanetFlightProfile(double gravityG, double atmosphereDensity) {
		public static final PlanetFlightProfile EARTH = new PlanetFlightProfile(1.00, 1.00);
		public static final PlanetFlightProfile MARS = new PlanetFlightProfile(0.38, 0.38);
		public static final PlanetFlightProfile HEPHAESTUS_IV = new PlanetFlightProfile(1.28, 0.85);
		public static final PlanetFlightProfile PELAGIA_9 = new PlanetFlightProfile(1.12, 1.15);
		public static final PlanetFlightProfile NYX_0 = new PlanetFlightProfile(0.42, 0.00);
		public static final PlanetFlightProfile SANCTUARY = new PlanetFlightProfile(0.95, 1.00);

		public static PlanetFlightProfile forDimension(ResourceLocation dimId) {
			if (dimId == null) {
				return EARTH;
			}
			String path = dimId.getPath();
			if ("mars".equals(path)) {
				return MARS;
			}
			if (path.contains("hephaestus")) {
				return HEPHAESTUS_IV;
			}
			if (path.contains("pelagia")) {
				return PELAGIA_9;
			}
			if (path.contains("nyx")) {
				return NYX_0;
			}
			if (path.contains("sanctuary")) {
				return SANCTUARY;
			}
			return EARTH;
		}
	}

	public record Vec3d(double x, double y, double z) {
		public double length() {
			return Math.sqrt(x * x + y * y + z * z);
		}

		public double dot(Vec3d o) {
			return x * o.x + y * o.y + z * o.z;
		}

		public Vec3d cross(Vec3d o) {
			return new Vec3d(
				y * o.z - z * o.y,
				z * o.x - x * o.z,
				x * o.y - y * o.x
			);
		}

		public Vec3d scale(double s) {
			return new Vec3d(x * s, y * s, z * s);
		}

		public Vec3d add(Vec3d o) {
			return new Vec3d(x + o.x, y + o.y, z + o.z);
		}
	}

	public record Basis(Vec3d forward, Vec3d up, Vec3d right) {
		public Vec3d localToWorld(double lx, double ly, double lz) {
			// Local +X = Port (-right), Local +Y = Up, Local +Z = Forward
			return new Vec3d(
				forward.x * lz + up.x * ly - right.x * lx,
				forward.y * lz + up.y * ly - right.y * lx,
				forward.z * lz + up.z * ly - right.z * lx
			);
		}
	}

	public record PilotInput(
		float pitchInput,    // -1 = W (nose down / forward tilt), +1 = S (nose up / pull back)
		float rollInput,     // -1 = A (bank left), +1 = D (bank right)
		float yawRcsInput,   // -1 = Q (yaw left), +1 = E (yaw right)
		float throttleDelta  // +1 = Space (throttle up), -1 = Left Ctrl (throttle down)
	) {}

	public record FlightState(
		double vx, double vy, double vz,
		float yawDeg, float pitchDeg, float rollDeg,
		float yawRate, float pitchRate, float rollRate,
		float throttle,       // 0..1 pilot throttle lever
		float engineSpool,    // 0..1 actual spooled turbine output
		float vectorAngleDeg, // 0° (Cruise) .. 81° (VTOL CoM-aligned)
		float legDeploy,      // 0..1 landing gear extension
		boolean vtolMode,
		boolean hoverMode
	) {
		public FlightState(
			double vx, double vy, double vz,
			float yawDeg, float pitchDeg, float rollDeg,
			float yawRate, float pitchRate, float rollRate,
			float throttle, float engineSpool, float vectorAngleDeg,
			float legDeploy, boolean vtolMode
		) {
			this(vx, vy, vz, yawDeg, pitchDeg, rollDeg, yawRate, pitchRate, rollRate,
				throttle, engineSpool, vectorAngleDeg, legDeploy, vtolMode, false);
		}
	}

	public record StepResult(
		FlightState state,
		float effectiveThrustVisual,
		boolean stalling,
		boolean flameout,
		boolean highSinkRate,
		double forwardAirspeed
	) {}

	public record ImpactOutcome(
		boolean safeTouchdown,
		float hullDamage,
		double bounceRestitution,
		double slideFriction
	) {}

	private StarshipManualFlightPhysics() {
	}

	/**
	 * Computes exact orthonormal ship basis matching PoseStack: R_y(-yaw) * R_x(-pitch) * R_z(+roll).
	 */
	public static Basis computeBasis(float yawDeg, float pitchDeg, float rollDeg) {
		double y = Math.toRadians(yawDeg);
		double p = Math.toRadians(pitchDeg);
		double r = Math.toRadians(rollDeg);

		double sy = Math.sin(y), cy = Math.cos(y);
		double sp = Math.sin(p), cp = Math.cos(p);
		double sr = Math.sin(r), cr = Math.cos(r);

		Vec3d forward = new Vec3d(-sy * cp, sp, cy * cp);
		Vec3d up = new Vec3d(
			-sr * cy + cr * sp * sy,
			cr * cp,
			-sr * sy - cr * sp * cy
		);
		Vec3d right = forward.cross(up);
		return new Basis(forward, up, right);
	}

	/**
	 * Computes hull efficiency multiplier: 1.0 above 35% hull, smoothly degrades to 0.42 at 0% hull.
	 */
	public static float hullThrustEfficiency(float hullIntegrity01) {
		float h = Mth.clamp(hullIntegrity01, 0.0f, 1.0f);
		if (h >= 0.35f) {
			return 1.0f;
		}
		return 0.42f + 0.58f * (h / 0.35f);
	}

	/**
	 * Live fuel consumption rate in fuel units/second:
	 * - 0.0/s while gliding with cut engines
	 * - Cruise (wings): ~1.0/s idle -> ~6.5/s at 100% throttle
	 * - VTOL (vertical jets): ~1.2/s idle -> ~8.0/s at 100% throttle (hovering burns more fuel than gliding on wings!)
	 */
	public static double computeFuelBurnRatePerSec(float engineSpool, boolean vtolMode) {
		float s = Mth.clamp(engineSpool, 0.0f, 1.0f);
		if (s <= 0.02f) {
			return 0.0;
		}
		double curve = Math.pow(s, 1.25);
		return vtolMode ? (1.2 + 6.8 * curve) : (1.0 + 5.5 * curve);
	}

	/**
	 * Advances 3D rigid-body + hybrid VTOL/aerodynamic flight state by 1 tick (0.05s).
	 */
	public static StepResult step(
		FlightState cur,
		PilotInput input,
		PlanetFlightProfile env,
		float hullIntegrity01,
		boolean hasFuel,
		boolean airborne
	) {
		double atmo = Math.max(0.0, env.atmosphereDensity());
		double gravG = Math.max(0.05, env.gravityG());
		float hullEff = hullThrustEfficiency(hullIntegrity01);
		boolean vtolActive = cur.vtolMode() || cur.hoverMode();

		// 1. Update throttle lever (manual lever OR physical PID Hover Computer!) & articulated vector nozzle angle
		Basis preBasis = computeBasis(cur.yawDeg(), cur.pitchDeg(), cur.rollDeg());
		Vec3d vel = new Vec3d(cur.vx(), cur.vy(), cur.vz());
		double vFwdPre = vel.dot(preBasis.forward());
		double vRightPre = vel.dot(preBasis.right());

		float nextThrottle;
		if (cur.hoverMode()) {
			// Physical PID Hover Controller: computes exact vertical thrust needed for planet gravity + pilot climb/sink command
			double desiredVy = input.throttleDelta() * 0.24;
			double gravAccel = BASE_GRAVITY_PER_TICK * gravG;
			double cosTilt = Math.max(0.65, Math.cos(Math.toRadians(cur.rollDeg())) * Math.cos(Math.toRadians(cur.pitchDeg() - HOVER_TRIM_PITCH_DEG)));
			double requiredAccel = (gravAccel + (desiredVy - cur.vy()) * 0.22) / cosTilt;
			double maxAvail = Math.max(0.005, MAX_THRUST_ACCEL * hullEff);
			nextThrottle = Mth.clamp((float) (requiredAccel / maxAvail), 0.0f, 1.0f);
		} else {
			nextThrottle = Mth.clamp(cur.throttle() + input.throttleDelta() * THROTTLE_RATE_PER_TICK, 0.0f, 1.0f);
		}

		boolean flameout = !hasFuel && nextThrottle > 0.02f;
		float targetSpool = hasFuel ? nextThrottle : 0.0f;
		float nextSpool = hasFuel ? Mth.lerp(0.16f, cur.engineSpool(), targetSpool) : 0.0f;
		if (nextSpool < 0.004f && targetSpool == 0.0f) {
			nextSpool = 0.0f;
		}

		// In VTOL, nozzles target 81° (90° - 9° nose-up hover trim) so exhaust blasts straight down when nose sits +9° up!
		float targetVector = vtolActive ? VTOL_NOZZLE_ANGLE_DEG : 0.0f;
		if (cur.hoverMode() && Math.abs(input.pitchInput()) < 0.05f) {
			// Subtle dynamic gimbal trim keeps exhaust strictly vertical as pitch settles around +9°
			targetVector = Mth.clamp(90.0f - cur.pitchDeg() + (float) Mth.clamp(vFwdPre * 14.0, -10.0, 12.0), 68.0f, 102.0f);
		}
		float vecDiff = targetVector - cur.vectorAngleDeg();
		float nextVector = cur.vectorAngleDeg() + Mth.clamp(vecDiff, -VECTOR_SLEW_DEG_PER_TICK, VECTOR_SLEW_DEG_PER_TICK);

		// 2. Compute current 3D body axes & airflow decomposition
		Basis basis = preBasis;
		double vFwd = vFwdPre;
		double vUp = vel.dot(basis.up());
		double vRight = vRightPre;
		double horizSpeed = Math.hypot(cur.vx(), cur.vz());

		// 3. Angular dynamics (inertia + CoM aft-thruster pitch torque + fin/RCS damping + bank-to-turn!)
		float aeroAuthority = (float) Mth.clamp(0.45 + 0.55 * Math.min(1.0, atmo * Math.max(0.0, vFwd)), 0.45, 1.0);
		float pitchRate = cur.pitchRate() + Mth.clamp(input.pitchInput(), -1.0f, 1.0f) * 0.42f * aeroAuthority;
		float rollRate = cur.rollRate() + Mth.clamp(input.rollInput(), -1.0f, 1.0f) * 0.58f * aeroAuthority;
		float yawRate = cur.yawRate() + Mth.clamp(input.yawRcsInput(), -1.0f, 1.0f) * 0.28f;

		// Real CoM vs Aft-Thruster Pitch-Down Torque:
		// Aft nozzles sit behind Center of Mass (z = -2.35), so downward VTOL thrust pushes the tail UP (nose DOWN)!
		if (airborne && nextVector > 20.0f && nextSpool > 0.03f && !cur.hoverMode()) {
			float downFactor = (float) Math.sin(Math.toRadians(nextVector));
			pitchRate -= AFT_THRUSTER_COM_TORQUE * downFactor * nextSpool * hullEff;
		}

		// Hover Mode Flight Computer: trims fuselage to natural +9° nose-up CoM balance stance & brakes horizontal drift!
		if (cur.hoverMode()) {
			float targetHoverPitch = HOVER_TRIM_PITCH_DEG
				+ Mth.clamp(input.pitchInput(), -1.0f, 1.0f) * 14.0f
				+ (Math.abs(input.pitchInput()) < 0.05f ? (float) Mth.clamp(vFwd * 16.0, -9.0, 12.0) : 0.0f);
			float targetHoverRoll = Mth.clamp(input.rollInput(), -1.0f, 1.0f) * 18.0f
				- (Math.abs(input.rollInput()) < 0.05f ? (float) Mth.clamp(vRight * 18.0, -10.0, 10.0) : 0.0f);
			float pErr = targetHoverPitch - cur.pitchDeg();
			float rErr = targetHoverRoll - cur.rollDeg();
			pitchRate += Mth.clamp(pErr * 0.09f - cur.pitchRate() * 0.22f, -0.85f, 0.85f);
			rollRate += Mth.clamp(rErr * 0.10f - cur.rollRate() * 0.24f, -1.05f, 1.05f);
		}

		// Stall evaluation in aerodynamic cruise flight
		double stallSpeed = BASE_STALL_SPEED * Math.sqrt(gravG / Math.max(0.28, atmo));
		double aoaRad = (atmo > 0.05 && vFwd > 0.05) ? Math.atan2(-vUp, Math.max(0.08, vFwd)) : 0.0;
		double aoaDeg = Math.toDegrees(aoaRad);
		boolean cruiseAero = nextVector < 45.0f && atmo > 0.05;
		boolean stalling = airborne && cruiseAero && (vFwd < stallSpeed * 0.88 || Math.abs(aoaDeg) > 28.0);
		if (stalling && cur.pitchDeg() > -22.0f) {
			// Natural aerodynamic stall nose-drop helps recover airspeed
			pitchRate -= 0.14f;
		}

		// Rate damping (stops spin smoothly on key release WITHOUT snapping attitude flat!)
		float rateDamp = atmo > 0.05 ? 0.77f : 0.87f;
		pitchRate = Mth.clamp(pitchRate * rateDamp, -3.2f, 3.2f);
		rollRate = Mth.clamp(rollRate * rateDamp, -4.6f, 4.6f);
		yawRate = Mth.clamp(yawRate * rateDamp, -1.8f, 1.8f);

		// Coordinated Bank-to-Turn: banking wings smoothly carves a curved heading arc instead of strafing!
		float rollRad = (float) Math.toRadians(cur.rollDeg());
		float bankTurnYaw = 0.0f;
		if (Math.abs(cur.rollDeg()) > 0.5f) {
			double speedTurnFactor = Mth.clamp(horizSpeed * 2.35, 0.36, 2.85);
			// In VTOL hover with very low speed, banking creates gentle directional curve; at speed it carves crisp turns
			double modeScale = Mth.lerp(nextVector / 90.0, 1.0, 0.44);
			bankTurnYaw = (float) (Math.sin(rollRad) * speedTurnFactor * modeScale);
		}

		float nextPitch = Mth.clamp(cur.pitchDeg() + pitchRate, -MAX_PITCH_DEG, MAX_PITCH_DEG);
		float nextRoll = Mth.clamp(cur.rollDeg() + rollRate, -MAX_ROLL_DEG, MAX_ROLL_DEG);
		float nextYaw = Mth.wrapDegrees(cur.yawDeg() + yawRate + bankTurnYaw);

		// Very subtle natural dihedral only at high atmospheric airspeed when pilot is hands-off & nearly level
		if (Math.abs(input.rollInput()) < 0.05f && atmo > 0.2 && vFwd > 0.5 && Math.abs(nextRoll) < 8.0f) {
			nextRoll *= 0.97f;
		}

		// Recompute updated basis for force projection
		Basis nextBasis = computeBasis(nextYaw, nextPitch, nextRoll);

		// 4. Sum 3D world forces: Gravity + Vector Thrust + Aerodynamic Wing Lift + Drag/Keel
		double ax = 0.0;
		double ay = -BASE_GRAVITY_PER_TICK * gravG;
		double az = 0.0;

		// 4a. Vectoring Thruster Force along body (cos(vec)*F + sin(vec)*U)
		double thrustAccel = MAX_THRUST_ACCEL * nextSpool * hullEff;
		if (thrustAccel > 1.0e-5) {
			double vecRad = Math.toRadians(nextVector);
			double cVec = Math.cos(vecRad);
			double sVec = Math.sin(vecRad);
			Vec3d thrustDir = nextBasis.forward().scale(cVec).add(nextBasis.up().scale(sVec));
			ax += thrustDir.x * thrustAccel;
			ay += thrustDir.y * thrustAccel;
			az += thrustDir.z * thrustAccel;
		}

		// 4b. Aerodynamic Wing Lift, Keel Side-Alignment & Parasitic Drag (ZERO in Nyx-0 vacuum!)
		if (atmo > 0.001) {
			double vFwdNew = vel.dot(nextBasis.forward());
			double vUpNew = vel.dot(nextBasis.up());
			double vRightNew = vel.dot(nextBasis.right());

			if (vFwdNew > 0.06) {
				double curAoaRad = Math.atan2(-vUpNew, Math.max(0.08, vFwdNew));
				double curAoaDeg = Math.toDegrees(curAoaRad);
				double cl = Mth.clamp(0.45 + Math.sin(2.0 * curAoaRad) * 0.95, -0.60, 1.35);
				double speedNorm = Mth.clamp((vFwdNew - stallSpeed * 0.15) / Math.max(0.1, stallSpeed * 0.85), 0.0, 1.0);
				double smoothSpeed = speedNorm * speedNorm * (3.0 - 2.0 * speedNorm);
				double aoaStall = Math.abs(curAoaDeg) <= 24.0
					? 1.0
					: Math.max(0.22, 1.0 - (Math.abs(curAoaDeg) - 24.0) / 24.0);

				double liftAccel = Math.min(0.062, LIFT_COEFF * atmo * (vFwdNew * vFwdNew) * cl * smoothSpeed * aoaStall);
				ax += nextBasis.up().x * liftAccel;
				ay += nextBasis.up().y * liftAccel;
				az += nextBasis.up().z * liftAccel;
			}

			// Vertical-fin keel alignment kills sideways slip in atmosphere (real curved aircraft flight!)
			double sideDrag = vRightNew * (0.15 * atmo);
			ax -= nextBasis.right().x * sideDrag;
			ay -= nextBasis.right().y * sideDrag;
			az -= nextBasis.right().z * sideDrag;

			// Wing vertical airflow damping (keeps banking climbs/dives crisp without bobbing)
			double upDrag = vUpNew * (0.055 * atmo);
			ax -= nextBasis.up().x * upDrag;
			ay -= nextBasis.up().y * upDrag;
			az -= nextBasis.up().z * upDrag;

			// Quadratic parasitic drag + landing gear drag
			double speed = vel.length();
			if (speed > 1.0e-5) {
				double dragCoeff = (0.0155 + 0.012 * cur.legDeploy()) * atmo;
				double dragDecel = Math.min(speed * 0.35, dragCoeff * speed * speed + 0.0025 * atmo * speed);
				ax -= (vel.x / speed) * dragDecel;
				ay -= (vel.y / speed) * dragDecel;
				az -= (vel.z / speed) * dragDecel;
			}
		}

		double nvx = cur.vx() + ax;
		double nvy = cur.vy() + ay;
		double nvz = cur.vz() + az;

		// Safety speed ceiling to prevent chunk-generation lag while preserving velocity direction
		double nextSpeed = Math.sqrt(nvx * nvx + nvy * nvy + nvz * nvz);
		if (nextSpeed > MAX_SPEED_CAP) {
			double s = MAX_SPEED_CAP / nextSpeed;
			nvx *= s;
			nvy *= s;
			nvz *= s;
		}

		boolean highSinkRate = airborne && nvy < -0.45;
		FlightState nextState = new FlightState(
			nvx, nvy, nvz,
			nextYaw, nextPitch, nextRoll,
			yawRate, pitchRate, rollRate,
			nextThrottle, nextSpool, nextVector,
			cur.legDeploy(), vtolActive, cur.hoverMode()
		);
		return new StepResult(
			nextState,
			nextSpool * hullEff,
			stalling,
			flameout,
			highSinkRate,
			Math.max(0.0, new Vec3d(nvx, nvy, nvz).dot(nextBasis.forward()))
		);
	}

	/**
	 * Evaluates a surface/terrain impact: safe hydraulic landing vs hard bounce + repairable hull damage.
	 */
	public static ImpactOutcome evaluateImpact(
		double impactSpeed,
		double verticalSpeed,
		float pitchDeg,
		float rollDeg,
		float legDeploy
	) {
		boolean gearDown = legDeploy >= 0.75f;
		boolean levelAttitude = Math.abs(pitchDeg) <= 18.0f && Math.abs(rollDeg) <= 18.0f;
		boolean gentleSink = Math.abs(verticalSpeed) <= 0.34;
		if (gearDown && levelAttitude && gentleSink && impactSpeed <= 0.55) {
			return new ImpactOutcome(true, 0.0f, 0.0, 0.78);
		}
		double safeThresh = gearDown && levelAttitude ? 0.34 : 0.16;
		double excess = Math.max(0.0, impactSpeed - safeThresh);
		float anglePenalty = levelAttitude ? 0.0f : (Math.max(Math.abs(pitchDeg), Math.abs(rollDeg)) - 18.0f) * 0.15f;
		float gearPenalty = gearDown ? 0.0f : 4.5f;
		float damage = excess <= 0.01 && gearDown && levelAttitude
			? 0.0f
			: Mth.clamp((float) (excess * 30.0) + anglePenalty + gearPenalty, 2.0f, 52.0f);
		double restitution = Mth.clamp(0.20 + excess * 0.14, 0.20, 0.38);
		return new ImpactOutcome(false, damage, restitution, 0.62);
	}
}
