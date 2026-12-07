package com.otectus.immersivesmithing.compat.modular;

import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
        CompoundTag tag = stack.getTag();
        if (ns.equals("silentgear")) {
            if (tag != null && tag.contains("SGear_Data")) return true;
            return stack.isDamageableItem() || EquipmentClassifier.isCandidate(stack)
                    || path.endsWith("_part") || path.endsWith("_blade") || path.endsWith("_head")
                    || path.endsWith("_rod") || path.endsWith("_tip") || path.endsWith("_coating")
                    || path.endsWith("_binding") || path.endsWith("_grip");
        }
        if (ns.equals("tetra")) {
            if (path.startsWith("modular_") || stack.isDamageableItem()) return true;
            if (tag != null) {
                for (String key : tag.getAllKeys()) {
                    if (key.startsWith("sword/") || key.startsWith("double/") || key.startsWith("single/")
                            || key.startsWith("shield/") || key.startsWith("bow/") || key.startsWith("crossbow/")) {
                        return true;
                    }
                }
            }
            return EquipmentClassifier.isCandidate(stack);
        }
        // Tinkers' Construct modular tools & plate/slime armor
        if (tag != null && (tag.contains("tic_materials") || tag.contains("tic_stats")
                || tag.contains("tic_persistent") || tag.contains("tic_modifiers"))) {
            return true;
        }
        return stack.isDamageableItem() || EquipmentClassifier.isCandidate(stack)
                || path.equals("pickaxe") || path.equals("sledge_hammer") || path.equals("vein_hammer")
                || path.equals("mattock") || path.equals("pickadze") || path.equals("excavator")
                || path.equals("hand_axe") || path.equals("broad_axe") || path.equals("kama")
                || path.equals("scythe") || path.equals("dagger") || path.equals("sword")
                || path.equals("cleaver") || path.equals("crossbow") || path.equals("longbow")
                || path.equals("fishing_rod") || path.equals("melting_pan") || path.equals("battlesign")
                || path.equals("war_pick") || path.equals("swasher")
                || path.startsWith("plate_") || path.startsWith("slime_") || path.startsWith("travelers_");
    }

    private ModularGearCompat() {}
}
