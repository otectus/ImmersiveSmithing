package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Opens the Maker's Mark screen for the piece in the given inventory slot. The stack travels along for display
 * because the inventory update may arrive a tick later; the server re-validates everything on signing.
 */
public record OpenMakersMarkPacket(int slot, ItemStack piece) implements CustomPacketPayload {

    public static final Type<OpenMakersMarkPacket> TYPE = new Type<>(ImmersiveSmithing.id("open_makers_mark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMakersMarkPacket> STREAM_CODEC =
            StreamCodec.ofMember(OpenMakersMarkPacket::encode, OpenMakersMarkPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(slot);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, piece);
    }

    public static OpenMakersMarkPacket decode(RegistryFriendlyByteBuf buf) {
        return new OpenMakersMarkPacket(buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
    }
}
