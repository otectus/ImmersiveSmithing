package com.otectus.immersivesmithing.compat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/**
 * Bounded zero-dependency coexistence helper for Durability Rarity ({@code durabilityrarity}) custom data tags
 * on NeoForge {@code 1.21.1} ({@link DataComponents#CUSTOM_DATA}).
 */
public final class DurabilityRarityCompat {
    public static final String MOD_ID = "durabilityrarity";
    public static final String RARITY_CLASS_TAG = "rarity_class";
    public static final String RARITY_MAX_TAG = "rarity_max_durability";

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public static boolean hasRarityTag(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null || custom.isEmpty()) return false;
        CompoundTag tag = custom.copyTag();
        return tag.contains(RARITY_CLASS_TAG, Tag.TAG_STRING) && !tag.getString(RARITY_CLASS_TAG).isEmpty();
    }

    public static void preserveOnUpgrade(ItemStack base, ItemStack target) {
        CustomData baseCustom = base.get(DataComponents.CUSTOM_DATA);
        if (baseCustom == null || baseCustom.isEmpty() || !target.isDamageableItem()) return;
        CompoundTag source = baseCustom.copyTag();
        if (!source.contains(RARITY_CLASS_TAG, Tag.TAG_STRING)) return;
        String rarityClass = source.getString(RARITY_CLASS_TAG);
        if (rarityClass.isEmpty()) return;

        CustomData existing = target.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag dest = existing.copyTag();
        if (dest.contains(RARITY_CLASS_TAG, Tag.TAG_STRING)) return;

        dest.remove(RARITY_MAX_TAG);
        int targetNominal = new ItemStack(target.getItem()).getMaxDamage();
        dest.putString(RARITY_CLASS_TAG, rarityClass);
        if (source.contains(RARITY_MAX_TAG, Tag.TAG_ANY_NUMERIC) && targetNominal > 0) {
            int sourceRarityMax = source.getInt(RARITY_MAX_TAG);
            int baseNominal = new ItemStack(base.getItem()).getMaxDamage();
            if (sourceRarityMax > 0 && baseNominal > 0) {
                int scaled = Math.max(1, (int) Math.round((double) sourceRarityMax * targetNominal / (double) baseNominal));
                dest.putInt(RARITY_MAX_TAG, scaled);
            }
        }
        target.set(DataComponents.CUSTOM_DATA, CustomData.of(dest));
    }

    private DurabilityRarityCompat() {}
}
