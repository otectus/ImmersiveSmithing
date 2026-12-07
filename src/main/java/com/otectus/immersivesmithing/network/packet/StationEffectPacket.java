package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sparks, steam and similar effects, spawned client-side so each player's particle settings apply. */
public record StationEffectPacket(BlockPos pos, int eventType, float strength) implements CustomPacketPayload {

    public static final Type<StationEffectPacket> TYPE = new Type<>(ImmersiveSmithing.id("station_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationEffectPacket> STREAM_CODEC =
            StreamCodec.ofMember(StationEffectPacket::encode, StationEffectPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(eventType);
        buf.writeFloat(strength);
    }

    public static StationEffectPacket decode(RegistryFriendlyByteBuf buf) {
        return new StationEffectPacket(buf.readBlockPos(), buf.readVarInt(), buf.readFloat());
    }
}
