package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.quality.GrindstonePreview;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Server-calculated refinement prices for the held piece at the station being looked at. */
public record GrindstonePreviewPacket(GrindstonePreview preview) implements CustomPacketPayload {

    public static final Type<GrindstonePreviewPacket> TYPE = new Type<>(ImmersiveSmithing.id("grindstone_preview"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrindstonePreviewPacket> STREAM_CODEC =
            StreamCodec.ofMember(GrindstonePreviewPacket::encode, GrindstonePreviewPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(preview.dimension());
        buf.writeBlockPos(preview.pos());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, preview.piece());
        buf.writeVarInt(preview.durabilityCost());
        buf.writeVarInt(preview.efficacyCost());
    }

    public static GrindstonePreviewPacket decode(RegistryFriendlyByteBuf buf) {
        return new GrindstonePreviewPacket(new GrindstonePreview(buf.readResourceLocation(), buf.readBlockPos(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt()));
    }
}
