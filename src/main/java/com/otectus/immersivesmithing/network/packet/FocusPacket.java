package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The server's answer about a smith's work view at a station: open (the smith was admitted and holds the station) or closed
 * (refused, or ended by the server). Why is told separately, as a station message.
 */
public record FocusPacket(boolean open, BlockPos pos) implements CustomPacketPayload {

    public static final Type<FocusPacket> TYPE = new Type<>(ImmersiveSmithing.id("focus"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FocusPacket> STREAM_CODEC =
            StreamCodec.ofMember(FocusPacket::encode, FocusPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(open);
        buf.writeBlockPos(pos);
    }

    public static FocusPacket decode(RegistryFriendlyByteBuf buf) {
        return new FocusPacket(buf.readBoolean(), buf.readBlockPos());
    }
}
