package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * The server's answer about a smith's work view at a station: open (the smith was admitted and holds the station) or closed
 * (refused, or ended by the server). Why is told separately, as a station message.
 */
public record FocusPacket(boolean open, BlockPos pos) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(open);
        buf.writeBlockPos(pos);
    }

    public static FocusPacket decode(FriendlyByteBuf buf) {
        return new FocusPacket(buf.readBoolean(), buf.readBlockPos());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.focus(this)));
        ctx.get().setPacketHandled(true);
    }
}
