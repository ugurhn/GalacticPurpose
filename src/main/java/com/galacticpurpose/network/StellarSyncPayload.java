package com.galacticpurpose.network;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C galactic stellar state synchronizing dying/voided/newborn Sun, active wormhole-swallow
 * or protostar-genesis progress, selected spectrum, and Earth rehabilitation ratio.
 */
public record StellarSyncPayload(
	int stageOrdinal,
	int spectrumOrdinal,
	boolean stage1TargetLocked,
	boolean eventActive,
	int eventKind,
	float eventProgress,
	float earthRestorationProgress
) implements CustomPacketPayload {

	public static final Type<StellarSyncPayload> TYPE =
		new Type<>(GalacticPurpose.id("stellar_sync"));

	public static final StreamCodec<FriendlyByteBuf, StellarSyncPayload> CODEC = new StreamCodec<>() {
		@Override
		public StellarSyncPayload decode(FriendlyByteBuf buf) {
			return new StellarSyncPayload(
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readBoolean(),
				buf.readBoolean(),
				buf.readVarInt(),
				buf.readFloat(),
				buf.readFloat()
			);
		}

		@Override
		public void encode(FriendlyByteBuf buf, StellarSyncPayload p) {
			buf.writeVarInt(p.stageOrdinal);
			buf.writeVarInt(p.spectrumOrdinal);
			buf.writeBoolean(p.stage1TargetLocked);
			buf.writeBoolean(p.eventActive);
			buf.writeVarInt(p.eventKind);
			buf.writeFloat(p.eventProgress);
			buf.writeFloat(p.earthRestorationProgress);
		}
	};

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
