package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.minigame.SessionManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The recipe the smith picked. Only ids the server offered for this session are accepted. */
public record SelectForgeRecipePacket(int sessionId, ResourceLocation recipeId) implements CustomPacketPayload {

    public static final Type<SelectForgeRecipePacket> TYPE = new Type<>(ImmersiveSmithing.id("select_forge_recipe"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelectForgeRecipePacket> STREAM_CODEC =
            StreamCodec.ofMember(SelectForgeRecipePacket::encode, SelectForgeRecipePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeResourceLocation(recipeId);
    }

    public static SelectForgeRecipePacket decode(RegistryFriendlyByteBuf buf) {
        return new SelectForgeRecipePacket(buf.readVarInt(), buf.readResourceLocation());
    }

    public void handleServer(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) SessionManager.selectRecipe(player, sessionId, recipeId);
        });
    }
}
