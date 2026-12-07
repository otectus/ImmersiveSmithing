package com.otectus.immersivesmithing.compat.mazusfurnaces;

import com.otectus.immersivesmithing.config.ServerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/**
 * Runtime rules for Mazu's Furnaces: raw-ore smelting veto, minimum bloomery fuel temperature (900 C), and bridge
 * deferral when Mazu's Furnaces / Overgeared Compatibility is installed.
 */
public final class MazusFurnacesCompat {
    public static final String MOD_ID = "mazusfurnaces";
    public static final String OVERGEARED_COMPAT_MOD_ID = "mazusfurnaces_overgeared_compat";
    public static final int MIN_FORGE_FUEL_TEMP = 900;

    private static final TagKey<Item> C_ORES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Item> C_RAW_MATERIALS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));

    public static boolean isLoaded() {
        return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    }

    public static boolean isActive() {
        return isLoaded() && ServerConfig.get(ServerConfig.MAZUS_FURNACES_INTEGRATION);
    }

    public static boolean hasOvergearedBridgeMod() {
        return ModList.get() != null && ModList.get().isLoaded(OVERGEARED_COMPAT_MOD_ID);
    }

    /** Prevents raw ore / ore blocks from bypassing bloomery smelting directly into the Smith's Forge reservoir. */
    public static boolean isRawOreBlocked(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return false;
        if (stack.is(C_ORES) || stack.is(C_RAW_MATERIALS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.startsWith("raw_") || path.endsWith("_ore");
    }

    /** Enforces Mazu's bloomery/iron-furnace fuel floor so pit-kiln biomass (< 900 C) cannot melt forge metal. */
    public static boolean isForgeFuelAllowed(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return true;
        if (stack.is(Items.LAVA_BUCKET)) return true;
        return MazusKilnAdapter.isFuelHotEnough(stack, MIN_FORGE_FUEL_TEMP);
    }

    private MazusFurnacesCompat() {}
}
