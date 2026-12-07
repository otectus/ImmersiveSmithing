package com.otectus.immersivesmithing.quality;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Per-stack smithing quality, stored in {@link ModDataComponents#QUALITY} so other mods' data is left alone.
 * Stacks without it behave exactly like ordinary items (Standard baseline).
 */
public record QualityData(int forgeScore, int anvilScore, boolean faulty) {
    public static final String ROOT = "immersive_smithing";
    public static final int VERSION = 1;
    public static final String CARRY = "DurabilityCarry";

    public static final Codec<QualityData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("forge_score").forGetter(QualityData::forgeScore),
            Codec.INT.fieldOf("anvil_score").forGetter(QualityData::anvilScore),
            Codec.BOOL.optionalFieldOf("faulty", false).forGetter(QualityData::faulty)
    ).apply(inst, QualityData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, QualityData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QualityData::forgeScore,
            ByteBufCodecs.VAR_INT, QualityData::anvilScore,
            ByteBufCodecs.BOOL, QualityData::faulty,
            QualityData::new
    );

    public QualityData {
        forgeScore = Mth.clamp(forgeScore, 0, 100);
        anvilScore = Mth.clamp(anvilScore, 0, 100);
    }

    public SmithingQuality quality() {
        return SmithingQuality.overall(forgeScore, anvilScore, faulty);
    }

    public int overallScore() {
        return SmithingQuality.overallScore(forgeScore, anvilScore);
    }

    public SmithingQuality durabilityQuality() {
        return faulty ? SmithingQuality.FAULTY : SmithingQuality.fromScore(forgeScore);
    }

    public SmithingQuality efficacyQuality() {
        return faulty ? SmithingQuality.FAULTY : SmithingQuality.fromScore(anvilScore);
    }

    public QualityData withForgeScore(int score) {
        return new QualityData(score, anvilScore, faulty);
    }

    public QualityData withAnvilScore(int score) {
        return new QualityData(forgeScore, score, faulty);
    }

    public static boolean has(ItemStack stack) {
        return stack.has(ModDataComponents.QUALITY.get());
    }

    public static Optional<QualityData> get(ItemStack stack) {
        return Optional.ofNullable(stack.get(ModDataComponents.QUALITY.get()));
    }

    /** Writes this quality onto the stack, keeping any durability carry already accumulated. */
    public void apply(ItemStack stack) {
        stack.set(ModDataComponents.QUALITY.get(), this);
    }

    /** Removes quality and smithing provenance (used when equipment is melted down). */
    public static void clear(ItemStack stack) {
        stack.remove(ModDataComponents.QUALITY.get());
        stack.remove(ModDataComponents.DURABILITY_CARRY.get());
        stack.remove(ModDataComponents.MAKERS_MARK.get());
        stack.remove(ModDataComponents.RECYCLING.get());
    }
}
