package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkAction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One reported intent at a station: where (position and the station instance it was aimed at), what, a monotonic sequence
 * number, the target part, the point on the piece in canonical coordinates and flags. Decoding is bounded; everything else
 * is validated by {@link SmithingActionService} on the server thread.
 */
public record WorkActionPacket(BlockPos pos, int instance, int action, int sequence, int target, float u, float v, int flags)
        implements CustomPacketPayload {

    public static final Type<WorkActionPacket> TYPE = new Type<>(ImmersiveSmithing.id("work_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkActionPacket> STREAM_CODEC =
            StreamCodec.ofMember(WorkActionPacket::encode, WorkActionPacket::decode);

    public WorkActionPacket(BlockPos pos, int instance, WorkAction action, int sequence, int target, float u, float v, int flags) {
        this(pos, instance, action.ordinal(), sequence, target, u, v, flags);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(instance);
        buf.writeByte(action);
        buf.writeVarInt(sequence);
        buf.writeVarInt(target + 1);
        buf.writeFloat(u);
        buf.writeFloat(v);
        buf.writeByte(flags);
    }

    public static WorkActionPacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkActionPacket(buf.readBlockPos(), buf.readInt(), buf.readUnsignedByte(), buf.readVarInt(),
                Math.min(buf.readVarInt(), 64) - 1, buf.readFloat(), buf.readFloat(), buf.readUnsignedByte());
    }

    public void handleServer(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) SmithingActionService.handle(player, this);
        });
    }
}
