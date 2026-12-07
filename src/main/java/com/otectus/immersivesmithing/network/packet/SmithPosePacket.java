package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Where a smith works now (protocol 8): the station they hold (dimension, position, instance, kind) since a server game
 * time, or {@code station = -1} when they hold none. Sent when the hold changes, to everyone tracking the smith and the
 * smith, and to a player who starts tracking a smith, so a late observer sees the smith at their station without any old
 * blow being replayed.
 */
public record SmithPosePacket(int actorId, UUID actor, ResourceLocation dimension, BlockPos pos, int instance, int station, long since)
        implements CustomPacketPayload {

    public static final Type<SmithPosePacket> TYPE = new Type<>(ImmersiveSmithing.id("smith_pose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SmithPosePacket> STREAM_CODEC =
            StreamCodec.ofMember(SmithPosePacket::encode, SmithPosePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public boolean valid() {
        return station >= -1 && station < WorkLeases.Station.values().length && since >= 0;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(actorId);
        buf.writeUUID(actor);
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeInt(instance);
        buf.writeByte(station + 1);
        buf.writeVarLong(since);
    }

    public static SmithPosePacket decode(RegistryFriendlyByteBuf buf) {
        return new SmithPosePacket(buf.readVarInt(), buf.readUUID(), buf.readResourceLocation(), buf.readBlockPos(), buf.readInt(),
                buf.readUnsignedByte() - 1, buf.readVarLong());
    }
}
