package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientPacketHandler;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Where a smith works now (protocol 8): the station they hold (dimension, position, instance, kind) since a server game
 * time, or {@code station = -1} when they hold none. Sent when the hold changes, to everyone tracking the smith and the
 * smith, and to a player who starts tracking a smith, so a late observer sees the smith at their station without any old
 * blow being replayed. Everything else continuous is already synchronised by the stations themselves (the grindstone's
 * contact, the trough's quench) or by the held items (loaded tongs). Carries no animation, path or timing instruction.
 */
public record SmithPosePacket(int actorId, UUID actor, ResourceLocation dimension, BlockPos pos, int instance, int station, long since) {

    public boolean valid() {
        return station >= -1 && station < WorkLeases.Station.values().length && since >= 0;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(actorId);
        buf.writeUUID(actor);
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeInt(instance);
        buf.writeByte(station + 1);
        buf.writeVarLong(since);
    }

    public static SmithPosePacket decode(FriendlyByteBuf buf) {
        return new SmithPosePacket(buf.readVarInt(), buf.readUUID(), buf.readResourceLocation(), buf.readBlockPos(), buf.readInt(),
                buf.readUnsignedByte() - 1, buf.readVarLong());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.smithPose(this)));
        ctx.get().setPacketHandled(true);
    }
}
