package com.otectus.immersivesmithing.minigame;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.IEquipmentClassifier;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.registry.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.ItemAbilities;

/** Decides which equipment is smithable and which anvil pattern family an item uses. */
public final class EquipmentClassifier {
    public static final ResourceLocation SWORD = ImmersiveSmithing.id("sword");
    public static final ResourceLocation AXE = ImmersiveSmithing.id("axe");
    public static final ResourceLocation PICKAXE = ImmersiveSmithing.id("pickaxe");
    public static final ResourceLocation SHOVEL = ImmersiveSmithing.id("shovel");
    public static final ResourceLocation HOE = ImmersiveSmithing.id("hoe");
    public static final ResourceLocation GENERIC_TOOL = ImmersiveSmithing.id("generic_tool");
    public static final ResourceLocation HELMET = ImmersiveSmithing.id("helmet");
    public static final ResourceLocation CHESTPLATE = ImmersiveSmithing.id("chestplate");
    public static final ResourceLocation LEGGINGS = ImmersiveSmithing.id("leggings");
    public static final ResourceLocation BOOTS = ImmersiveSmithing.id("boots");
    public static final ResourceLocation SHIELD = ImmersiveSmithing.id("shield");
    public static final ResourceLocation GENERIC_WEAPON = ImmersiveSmithing.id("generic_weapon");
    public static final ResourceLocation GENERIC_ARMOR = ImmersiveSmithing.id("generic_armor");
    public static final ResourceLocation GENERIC_EQUIPMENT = ImmersiveSmithing.id("generic_equipment");

    /** Closest anvil pattern family for an item. Integrations and pattern category tags take precedence. */
    public static ResourceLocation classify(ItemStack stack) {
        for (IEquipmentClassifier classifier : ImmersiveSmithingAPI.classifiers()) {
            try {
                ResourceLocation id = classifier.classify(stack);
                if (id != null) return id;
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.debug("Equipment classifier failed for {}: {}", stack, e.toString());
            }
        }
        ResourceLocation byCategory = PatternRegistry.anvilPatternForCategories(stack);
        if (byCategory != null) return byCategory;

        Item item = stack.getItem();
        if (item instanceof SwordItem || stack.is(ItemTags.SWORDS)) return SWORD;
        if (item instanceof PickaxeItem || stack.is(ItemTags.PICKAXES)) return PICKAXE;
        if (item instanceof AxeItem || stack.is(ItemTags.AXES)) return AXE;
        if (item instanceof ShovelItem || stack.is(ItemTags.SHOVELS)) return SHOVEL;
        if (item instanceof HoeItem || stack.is(ItemTags.HOES)) return HOE;
        EquipmentSlot armorSlot = armorSlot(stack);
        if (armorSlot != null) {
            return switch (armorSlot) {
                case HEAD -> HELMET;
                case CHEST -> CHESTPLATE;
                case LEGS -> LEGGINGS;
                case FEET -> BOOTS;
                default -> GENERIC_ARMOR;
            };
        }
        if (isShield(stack)) return SHIELD;
        if (stack.canPerformAction(ItemAbilities.SWORD_DIG)) return SWORD;
        if (stack.canPerformAction(ItemAbilities.PICKAXE_DIG)) return PICKAXE;
        if (stack.canPerformAction(ItemAbilities.AXE_DIG)) return AXE;
        if (stack.canPerformAction(ItemAbilities.SHOVEL_DIG)) return SHOVEL;
        if (stack.canPerformAction(ItemAbilities.HOE_DIG)) return HOE;
        if (item instanceof DiggerItem || item instanceof ShearsItem || stack.is(Tags.Items.TOOLS)) return GENERIC_TOOL;
        if (item instanceof TieredItem || hasAttackDamage(stack)) return GENERIC_WEAPON;
        if (stack.is(Tags.Items.ARMORS)) return GENERIC_ARMOR;
        return GENERIC_EQUIPMENT;
    }

    /**
     * Whether an item may be considered by automatic detection at all. Recipe analysis still has to find a
     * single metal family before anything is generated.
     */
    public static boolean isCandidate(ItemStack stack) {
        if (stack.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack)) return false;
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return false;
        if (stack.is(ModTags.SMITHABLE_EQUIPMENT) || stack.is(ModTags.SMITHABLE_SHIELDS)) return true;
        Item item = stack.getItem();
        if (stack.getMaxStackSize() != 1 || !stack.isDamageableItem()) return false;
        if (item instanceof ProjectileWeaponItem || item instanceof FishingRodItem || item instanceof TridentItem) return false;
        if (stack.is(Tags.Items.TOOLS_BOW) || stack.is(Tags.Items.TOOLS_CROSSBOW)
                || stack.is(Tags.Items.TOOLS_FISHING_ROD) || stack.getItem() instanceof TridentItem
                || stack.is(Tags.Items.TOOLS_IGNITER) || stack.is(Tags.Items.TOOLS_BRUSH)) return false;
        if (isShield(stack)) return !stack.is(ModTags.NON_SMITHABLE_SHIELDS);
        return item instanceof TieredItem
                || item instanceof DiggerItem
                || item instanceof ShearsItem
                || armorSlot(stack) != null
                || stack.is(Tags.Items.TOOLS)
                || stack.is(Tags.Items.ARMORS)
                || stack.is(Tags.Items.MELEE_WEAPON_TOOLS)
                || stack.is(Tags.Items.MINING_TOOL_TOOLS)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SWORD_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.AXE_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHOVEL_DIG);
    }

    /** {@link #whyNotCandidate} for items that are no equipment at all (they stack or never wear): not worth a report line. */
    public static final String NOT_EQUIPMENT = "not equipment: it stacks or does not wear";

    /** Why automatic detection does not consider an item, or null when it does ({@link #isCandidate}). */
    @org.jetbrains.annotations.Nullable
    public static String whyNotCandidate(ItemStack stack) {
        if (isCandidate(stack)) return null;
        if (stack.isEmpty()) return NOT_EQUIPMENT;
        if (ImmersiveSmithingAPI.isExcluded(stack)) return "excluded from smithing by another mod (API exclusion)";
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return "tagged #" + ModTags.NON_SMITHABLE_EQUIPMENT.location();
        Item item = stack.getItem();
        if (stack.getMaxStackSize() != 1 || !stack.isDamageableItem()) return NOT_EQUIPMENT;
        if (item instanceof ProjectileWeaponItem || item instanceof FishingRodItem || item instanceof TridentItem
                || stack.is(Tags.Items.TOOLS_BOW) || stack.is(Tags.Items.TOOLS_CROSSBOW)
                || stack.is(Tags.Items.TOOLS_FISHING_ROD) || stack.is(Tags.Items.TOOLS_IGNITER)
                || stack.is(Tags.Items.TOOLS_BRUSH)) {
            return "bows, crossbows, fishing rods, tridents, lighters and brushes are forged only when tagged #" + ModTags.SMITHABLE_EQUIPMENT.location();
        }
        if (isShield(stack)) return "tagged #" + ModTags.NON_SMITHABLE_SHIELDS.location();
        return "not recognised as a weapon, tool, armour piece or shield (tag it #" + ModTags.SMITHABLE_EQUIPMENT.location() + ")";
    }

    /** The datapack switch behind {@link #whyNotCandidate}, for the report's selectors; null when no tag or exclusion decided. */
    @org.jetbrains.annotations.Nullable
    public static String candidacySelector(ItemStack stack) {
        if (stack.isEmpty() || isCandidate(stack)) return null;
        if (ImmersiveSmithingAPI.isExcluded(stack)) return "API exclusion";
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return "#" + ModTags.NON_SMITHABLE_EQUIPMENT.location();
        if (isShield(stack) && stack.is(ModTags.NON_SMITHABLE_SHIELDS)) return "#" + ModTags.NON_SMITHABLE_SHIELDS.location();
        return null;
    }

    /**
     * Shields, including anything that blocks like one. A weapon that can also block (Epic Knights' swords) stays a
     * weapon: it deals attack damage of its own, so quality scales that damage.
     */
    public static boolean isShield(ItemStack stack) {
        var role = com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.role(stack);
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.WEAPON) return false;
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.SHIELD) return true;
        if (stack.getItem() instanceof ShieldItem || stack.is(Tags.Items.TOOLS_SHIELD) || stack.is(ModTags.SMITHABLE_SHIELDS)) return true;
        return stack.canPerformAction(ItemAbilities.SHIELD_BLOCK) && !hasOwnAttackDamage(stack);
    }

    /** Main-hand attack damage the item itself grants. Read without firing ItemAttributeModifierEvent (safe inside it). */
    public static boolean hasOwnAttackDamage(ItemStack stack) {
        try {
            boolean[] found = {false};
            ItemAttributeModifiers component = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            component.forEach(EquipmentSlot.MAINHAND, (attr, mod) -> {
                if (attr.equals(Attributes.ATTACK_DAMAGE) && mod.amount() > 0) found[0] = true;
            });
            if (found[0]) return true;
            stack.getItem().getDefaultAttributeModifiers(stack).forEach(EquipmentSlot.MAINHAND, (attr, mod) -> {
                if (attr.equals(Attributes.ATTACK_DAMAGE) && mod.amount() > 0) found[0] = true;
            });
            return found[0];
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static EquipmentSlot armorSlot(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) return armor.getEquipmentSlot();
        Equipable equipable = Equipable.get(stack);
        if (equipable != null && equipable.getEquipmentSlot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
            boolean[] hasArmor = {false};
            stack.forEachModifier(equipable.getEquipmentSlot(), (attr, mod) -> {
                if (attr.equals(Attributes.ARMOR)) hasArmor[0] = true;
            });
            if (hasArmor[0]) return equipable.getEquipmentSlot();
        }
        return null;
    }

    private static boolean hasAttackDamage(ItemStack stack) {
        boolean[] has = {false};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.equals(Attributes.ATTACK_DAMAGE)) has[0] = true;
        });
        return has[0];
    }

    private EquipmentClassifier() {}
}
