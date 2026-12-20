package com.otectus.immersivesmithing.material;

import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.api.IRecyclingValueProvider;
import com.otectus.immersivesmithing.compat.mazusfurnaces.MazusFurnacesCompat;
import com.otectus.immersivesmithing.compat.modular.ModularGearCompat;
import com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.registry.ModTags;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Answers "what metal is this stack, and how much of it" for the Smith's Forge. */
public final class MaterialResolver {

    public enum Kind { SOURCE, RECYCLE }

    public record Resolved(MaterialFamily family, int unitsEach, Kind kind, String rule) {}

    public static Optional<Resolved> resolve(ItemStack stack) {
        if (stack.isEmpty() || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)
                || com.otectus.immersivesmithing.compat.epicknights.LoadedEquipment.hasPayload(stack)
                || MazusFurnacesCompat.isRawOreBlocked(stack)
                || OvergearedCompat.isUnfinishedOrFailedOrCast(stack)
                || ModularGearCompat.isModularEquipment(stack)) return Optional.empty();
        SmithingData data = SmithingData.current();
        if (stack.is(ModTags.NON_RECYCLABLE) || data.isRecyclingExcluded(stack.getItem()) || ImmersiveSmithingAPI.isExcluded(stack)) return Optional.empty();
        MaterialRegistry.Entry entry = data.materials().lookup(stack.getItem());
        if (entry != null) {
            return data.materials().family(entry.family())
                    .map(f -> new Resolved(f, entry.units(), Kind.SOURCE, entry.rule()));
        }
        Optional<OvergearedCompat.PreheatedSource> preheated = OvergearedCompat.resolvePreheatedIngot(stack);
        if (preheated.isPresent()) {
            OvergearedCompat.PreheatedSource source = preheated.get();
            return data.materials().family(source.family())
                    .map(f -> new Resolved(f, source.units(), Kind.SOURCE, source.rule()));
        }
        return recyclingValue(stack).flatMap(value -> {
            int units = recycledUnits(stack, value.units());
            if (units <= 0) return Optional.empty();
            return data.materials().family(value.family()).map(f -> new Resolved(f, units, Kind.RECYCLE, value.rule()));
        });
    }

    /** True if {@code stack} would resolve as a meltable smithing material except that an external overhaul owns it. */
    public static boolean isExternalWorkflowMaterial(ItemStack stack) {
        if (stack.isEmpty() || !com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)) return false;
        if (com.otectus.immersivesmithing.compat.epicknights.LoadedEquipment.hasPayload(stack)
                || MazusFurnacesCompat.isRawOreBlocked(stack)
                || OvergearedCompat.isUnfinishedOrFailedOrCast(stack)
                || ModularGearCompat.isModularEquipment(stack)) return false;
        SmithingData data = SmithingData.current();
        if (stack.is(ModTags.NON_RECYCLABLE) || data.isRecyclingExcluded(stack.getItem()) || ImmersiveSmithingAPI.isExcluded(stack)) return false;
        MaterialRegistry.Entry entry = data.materials().lookup(stack.getItem());
        if (entry != null && data.materials().family(entry.family()).isPresent()) return true;
        return OvergearedCompat.resolvePreheatedIngot(stack)
                .flatMap(source -> data.materials().family(source.family()))
                .isPresent();
    }

    /** The unscaled metal content of a piece of equipment, if it can be determined safely. */
    public static Optional<RecyclingValue> recyclingValue(ItemStack stack) {
        return baseRecyclingValue(stack).flatMap(value -> RecyclingData.limit(stack, value));
    }

    /** Recipe/provider value before the per-piece cap; exclusions still apply. */
    static Optional<RecyclingValue> baseRecyclingValue(ItemStack stack) {
        if (stack.isEmpty() || stack.is(ModTags.NON_RECYCLABLE) || ImmersiveSmithingAPI.isExcluded(stack)
                || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)
                || OvergearedCompat.ownsEquipment(stack)
                || ModularGearCompat.isModularEquipment(stack)) return Optional.empty();
        SmithingData data = SmithingData.current();
        if (data.isRecyclingExcluded(stack.getItem())) return Optional.empty();
        RecyclingValue value = data.recycling(stack.getItem());
        if (value != null) return Optional.of(value);
        for (IRecyclingValueProvider provider : ImmersiveSmithingAPI.recyclingProviders()) {
            Optional<RecyclingValue> provided = provider.recyclingValue(stack);
            if (provided.isPresent()) return provided;
        }
        return Optional.empty();
    }

    /** Applies recycling efficiency and never returns more than the recognized value. */
    public static int recycledUnits(int fullUnits) {
        return recycledUnits(ItemStack.EMPTY, fullUnits);
    }

    /** Applies recycling efficiency and optional remaining-durability scaling without ever exceeding full value. */
    public static int recycledUnits(ItemStack stack, int fullUnits) {
        if (fullUnits <= 0) return 0;
        double efficiency = ServerConfig.get(ServerConfig.RECYCLING_EFFICIENCY);
        if (!stack.isEmpty() && stack.isDamageableItem() && stack.getMaxDamage() > 0
                && ServerConfig.get(ServerConfig.SCALE_RECYCLING_BY_DURABILITY)) {
            int max = stack.getMaxDamage();
            int remaining = Math.max(0, max - stack.getDamageValue());
            if (remaining <= 0) return 0;
            int recovered = (int) Math.floor((fullUnits * (double) remaining / max) * efficiency + 1e-9);
            return Math.max(0, Math.min(fullUnits, recovered));
        }
        return Math.max(0, Math.min(fullUnits, (int) Math.floor(fullUnits * efficiency + 1e-9)));
    }

    private MaterialResolver() {}
}
