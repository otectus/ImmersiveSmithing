package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The server's public smithing reference (protocol 8), for the Smithing Guide's live cards and the tutorials' server
 * examples: the loaded process profiles and which anvil patterns they cover, and every material family with its heat
 * bands, fuel rule and example sources. Recipes themselves already reach clients through the recipe manager, and the
 * server config through Forge's config sync; this adds what neither carries. Public data only: no inventory, escrow or
 * personal progress. Sent at login, after every datapack sync and after {@code /immersivesmithing reload}, with a growing
 * {@code generation} so clients drop cached cards. Bounded on both sides.
 */
public record KnowledgePacket(int generation, List<CompoundTag> profiles, Map<ResourceLocation, ResourceLocation> patterns,
                              List<Material> materials) implements CustomPacketPayload {
    public static final int MAX_PROFILES = 256;
    public static final int MAX_PATTERNS = 1024;
    public static final int MAX_MATERIALS = 256;
    public static final int MAX_SOURCES = 12;

    public static final Type<KnowledgePacket> TYPE = new Type<>(ImmersiveSmithing.id("knowledge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KnowledgePacket> STREAM_CODEC =
            StreamCodec.ofMember(KnowledgePacket::encode, KnowledgePacket::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** One material family as the guide shows it. {@code thermal} is null when the family has no heat bands of its own. */
    public record Material(ResourceLocation family, Component name, int tint, @Nullable CompoundTag thermal, boolean requiresIgnition,
                           @Nullable ResourceLocation fuelTag, float meltMultiplier, String upgradePolicy, List<Source> sources,
                           List<ResourceLocation> castItems) {}

    public record Source(ResourceLocation item, int units) {}

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(generation);
        int profileCount = Math.min(MAX_PROFILES, profiles.size());
        buf.writeVarInt(profileCount);
        for (int i = 0; i < profileCount; i++) buf.writeNbt(profiles.get(i));
        int patternCount = Math.min(MAX_PATTERNS, patterns.size());
        buf.writeVarInt(patternCount);
        patterns.entrySet().stream().limit(patternCount).forEach(e -> {
            buf.writeResourceLocation(e.getKey());
            buf.writeResourceLocation(e.getValue());
        });
        int materialCount = Math.min(MAX_MATERIALS, materials.size());
        buf.writeVarInt(materialCount);
        for (int i = 0; i < materialCount; i++) {
            Material m = materials.get(i);
            buf.writeResourceLocation(m.family());
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, m.name());
            buf.writeInt(m.tint());
            buf.writeBoolean(m.thermal() != null);
            if (m.thermal() != null) buf.writeNbt(m.thermal());
            buf.writeBoolean(m.requiresIgnition());
            buf.writeBoolean(m.fuelTag() != null);
            if (m.fuelTag() != null) buf.writeResourceLocation(m.fuelTag());
            buf.writeFloat(m.meltMultiplier());
            buf.writeUtf(m.upgradePolicy(), 32);
            int sources = Math.min(MAX_SOURCES, m.sources().size());
            buf.writeVarInt(sources);
            for (int s = 0; s < sources; s++) {
                buf.writeResourceLocation(m.sources().get(s).item());
                buf.writeVarInt(m.sources().get(s).units());
            }
            int cast = Math.min(MAX_SOURCES, m.castItems().size());
            buf.writeVarInt(cast);
            for (int c = 0; c < cast; c++) buf.writeResourceLocation(m.castItems().get(c));
        }
    }

    public static KnowledgePacket decode(RegistryFriendlyByteBuf buf) {
        int generation = buf.readVarInt();
        int profileCount = bounded(buf.readVarInt(), MAX_PROFILES);
        List<CompoundTag> profiles = new ArrayList<>(profileCount);
        for (int i = 0; i < profileCount; i++) {
            CompoundTag tag = buf.readNbt();
            if (tag != null) profiles.add(tag);
        }
        int patternCount = bounded(buf.readVarInt(), MAX_PATTERNS);
        Map<ResourceLocation, ResourceLocation> patterns = new LinkedHashMap<>();
        for (int i = 0; i < patternCount; i++) patterns.put(buf.readResourceLocation(), buf.readResourceLocation());
        int materialCount = bounded(buf.readVarInt(), MAX_MATERIALS);
        List<Material> materials = new ArrayList<>(materialCount);
        for (int i = 0; i < materialCount; i++) {
            ResourceLocation family = buf.readResourceLocation();
            Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
            int tint = buf.readInt();
            CompoundTag thermal = buf.readBoolean() ? buf.readNbt() : null;
            boolean ignition = buf.readBoolean();
            ResourceLocation fuel = buf.readBoolean() ? buf.readResourceLocation() : null;
            float melt = buf.readFloat();
            String policy = buf.readUtf(32);
            int sourceCount = bounded(buf.readVarInt(), MAX_SOURCES);
            List<Source> sources = new ArrayList<>(sourceCount);
            for (int s = 0; s < sourceCount; s++) sources.add(new Source(buf.readResourceLocation(), buf.readVarInt()));
            int castCount = bounded(buf.readVarInt(), MAX_SOURCES);
            List<ResourceLocation> cast = new ArrayList<>(castCount);
            for (int c = 0; c < castCount; c++) cast.add(buf.readResourceLocation());
            materials.add(new Material(family, name, tint, thermal, ignition, fuel, Float.isFinite(melt) ? melt : 1F, policy,
                    List.copyOf(sources), List.copyOf(cast)));
        }
        return new KnowledgePacket(generation, List.copyOf(profiles), Map.copyOf(patterns), List.copyOf(materials));
    }

    private static int bounded(int count, int max) {
        if (count < 0 || count > max) throw new IllegalArgumentException("knowledge list of " + count + " exceeds " + max);
        return count;
    }
}
