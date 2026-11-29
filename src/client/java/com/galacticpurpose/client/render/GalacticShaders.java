package com.galacticpurpose.client.render;

import com.galacticpurpose.GalacticPurpose;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * Registers Galactic Purpose's native Minecraft 1.21.1 GLSL Core Shaders with automatic
 * Iris/Oculus fallback safety so shaderpack users never experience pipeline conflicts.
 */
public final class GalacticShaders {
	private static ShaderInstance singularityDiskShader;
	private static boolean externalShaderModDetected;

	private GalacticShaders() {
	}

	public static void register() {
		externalShaderModDetected = FabricLoader.getInstance().isModLoaded("iris")
			|| FabricLoader.getInstance().isModLoaded("oculus");
		CoreShaderRegistrationCallback.EVENT.register(ctx -> {
			ctx.register(
				GalacticPurpose.id("singularity_disk"),
				DefaultVertexFormat.POSITION_COLOR,
				shader -> singularityDiskShader = shader
			);
		});
	}

	public static ShaderInstance singularityDiskOrFallback() {
		if (!externalShaderModDetected && singularityDiskShader != null) {
			return singularityDiskShader;
		}
		return GameRenderer.getPositionColorShader();
	}
}
