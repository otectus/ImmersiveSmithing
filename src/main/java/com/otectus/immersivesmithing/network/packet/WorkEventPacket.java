package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.WorkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * An accepted (or refused) action at a station, sent to everyone tracking it (protocol 8). The material change, its sound,
 * its sparks and the smith's visible motion all come from this one event, at the contact point in station-local
 * coordinates (anvil blows: the canonical point on the piece).
 */
public record WorkEventPacket(ResourceLocation dimension, BlockPos pos, int instance, long serial, int eventType, int actorId,
                              @Nullable UUID actor, int hand, int sequence, float x, float y, float z, float strength,
                              int data, int piece, long gameTime) implements CustomPacketPayload {
    /** Station-local coordinates and canonical piece points stay well inside this. */
    public static final float COORDINATE_LIMIT = 4F;

    public static final Type<WorkEventPacket> TYPE = new Type<>(ImmersiveSmithing.id("work_event"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkEventPacket> STREAM_CODEC =
            StreamCodec.ofMember(WorkEventPacket::encode, WorkEventPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public boolean valid() {
        return WorkEvents.validType(eventType) && hand >= WorkEvents.HAND_MAIN && hand <= WorkEvents.HAND_NONE && serial > 0
                && finite(x) && finite(y) && finite(z) && Float.isFinite(strength) && data >= 0 && data < (1 << 20)
                && sequence >= 0 && gameTime >= 0;
    }

    private static boolean finite(float value) {
        return Float.isFinite(value) && Math.abs(value) <= COORDINATE_LIMIT;
    }

    /** Strength as presentation uses it: 0..1. */
    public float clampedStrength() {
        return Math.max(0F, Math.min(1F, strength));
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeInt(instance);
        buf.writeVarLong(serial);
        buf.writeByte(eventType);
        buf.writeVarInt(actorId + 1);
        buf.writeBoolean(actor != null);
        if (actor != null) buf.writeUUID(actor);
        buf.writeByte(hand);
        buf.writeVarInt(sequence);
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeFloat(z);
        buf.writeFloat(strength);
        buf.writeVarInt(data);
        buf.writeInt(piece);
        buf.writeVarLong(gameTime);
    }

    public static WorkEventPacket decode(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        BlockPos pos = buf.readBlockPos();
        int instance = buf.readInt();
        long serial = buf.readVarLong();
        int type = buf.readUnsignedByte();
        int actorId = buf.readVarInt() - 1;
        UUID actor = buf.readBoolean() ? buf.readUUID() : null;
        int hand = buf.readUnsignedByte();
        int sequence = buf.readVarInt();
        float x = buf.readFloat(), y = buf.readFloat(), z = buf.readFloat(), strength = buf.readFloat();
        int data = buf.readVarInt();
        int piece = buf.readInt();
        long gameTime = buf.readVarLong();
        return new WorkEventPacket(dimension, pos, instance, serial, type, actorId, actor, hand, sequence, x, y, z, strength,
                data, piece, gameTime);
    }
}
