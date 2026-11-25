package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientPacketHandler;
import com.otectus.immersivesmithing.work.WorkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * An accepted (or refused) action at a station, sent to everyone tracking it (protocol 8). The material change, its sound,
 * its sparks and the smith's visible motion all come from this one event, at the contact point in station-local
 * coordinates (anvil blows: the canonical point on the piece).
 *
 * <ul>
 *   <li>{@code dimension}, {@code pos}, {@code instance}: the station; an event for another dimension or a replaced
 *       station (another instance at the same place) is dropped.</li>
 *   <li>{@code serial}: unique for the server's run, the deduplication key. {@code sequence} is the acting client's own
 *       intent number (0 when the event answers none: an ordinary block use), only used to match its predicted tool
 *       motion.</li>
 *   <li>{@code actorId}/{@code actor}: the smith (entity id and UUID; -1/null for none), {@code hand}:
 *       {@link WorkEvents#HAND_MAIN}, {@link WorkEvents#HAND_OFF} or {@link WorkEvents#HAND_NONE}.</li>
 *   <li>{@code piece}: a key of the piece or job concerned (0 none), {@code gameTime}: the server's level time.</li>
 * </ul>
 * Decoding is bounded and {@link #valid()} rejects anything out of range; the client never treats a coordinate, an
 * enum or a time from here as an instruction beyond presentation.
 */
public record WorkEventPacket(ResourceLocation dimension, BlockPos pos, int instance, long serial, int type, int actorId,
                              @Nullable UUID actor, int hand, int sequence, float x, float y, float z, float strength,
                              int data, int piece, long gameTime) {
    /** Station-local coordinates and canonical piece points stay well inside this. */
    public static final float COORDINATE_LIMIT = 4F;

    public boolean valid() {
        return WorkEvents.validType(type) && hand >= WorkEvents.HAND_MAIN && hand <= WorkEvents.HAND_NONE && serial > 0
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

    public void encode(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeInt(instance);
        buf.writeVarLong(serial);
        buf.writeByte(type);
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

    public static WorkEventPacket decode(FriendlyByteBuf buf) {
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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.workEvent(this)));
        ctx.get().setPacketHandled(true);
    }
}
