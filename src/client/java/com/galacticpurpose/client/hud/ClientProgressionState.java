package com.galacticpurpose.client.hud;

import com.galacticpurpose.network.ProgressionSyncPayload;
import com.galacticpurpose.progression.MissionProgress;
import net.minecraft.network.chat.Component;

/**
 * Client-side cache of the player's synced Galactic Purpose milestone flags and objective HUD toggle.
 */
public final class ClientProgressionState {
	private static int flags = 0;
	private static boolean objectiveHudVisible = true;

	private ClientProgressionState() {
	}

	public static void apply(ProgressionSyncPayload payload) {
		flags = payload.flags();
	}

	public static void reset() {
		flags = 0;
	}

	public static int flags() {
		return flags;
	}

	public static boolean isObjectiveHudVisible() {
		return objectiveHudVisible;
	}

	public static boolean toggleObjectiveHudVisible() {
		objectiveHudVisible = !objectiveHudVisible;
		return objectiveHudVisible;
	}

	public static MissionProgress.Objective resolveLiveObjective() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		com.galacticpurpose.wormhole.ExoplanetRoute liveExo = ClientExoplanetState.isActiveInDimension()
			? ClientExoplanetState.route()
			: (mc.level != null ? com.galacticpurpose.wormhole.ExoplanetRoute.fromDimensionId(mc.level.dimension().location()) : null);
		return MissionProgress.resolveObjective(
			flags,
			ClientClimateState.isActiveInDimension(),
			ClientMarsState.isActiveInDimension(),
			ClientMarsState.isRedGiantActive(),
			liveExo != null,
			liveExo,
			ClientStellarState.stage()
		);
	}

	public static Component formatObjectiveComponent(MissionProgress.Objective obj) {
		if (obj.argKey() != null && obj.progressCount() >= 0) {
			return Component.translatable(obj.translationKey(), Component.translatable(obj.argKey()), obj.progressCount());
		}
		if (obj.argKey() != null) {
			return Component.translatable(obj.translationKey(), Component.translatable(obj.argKey()));
		}
		if (obj.progressCount() >= 0) {
			return Component.translatable(obj.translationKey(), obj.progressCount());
		}
		return Component.translatable(obj.translationKey());
	}
}
