package com.galacticpurpose.network;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C payload syncing a player's persisted 6-Act milestone bitmask for the live Objective HUD and Codex checklist.
 */
public record ProgressionSyncPayload(int flags) implements CustomPacketPayload {
	public static final Type<ProgressionSyncPayload> TYPE =
		new Type<>(GalacticPurpose.id("progression_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ProgressionSyncPayload> CODEC =
		StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ProgressionSyncPayload::flags,
			ProgressionSyncPayload::new
		);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
