package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The server ended a session without a result (cancelled, walked away, tool changed...). */
public record CloseSessionPacket(int sessionId, Component reason) implements CustomPacketPayload {

    public static final Type<CloseSessionPacket> TYPE = new Type<>(ImmersiveSmithing.id("close_session"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloseSessionPacket> STREAM_CODEC =
            StreamCodec.ofMember(CloseSessionPacket::encode, CloseSessionPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, reason);
    }

    public static CloseSessionPacket decode(RegistryFriendlyByteBuf buf) {
        return new CloseSessionPacket(buf.readVarInt(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf));
    }
}
