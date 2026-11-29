package com.galacticpurpose.network;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client-to-server hotkey payload [B] requesting the server to open the player's best carried Expedition Backpack.
 */
public record OpenBackpackPayload() implements CustomPacketPayload {
	public static final OpenBackpackPayload INSTANCE = new OpenBackpackPayload();
	public static final Type<OpenBackpackPayload> TYPE =
		new Type<>(GalacticPurpose.id("open_backpack"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenBackpackPayload> CODEC =
		StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
