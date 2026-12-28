package com.otectus.immersivesmithing.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Bounded zero-dependency coexistence helper for Durability Rarity ({@code durabilityrarity}).
 *
 * <p>Durability Rarity assigns {@code rarity_class} and {@code rarity_max_durability} in root NBT to damageable items
 * that lack {@code rarity_class}, overriding {@link ItemStack#getMaxDamage()} (and adding a separate speed bonus on
 * {@code LEGENDARY}). Immersive Smithing keeps its Forge/Anvil quality scores independent (never rerolling or advancing
 * external rarity tiers on the grindstone) while preserving an item's existing {@code rarity_class} and rescaling
 * {@code rarity_max_durability} to the target item's base durability across structural upgrades.</p>
 */
public final class DurabilityRarityCompat {
    public static final String MOD_ID = "durabilityrarity";
    public static final String RARITY_CLASS_TAG = "rarity_class";
    public static final String RARITY_MAX_TAG = "rarity_max_durability";

    private static volatile boolean reflectionChecked;
    private static volatile Method getRarityMethod;
    private static volatile Method applyRarityMethod;

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public static boolean hasRarityTag(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(RARITY_CLASS_TAG, Tag.TAG_STRING) && !tag.getString(RARITY_CLASS_TAG).isEmpty();
    }

    /**
     * Preserves {@code base}'s external Durability Rarity tier onto {@code target} before proportional wear transfer,
     * recalculating {@code rarity_max_durability} for {@code target}'s base durability so upgrades neither lose their
     * rarity (which would trigger a random reroll on tick) nor carry the old tier's raw durability cap.
     */
    public static void preserveOnUpgrade(ItemStack base, ItemStack target) {
        CompoundTag source = base.getTag();
        if (source == null || !source.contains(RARITY_CLASS_TAG, Tag.TAG_STRING) || !target.isDamageableItem()) return;
        String rarityClass = source.getString(RARITY_CLASS_TAG);
        if (rarityClass.isEmpty()) return;
        CompoundTag dest = target.getOrCreateTag();
        if (dest.contains(RARITY_CLASS_TAG, Tag.TAG_STRING)) return;

        // Ensure target's nominal max durability is sampled before any rarity_max_durability override exists on it.
        dest.remove(RARITY_MAX_TAG);
        if (isLoaded() && applyViaModReflection(base, target)) {
            return;
        }

        int targetNominal = nominalMaxDamage(target);
        dest.putString(RARITY_CLASS_TAG, rarityClass);
        if (source.contains(RARITY_MAX_TAG, Tag.TAG_ANY_NUMERIC) && targetNominal > 0) {
            int sourceRarityMax = source.getInt(RARITY_MAX_TAG);
            int baseNominal = nominalMaxDamage(base);
            if (sourceRarityMax > 0 && baseNominal > 0) {
                int scaled = Math.max(1, (int) Math.round((double) sourceRarityMax * targetNominal / (double) baseNominal));
                dest.putInt(RARITY_MAX_TAG, scaled);
            }
        }
    }

    private static int nominalMaxDamage(ItemStack stack) {
        ItemStack clean = new ItemStack(stack.getItem());
        return clean.getMaxDamage();
    }

    private static boolean applyViaModReflection(ItemStack base, ItemStack target) {
        initReflection();
        Method getMethod = getRarityMethod;
        Method applyMethod = applyRarityMethod;
        if (getMethod == null || applyMethod == null) return false;
        try {
            Object opt = getMethod.invoke(null, base);
            if (opt instanceof Optional<?> rarityOpt && rarityOpt.isPresent()) {
                applyMethod.invoke(null, target, rarityOpt.get(), null);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fall back to deterministic ratio preservation below.
        }
        return false;
    }

    private static void initReflection() {
        if (reflectionChecked) return;
        synchronized (DurabilityRarityCompat.class) {
            if (reflectionChecked) return;
            try {
                Class<?> util = Class.forName("com.samxel.durabilityrarity.RarityUtil");
                Class<?> rarityEnum = Class.forName("com.samxel.durabilityrarity.RarityUtil$RarityClass");
                getRarityMethod = util.getMethod("getRarity", ItemStack.class);
                applyRarityMethod = util.getMethod("applyRarity", ItemStack.class, rarityEnum, Player.class);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                getRarityMethod = null;
                applyRarityMethod = null;
            } finally {
                reflectionChecked = true;
            }
        }
    }

    private DurabilityRarityCompat() {}
}
