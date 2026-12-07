package com.otectus.immersivesmithing.compat.modular;

import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * Keeps modular tool/armor systems (Silent Gear, Tetra, Tinkers' Construct) separated from Immersive Smithing
 * quality, grindstone refinement, loot grading, recipe auto-detection, and auto-recycling, while still letting their
 * refined metal ingots serve as smithing stock.
 */
public final class ModularGearCompat {
    private static final Set<String> MODULAR_NAMESPACES = Set.of("silentgear", "tetra", "tconstruct", "tinker");

    public static boolean isModularNamespace(String namespace) {
        return MODULAR_NAMESPACES.contains(namespace);
    }

    public static boolean isModularEquipment(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String ns = id.getNamespace();
        if (!MODULAR_NAMESPACES.contains(ns)) return false;
        String path = id.getPath();
        // Refined metal stock (ingots, nuggets, blocks, dust) stays usable as smithing material.
        if (path.endsWith("_ingot") || path.endsWith("_nugget") || path.endsWith("_block")
                || path.endsWith("_dust") || path.endsWith("_sheet") || path.endsWith("_wire")
                || path.equals("metal_scrap")) {
            return false;
        }
        for (DataComponentType<?> type : stack.getComponents().keySet()) {
            ResourceLocation key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if (key != null && MODULAR_NAMESPACES.contains(key.getNamespace())) {
                return true;
            }
        }
        if (ns.equals("silentgear")) {
            return stack.isDamageableItem() || EquipmentClassifier.isCandidate(stack)
                    || path.endsWith("_part") || path.endsWith("_blade") || path.endsWith("_head")
                    || path.endsWith("_rod") || path.endsWith("_tip") || path.endsWith("_coating")
                    || path.endsWith("_binding") || path.endsWith("_grip");
        }
        if (ns.equals("tetra")) {
            return path.startsWith("modular_") || stack.isDamageableItem() || EquipmentClassifier.isCandidate(stack);
        }
        return stack.isDamageableItem() || EquipmentClassifier.isCandidate(stack)
                || path.startsWith("plate_") || path.startsWith("slime_") || path.startsWith("travelers_");
    }

    private ModularGearCompat() {}
}
