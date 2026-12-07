package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The server's effective configuration as TOML text, for a remote client: the shared file in shared mode, which Forge's
 * own handshake sync (the world file's bytes) knows nothing about. Sent on login and after every rebuild (protocol 4).
 */
public record ConfigSyncPacket(byte[] toml) implements CustomPacketPayload {
    private static final int MAX_BYTES = 1 << 20;

    public static final Type<ConfigSyncPacket> TYPE = new Type<>(ImmersiveSmithing.id("config_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSyncPacket> STREAM_CODEC =
            StreamCodec.ofMember(ConfigSyncPacket::encode, ConfigSyncPacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeByteArray(toml);
    }

    public static ConfigSyncPacket decode(RegistryFriendlyByteBuf buf) {
        return new ConfigSyncPacket(buf.readByteArray(MAX_BYTES));
    }
}
