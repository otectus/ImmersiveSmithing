package com.otectus.immersivesmithing.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Per-piece metal accounting, independent of quality: a discounted forging cannot return its undiscounted cost. */
public final class RecyclingData {
    public record Entry(ResourceLocation family, int units) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                ResourceLocation.CODEC.fieldOf("family").forGetter(Entry::family),
                Codec.INT.fieldOf("units").forGetter(Entry::units)
        ).apply(inst, Entry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Entry::family,
                ByteBufCodecs.VAR_INT, Entry::units,
                Entry::new
        );
    }

    public static void record(ItemStack stack, ResourceLocation family, int units) {
        stack.set(ModDataComponents.RECYCLING.get(), new Entry(family, Math.max(0, units)));
    }

    private static boolean hasRecord(ItemStack stack) {
        return stack.has(ModDataComponents.RECYCLING.get());
    }

    /** Old/found pieces retain their normal value. A recorded cap can only reduce it, before efficiency is applied. */
    static Optional<RecyclingValue> limit(ItemStack stack, RecyclingValue value) {
        Entry entry = stack.get(ModDataComponents.RECYCLING.get());
        if (entry == null) return Optional.of(value);
        // Unknown or changed composition is not permission to refund a different metal.
        if (!value.family().equals(entry.family())) return Optional.empty();
        int units = Math.min(value.units(), Math.max(0, entry.units()));
        return Optional.of(new RecyclingValue(value.family(), units, value.rule()));
    }

    /**
     * A crafting repair/remake must not wash off a discount, even with quality inheritance disabled or two graded
     * inputs. Count one consumed item per occupied crafting slot, including added raw stock of the result's metal;
     * never refund more than either the result's usual value or the known metal in those inputs.
     */
    public static void inherit(ItemStack result, Container inputs) {
        if (result.isEmpty()) return;
        boolean recorded = false;
        for (int i = 0; i < inputs.getContainerSize(); i++) recorded |= hasRecord(inputs.getItem(i));
        if (!recorded) return;
        Optional<RecyclingValue> normal = MaterialResolver.baseRecyclingValue(result);
        if (normal.isEmpty()) return;
        RecyclingValue value = normal.get();
        long total = 0;
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            ItemStack input = inputs.getItem(i);
            if (input.isEmpty()) continue;
            MaterialRegistry.Entry stock = SmithingData.current().materials().lookup(input.getItem());
            if (stock != null) {
                if (stock.family().equals(value.family())) total += stock.units();
            } else {
                RecyclingValue piece = MaterialResolver.recyclingValue(input).orElse(null);
                if (piece != null && piece.family().equals(value.family())) total += piece.units();
            }
        }
        int cap = (int) Math.min(value.units(), total / result.getCount());
        record(result, value.family(), cap);
    }

    private RecyclingData() {}
}
