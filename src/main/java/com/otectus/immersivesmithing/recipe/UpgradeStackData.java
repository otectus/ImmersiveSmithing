package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.compat.DurabilityRarityCompat;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.Objects;
import java.util.Set;

/** Structural upgrades transfer reviewed personal/equipment components; target defaults stay authoritative. */
public final class UpgradeStackData {
    public static void transfer(ItemStack base, ItemStack target) {
        if (base.isEmpty() || target.isEmpty()) return;

        copyIfAbsent(base, target, DataComponents.REPAIR_COST);
        copyIfAbsent(base, target, DataComponents.TRIM);
        copyIfAbsent(base, target, DataComponents.HIDE_ADDITIONAL_TOOLTIP);
        copyIfAbsent(base, target, DataComponents.HIDE_TOOLTIP);
        copyIfAbsent(base, target, DataComponents.CUSTOM_MODEL_DATA);
        copyIfAbsent(base, target, DataComponents.UNBREAKABLE);
        copyIfAbsent(base, target, DataComponents.CUSTOM_NAME);
        copyIfAbsent(base, target, DataComponents.LORE);
        copyIfAbsent(base, target, DataComponents.DYED_COLOR);
        // Heraldry uses vanilla banner components. Never transfer block inventories or arbitrary block-entity payloads.
        copyIfAbsent(base, target, DataComponents.BANNER_PATTERNS);
        copyIfAbsent(base, target, DataComponents.BASE_COLOR);

        CustomData baseCustom = base.get(DataComponents.CUSTOM_DATA);
        if (baseCustom != null) {
            CompoundTag raw = baseCustom.copyTag();
            CustomData existing = target.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag into = existing.copyTag();
            boolean changed = false;
            for (String key : java.util.List.of(
                    "ArmorDecoration",
                    "phantomInk", "AncientWill",
                    "AncientWill_ahrim", "AncientWill_dharok", "AncientWill_guthan",
                    "AncientWill_torag", "AncientWill_verac", "AncientWill_karil",
                    "ironsbotany_mana")) {
                if (raw.contains(key) && !into.contains(key)) {
                    into.put(key, raw.get(key).copy());
                    changed = true;
                }
            }
            if (changed) {
                target.set(DataComponents.CUSTOM_DATA, CustomData.of(into));
            }
        }

        ItemEnchantments baseEnchants = EnchantmentHelper.getEnchantmentsForCrafting(base);
        if (!baseEnchants.isEmpty()) {
            ItemEnchantments targetEnchants = EnchantmentHelper.getEnchantmentsForCrafting(target);
            ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(baseEnchants);
            for (var entry : targetEnchants.entrySet()) {
                merged.upgrade(entry.getKey(), entry.getIntValue());
            }
            EnchantmentHelper.setEnchantments(target, merged.toImmutable());
        }

        copyModComponents(base, target);
        DurabilityRarityCompat.preserveOnUpgrade(base, target);

        transferWear(base, target);

        // A structural upgrade receives new scores and maker at quenching, but cannot erase fractional wear.
        Double carry = base.get(ModDataComponents.DURABILITY_CARRY.get());
        if (carry != null && Double.isFinite(carry) && carry >= 0 && carry < 1) {
            target.set(ModDataComponents.DURABILITY_CARRY.get(), carry);
        }
    }

    private static final Set<ResourceLocation> TRANSFERRED_MOD_COMPONENTS = Set.of(
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spell_container"),
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "upgrade_data"),
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "affinity_data"),
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "casting_implement"),
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "multihand_weapon"),
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "clothing_variant"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "affixes"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "rarity"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "affix_name"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "sockets"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "socketed_gems"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "durability_bonus"));

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void copyModComponents(ItemStack base, ItemStack target) {
        for (ResourceLocation id : TRANSFERRED_MOD_COMPONENTS) {
            DataComponentType type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
            if (type == null) continue;
            Object val = base.get(type);
            if (val == null) continue;
            Object baseDefault = base.getItem().components().get(type);
            Object targetVal = target.get(type);
            Object targetDefault = target.getItem().components().get(type);
            boolean baseCustomized = !Objects.equals(val, baseDefault);
            boolean targetIsDefaultOrAbsent = targetVal == null || Objects.equals(targetVal, targetDefault);
            if (targetVal == null || (baseCustomized && targetIsDefaultOrAbsent)) {
                target.set(type, val);
            }
        }
    }

    private static <T> void copyIfAbsent(ItemStack base, ItemStack target, DataComponentType<T> type) {
        T val = base.get(type);
        if (val != null && !target.has(type)) {
            target.set(type, val);
        }
    }

    /** Equal durability keeps exact damage. Otherwise round wear upward; a reverse conversion cannot repair the piece. */
    public static void transferWear(ItemStack source, ItemStack target) {
        if (!source.isDamageableItem() || !target.isDamageableItem()) return;
        long damage = Math.max(0, source.getDamageValue());
        if (source.getMaxDamage() != target.getMaxDamage()) {
            damage = (damage * target.getMaxDamage() + source.getMaxDamage() - 1L) / source.getMaxDamage();
        }
        target.setDamageValue(Math.max(target.getDamageValue(), (int) Math.min(target.getMaxDamage(), damage)));
    }

    private UpgradeStackData() {}
}
