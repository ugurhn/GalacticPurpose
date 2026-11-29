package com.galacticpurpose.ship;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StarshipManualFlightPhysicsTest {

	private static final StarshipManualFlightPhysics.PlanetFlightProfile EARTH =
		StarshipManualFlightPhysics.PlanetFlightProfile.EARTH;
	private static final StarshipManualFlightPhysics.PlanetFlightProfile MARS =
		StarshipManualFlightPhysics.PlanetFlightProfile.MARS;
	private static final StarshipManualFlightPhysics.PlanetFlightProfile NYX =
		StarshipManualFlightPhysics.PlanetFlightProfile.NYX_0;

	@Test
	void zeroThrottleAirborneFallsUnderGravityInsteadOfHovering() {
		var state = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 90.0f, 1.0f, true
		);
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 20; i++) {
			state = StarshipManualFlightPhysics.step(state, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(state.vy() < -0.35, "Ship with 0% throttle must fall under Earth gravity, got vy=" + state.vy());
	}

	@Test
	void vtolRequiresEnoughThrottleToCounterGravityAndClimbsAtFullThrottle() {
		// Low throttle (20%) on Earth in VTOL must STILL fall (no magical auto-hover!)
		var lowState = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.20f, 0.20f, 90.0f, 1.0f, true
		);
		// Full throttle (100%) on Earth in VTOL trimmed at +9° CoM nose-up stance must climb cleanly
		var fullState = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, StarshipManualFlightPhysics.HOVER_TRIM_PITCH_DEG, 0.0f,
			0.0f, 0.0f, 0.0f,
			1.0f, 1.0f, StarshipManualFlightPhysics.VTOL_NOZZLE_ANGLE_DEG, 1.0f, true
		);
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 20; i++) {
			lowState = StarshipManualFlightPhysics.step(lowState, neutral, EARTH, 1.0f, true, true).state();
			fullState = StarshipManualFlightPhysics.step(fullState, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(lowState.vy() < -0.25, "20% VTOL throttle on Earth must sink, got vy=" + lowState.vy());
		assertTrue(fullState.vy() > 0.20, "100% VTOL throttle on Earth must climb, got vy=" + fullState.vy());
	}

	@Test
	void marsLowGravityAllowsLowerVtolHoverThrottleThanEarth() {
		// 35% throttle climbs gently on Mars (0.38g) while sinking on Earth (1.00g)!
		var marsState = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.35f, 0.35f, 90.0f, 1.0f, true
		);
		var earthState = marsState;
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 20; i++) {
			marsState = StarshipManualFlightPhysics.step(marsState, neutral, MARS, 1.0f, true, true).state();
			earthState = StarshipManualFlightPhysics.step(earthState, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(marsState.vy() > 0.05, "35% throttle in Mars 0.38g VTOL should climb, got vy=" + marsState.vy());
		assertTrue(earthState.vy() < -0.15, "35% throttle in Earth 1.00g VTOL should sink, got vy=" + earthState.vy());
	}

	@Test
	void pitchingNoseDownInVtolTiltsThrustForwardAndAcceleratesAlongNose() {
		var state = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, -20.0f, 0.0f, // yaw=0 (+Z forward), nose pitched down 20 deg
			0.0f, 0.0f, 0.0f,
			0.80f, 0.80f, 90.0f, 0.0f, true
		);
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 15; i++) {
			state = StarshipManualFlightPhysics.step(state, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(state.vz() > 0.12, "Tilting nose down in VTOL must push ship forward (+Z), got vz=" + state.vz());
		assertTrue(Math.abs(state.vx()) < 0.02, "No roll means no sideways drift, got vx=" + state.vx());
	}

	@Test
	void bankingLeftOrRightCarvesSmoothCurvedTurnInsteadOfArcadeStrafe() {
		// Flying forward at 1.0 b/t (+Z, yaw=0), press A (rollInput = -1.0 -> left bank)
		var state = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 1.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.65f, 0.65f, 0.0f, 0.0f, false
		);
		var bankLeft = new StarshipManualFlightPhysics.PilotInput(0f, -1.0f, 0f, 0f);
		for (int i = 0; i < 18; i++) {
			state = StarshipManualFlightPhysics.step(state, bankLeft, EARTH, 1.0f, true, true).state();
		}
		assertTrue(state.rollDeg() < -15.0f, "Pressing A must bank wings left (negative roll), got " + state.rollDeg());
		assertTrue(state.yawDeg() < -8.0f, "Left bank at cruise speed must smoothly curve yaw left, got " + state.yawDeg());
		assertTrue(state.vx() > 0.10, "Left curved turn from +Z must curve velocity toward +X (Port), got vx=" + state.vx());

		// Releasing A must NOT instantly snap roll back to 0 degrees!
		float rollAtRelease = state.rollDeg();
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 6; i++) {
			state = StarshipManualFlightPhysics.step(state, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(state.rollDeg() < rollAtRelease * 0.60f,
			"Releasing A must keep banked attitude smoothly instead of snapping flat, got " + state.rollDeg());
	}

	@Test
	void lowSpeedInCruiseTriggersStallWarningAndNoseDropWhileNyxVacuumHasZeroWingLift() {
		// Slow speed in Earth cruise (vectorAngle=0) triggers aerodynamic stall
		var slowCruise = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.15,
			0.0f, 10.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f, 0.0f, false
		);
		var stepResult = StarshipManualFlightPhysics.step(
			slowCruise, new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f), EARTH, 1.0f, true, true
		);
		assertTrue(stepResult.stalling(), "Low-speed atmospheric cruise must report aerodynamic stall");

		// On Nyx-0 vacuum (atmo=0), fast forward cruise with 0 throttle still falls at full Nyx gravity (zero wing lift!)
		var nyxFast = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 1.35,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f, 0.0f, false
		);
		double initialVz = nyxFast.vz();
		for (int i = 0; i < 15; i++) {
			nyxFast = StarshipManualFlightPhysics.step(
				nyxFast, new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f), NYX, 1.0f, true, true
			).state();
		}
		assertEquals(initialVz, nyxFast.vz(), 0.005, "Vacuum Nyx-0 must preserve forward Newtonian momentum with zero air drag");
		assertTrue(nyxFast.vy() < -0.15, "Vacuum Nyx-0 has zero wing lift so ship must still accelerate downward under Nyx gravity");
	}

	@Test
	void emptyFuelCutsEngineThrustAndImpactEvaluatorDistinguishesSafeTouchdownFromCrash() {
		var noFuel = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			1.0f, 1.0f, 90.0f, 1.0f, true
		);
		var res = StarshipManualFlightPhysics.step(
			noFuel, new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f), EARTH, 1.0f, false, true
		);
		assertTrue(res.flameout(), "Zero fuel with positive throttle must flag flameout");
		assertTrue(res.state().vy() < 0.0, "Flameout must produce zero thrust and fall");

		var soft = StarshipManualFlightPhysics.evaluateImpact(0.22, -0.20, 4.0f, -3.0f, 1.0f);
		assertTrue(soft.safeTouchdown());
		assertEquals(0.0f, soft.hullDamage(), 0.001f);

		var bellyGearUp = StarshipManualFlightPhysics.evaluateImpact(0.55, -0.45, 5.0f, 2.0f, 0.0f);
		assertFalse(bellyGearUp.safeTouchdown());
		assertTrue(bellyGearUp.hullDamage() > 5.0f, "Gear-up hard touchdown must inflict hull damage");

		var cliffSlam = StarshipManualFlightPhysics.evaluateImpact(1.40, -0.20, 0.0f, 25.0f, 0.0f);
		assertFalse(cliffSlam.safeTouchdown());
		assertTrue(cliffSlam.hullDamage() >= 20.0f && cliffSlam.hullDamage() <= 55.0f,
			"High-speed cliff impact must deal substantial non-lethal hull damage, got " + cliffSlam.hullDamage());

		// Fuel flow curve: zero at cut throttle, higher in VTOL than wing cruise, ~6.5-8.0/s at full throttle
		assertEquals(0.0, StarshipManualFlightPhysics.computeFuelBurnRatePerSec(0.0f, true), 0.001);
		double cruiseFull = StarshipManualFlightPhysics.computeFuelBurnRatePerSec(1.0f, false);
		double vtolFull = StarshipManualFlightPhysics.computeFuelBurnRatePerSec(1.0f, true);
		assertTrue(cruiseFull >= 6.0 && cruiseFull <= 7.0, "Full cruise burn should be ~6.5/s, got " + cruiseFull);
		assertTrue(vtolFull > cruiseFull && vtolFull <= 8.5, "Full VTOL burn should exceed cruise (~8.0/s), got " + vtolFull);
	}

	@Test
	void aftThrustersExertRealPitchDownTorqueInManualVtolAndHoverModeTrimsNoseUp() {
		// 1. In pure manual VTOL (Hover OFF) starting flat at 0 deg pitch, aft-mounted downward thrusters
		//    sit behind the Center of Mass and exert real nose-down pitch torque!
		var flatManual = new StarshipManualFlightPhysics.FlightState(
			0.0, 0.0, 0.0,
			0.0f, 0.0f, 0.0f,
			0.0f, 0.0f, 0.0f,
			0.80f, 0.80f, StarshipManualFlightPhysics.VTOL_NOZZLE_ANGLE_DEG, 1.0f, true, false
		);
		var neutral = new StarshipManualFlightPhysics.PilotInput(0f, 0f, 0f, 0f);
		for (int i = 0; i < 15; i++) {
			flatManual = StarshipManualFlightPhysics.step(flatManual, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(flatManual.pitchDeg() < -3.0f,
			"Aft-mounted VTOL thrusters behind CoM must exert nose-down torque in untrimmed manual hover, got pitch=" + flatManual.pitchDeg());

		// 2. In Hover Mode (ON), ship smoothly trims to +9 deg nose-up balance stance, brakes forward drift,
		//    and stabilizes vertical velocity cleanly!
		var hoverState = new StarshipManualFlightPhysics.FlightState(
			0.0, -0.15, 0.45,
			0.0f, -6.0f, 12.0f,
			0.0f, 0.0f, 0.0f,
			0.50f, 0.50f, 70.0f, 1.0f, true, true
		);
		for (int i = 0; i < 90; i++) {
			hoverState = StarshipManualFlightPhysics.step(hoverState, neutral, EARTH, 1.0f, true, true).state();
		}
		assertTrue(hoverState.pitchDeg() >= 6.0f && hoverState.pitchDeg() <= 13.0f,
			"Hover Mode must settle into realistic +9° nose-up CoM balance attitude, got pitch=" + hoverState.pitchDeg());
		assertTrue(Math.abs(hoverState.rollDeg()) < 2.5f,
			"Hover Mode must level roll, got roll=" + hoverState.rollDeg());
		assertTrue(Math.abs(hoverState.vy()) < 0.06,
			"Hover Mode PID must stabilize vertical speed near 0, got vy=" + hoverState.vy());
		assertTrue(Math.abs(hoverState.vz()) < 0.12,
			"Hover Mode must flare and brake horizontal drift, got vz=" + hoverState.vz());
	}
}
