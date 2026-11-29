package com.galacticpurpose.network;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S 3D physical flight-control input packet for InterstellarShipEntity manual piloting.
 */
public record StarshipInputPayload(
	float pitchInput,
	float rollInput,
	float yawRcsInput,
	float throttleDelta
) implements CustomPacketPayload {
	public static final Type<StarshipInputPayload> TYPE =
		new Type<>(GalacticPurpose.id("starship_input"));

	public static final StreamCodec<FriendlyByteBuf, StarshipInputPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, StarshipInputPayload::pitchInput,
		ByteBufCodecs.FLOAT, StarshipInputPayload::rollInput,
		ByteBufCodecs.FLOAT, StarshipInputPayload::yawRcsInput,
		ByteBufCodecs.FLOAT, StarshipInputPayload::throttleDelta,
		StarshipInputPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
