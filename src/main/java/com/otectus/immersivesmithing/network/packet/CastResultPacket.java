package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The server's answer in the Forge screen's selection stage: after a cast (what was cast, how much metal is left) or a
 * refused choice of a dimmed recipe. It carries the refreshed recipe rows and cast options; {@code closed} means the forge
 * is empty and the session is over.
 */
public record CastResultPacket(int sessionId, int sequence, ItemStack cast, int moltenUnits, List<OpenForgeScreenPacket.Entry> entries,
                               List<OpenForgeScreenPacket.CastOption> castOptions, Component message, boolean closed)
        implements CustomPacketPayload {

    public static final Type<CastResultPacket> TYPE = new Type<>(ImmersiveSmithing.id("cast_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastResultPacket> STREAM_CODEC =
            StreamCodec.ofMember(CastResultPacket::encode, CastResultPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(sequence);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, cast);
        buf.writeVarInt(moltenUnits);
        OpenForgeScreenPacket.writeEntries(buf, entries);
        OpenForgeScreenPacket.writeCastOptions(buf, castOptions);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, message);
        buf.writeBoolean(closed);
    }

    public static CastResultPacket decode(RegistryFriendlyByteBuf buf) {
        return new CastResultPacket(buf.readVarInt(), buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(),
                OpenForgeScreenPacket.readEntries(buf), OpenForgeScreenPacket.readCastOptions(buf),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readBoolean());
    }
}
