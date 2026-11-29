package com.galacticpurpose.network;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C payload triggering a smooth cinematic fade & title banner when Mars advances to a new planetary stage
 * (Liquid Water -> Biosphere Flora -> Habitable Mars).
 */
public record MarsStageTransitionPayload(
	int stageOrdinal,
	String titleKey,
	String subtitleKey
) implements CustomPacketPayload {
	public static final Type<MarsStageTransitionPayload> TYPE =
		new Type<>(GalacticPurpose.id("mars_stage_transition"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MarsStageTransitionPayload> CODEC =
		StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MarsStageTransitionPayload::stageOrdinal,
			ByteBufCodecs.STRING_UTF8, MarsStageTransitionPayload::titleKey,
			ByteBufCodecs.STRING_UTF8, MarsStageTransitionPayload::subtitleKey,
			MarsStageTransitionPayload::new
		);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
