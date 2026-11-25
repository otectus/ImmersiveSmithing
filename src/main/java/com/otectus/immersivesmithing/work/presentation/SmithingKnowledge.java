package com.otectus.immersivesmithing.work.presentation;

import com.otectus.immersivesmithing.material.CastOutputs;
import com.otectus.immersivesmithing.material.MaterialFamily;
import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.network.packet.KnowledgePacket;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessProfiles;
import com.otectus.immersivesmithing.work.ProcessResolver;
import com.otectus.immersivesmithing.work.ThermalProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Builds the public smithing reference ({@link KnowledgePacket}) from the same resolved generation the forge uses: the
 * loaded process profiles and pattern map, and the material registry with its heat bands. Each rebuild of the smithing
 * data makes a new generation, sent to everyone; a joining player gets the current one. Never includes anything personal.
 */
public final class SmithingKnowledge {
    private static final AtomicInteger GENERATION = new AtomicInteger();
    @Nullable
    private static volatile KnowledgePacket current;

    /** The smithing data was rebuilt (server start, datapack sync, reload): a new generation for everyone. */
    public static void rebuilt(@Nullable MinecraftServer server) {
        current = build(GENERATION.incrementAndGet());
        if (server != null && current != null) ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), current);
    }

    /** A player joined: the current generation, built now if the data was never published. */
    public static void sendTo(ServerPlayer player) {
        if (player instanceof FakePlayer || player.connection == null) return;
        KnowledgePacket packet = current;
        if (packet == null) packet = current = build(GENERATION.incrementAndGet());
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void onServerStopping() {
        current = null;
    }

    @Nullable
    public static KnowledgePacket current() {
        return current;
    }

    public static KnowledgePacket build(int generation) {
        List<CompoundTag> profiles = new ArrayList<>();
        for (ProcessProfile profile : new java.util.TreeMap<>(ProcessProfiles.all()).values()) {
            if (profiles.size() >= KnowledgePacket.MAX_PROFILES) break;
            profiles.add(profile.save());
        }
        Map<ResourceLocation, ResourceLocation> patterns = new LinkedHashMap<>();
        for (var entry : new java.util.TreeMap<>(ProcessProfiles.patternMap()).entrySet()) {
            if (patterns.size() >= KnowledgePacket.MAX_PATTERNS) break;
            patterns.put(entry.getKey(), entry.getValue());
        }
        Map<ResourceLocation, ThermalProfile> thermals = ProcessResolver.materialThermals();
        List<KnowledgePacket.Material> materials = new ArrayList<>();
        List<MaterialFamily> families = new ArrayList<>(SmithingData.current().materials().families());
        families.sort(Comparator.comparing(f -> f.id().toString()));
        for (MaterialFamily family : families) {
            if (materials.size() >= KnowledgePacket.MAX_MATERIALS) break;
            ThermalProfile thermal = thermals.get(family.id());
            materials.add(new KnowledgePacket.Material(family.id(), family.displayName(), family.tint(), thermal != null ? thermal.save() : null,
                    family.requiresIgnition(), family.requiredFuelTag() != null ? family.requiredFuelTag().location() : null,
                    family.meltMultiplier(), family.upgradePolicy().id(), sources(family), cast(family.casting())));
        }
        return new KnowledgePacket(generation, List.copyOf(profiles), Map.copyOf(patterns), List.copyOf(materials));
    }

    /** Example sources, one per value (nugget, ingot, raw, block), then the rest, within the bound. */
    private static List<KnowledgePacket.Source> sources(MaterialFamily family) {
        List<KnowledgePacket.Source> out = new ArrayList<>();
        Set<Integer> values = new LinkedHashSet<>();
        for (MaterialFamily.Source source : family.sources()) {
            if (out.size() >= KnowledgePacket.MAX_SOURCES) break;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(source.item());
            if (id != null && values.add(source.units())) out.add(new KnowledgePacket.Source(id, source.units()));
        }
        for (MaterialFamily.Source source : family.sources()) {
            if (out.size() >= KnowledgePacket.MAX_SOURCES) break;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(source.item());
            if (id != null && out.stream().noneMatch(s -> s.item().equals(id))) out.add(new KnowledgePacket.Source(id, source.units()));
        }
        return out;
    }

    private static List<ResourceLocation> cast(CastOutputs casting) {
        List<ResourceLocation> out = new ArrayList<>();
        for (CastOutputs.Output output : casting.offered(true)) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(output.item());
            if (id != null && !out.contains(id) && out.size() < KnowledgePacket.MAX_SOURCES) out.add(id);
        }
        return out;
    }

    private SmithingKnowledge() {}
}
