package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.network.packet.KnowledgePacket;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessResolver;
import com.otectus.immersivesmithing.work.ThermalProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The client's copy of the server's public smithing reference ({@link KnowledgePacket}): the process profiles and their
 * patterns, and the material families with heat bands and fuel rules, of the server's current generation. The Smithing
 * Guide's live cards and the tutorials' server examples read only this (and the synced recipes and config), never local
 * server defaults, so a remote server's datapacks and settings are what the reader sees. Until the first packet arrives
 * {@link #available()} is false and the cards say the reference is still loading.
 *
 * <p>Process resolution mirrors {@link ProcessResolver#explain}: a recipe's own profile, then its anvil pattern's, then
 * the pattern its result classifies as, then the generic profile.</p>
 */
public final class KnowledgeView {
    public record Material(ResourceLocation family, Component name, int tint, @Nullable ThermalProfile thermal, boolean requiresIgnition,
                           @Nullable ResourceLocation fuelTag, float meltMultiplier, String upgradePolicy, List<KnowledgePacket.Source> sources,
                           List<ResourceLocation> castItems) {}

    private static volatile int generation = -1;
    private static volatile Map<ResourceLocation, ProcessProfile> profiles = Map.of();
    private static volatile Map<ResourceLocation, ResourceLocation> patterns = Map.of();
    private static volatile Map<ResourceLocation, Material> materials = Map.of();

    public static void install(KnowledgePacket packet) {
        Map<ResourceLocation, ProcessProfile> loadedProfiles = new LinkedHashMap<>();
        for (CompoundTag tag : packet.profiles()) {
            ProcessProfile profile = ProcessProfile.load(tag);
            if (profile != null) loadedProfiles.put(profile.id(), profile);
        }
        Map<ResourceLocation, Material> loadedMaterials = new LinkedHashMap<>();
        for (KnowledgePacket.Material m : packet.materials()) {
            ThermalProfile thermal = null;
            if (m.thermal() != null) {
                try {
                    thermal = ThermalProfile.load(m.thermal());
                } catch (RuntimeException e) {
                    thermal = null;
                }
            }
            loadedMaterials.put(m.family(), new Material(m.family(), m.name(), m.tint(), thermal, m.requiresIgnition(), m.fuelTag(),
                    m.meltMultiplier(), m.upgradePolicy(), m.sources(), m.castItems()));
        }
        profiles = Collections.unmodifiableMap(loadedProfiles);
        patterns = Map.copyOf(packet.patterns());
        materials = Collections.unmodifiableMap(loadedMaterials);
        generation = packet.generation();
    }

    /** Leaving a server: nothing of its reference may describe the next one. */
    public static void clear() {
        profiles = Map.of();
        patterns = Map.of();
        materials = Map.of();
        generation = -1;
    }

    public static boolean available() {
        return generation >= 0;
    }

    /** The server's generation of the reference: cached cards of another generation are stale. */
    public static int generation() {
        return generation;
    }

    public static Map<ResourceLocation, ProcessProfile> profiles() {
        return profiles;
    }

    @Nullable
    public static ProcessProfile profile(@Nullable ResourceLocation id) {
        return id == null ? null : profiles.get(id);
    }

    public static Map<ResourceLocation, ResourceLocation> patterns() {
        return patterns;
    }

    public static Map<ResourceLocation, Material> materials() {
        return materials;
    }

    @Nullable
    public static Material material(@Nullable ResourceLocation family) {
        return family == null ? null : materials.get(family);
    }

    @Nullable
    public static ProcessProfile forPattern(@Nullable ResourceLocation pattern) {
        ResourceLocation id = pattern == null ? null : patterns.get(pattern);
        return id == null ? null : profiles.get(id);
    }

    /** The process a recipe uses on this server, as the forge would resolve it. */
    @Nullable
    public static ProcessProfile resolve(SmithingRecipe recipe) {
        if (!available()) return null;
        ProcessProfile explicit = profile(recipe.processProfile());
        if (explicit != null) return explicit;
        ProcessProfile byPattern = forPattern(recipe.anvilPattern());
        if (byPattern != null) return byPattern;
        ProcessProfile byClass = forPattern(EquipmentClassifier.classify(recipe.result()));
        if (byClass != null) return byClass;
        return profile(com.otectus.immersivesmithing.work.ProcessProfiles.GENERIC_ID);
    }

    /** The heat bands a piece of this family and profile works in on this server. */
    public static ThermalProfile thermal(@Nullable ResourceLocation family, @Nullable ProcessProfile profile) {
        Material material = material(family);
        if (material != null && material.thermal() != null) return material.thermal();
        if (profile != null && profile.heat() != null) return profile.heat();
        return ThermalProfile.DEFAULT;
    }

    private KnowledgeView() {}
}
