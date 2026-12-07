package com.otectus.immersivesmithing.quality;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.IShieldSmithingHandler;
import com.otectus.immersivesmithing.api.ISmithingEfficacyHandler;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Applies quality to arbitrary items without replacing their definitions: attribute differences are added
 * next to the item's own modifiers, mining speed is multiplied from the computed baseline, and durability is
 * converted per damage event (see {@link #adjustDamage}).
 */
@EventBusSubscriber(modid = ImmersiveSmithing.MOD_ID)
public final class QualityHooks {

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack)
                || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.ownsEquipment(stack)) {
            return;
        }
        QualityData quality = data.get();
        double efficacy = QualityCalculator.efficacyMultiplier(quality);
        if (Math.abs(efficacy - 1.0) < 1.0E-6) return;

        try {
            for (ISmithingEfficacyHandler handler : ImmersiveSmithingAPI.efficacyHandlers()) {
                if (handler.handles(stack)) {
                    handler.modifyAttributes(event, quality, efficacy);
                    return;
                }
            }
            if (isShield(stack)) {
                for (IShieldSmithingHandler handler : ImmersiveSmithingAPI.shieldHandlers()) {
                    if (handler.handles(stack)) {
                        handler.applyShieldEfficacy(event, quality, efficacy);
                        return;
                    }
                }
                return; // shields are efficacy-neutral unless a handler says otherwise
            }

            List<ItemAttributeModifiers.Entry> entries = List.copyOf(event.getModifiers());

            Map<EquipmentSlotGroup, Double> armorBySlot = new LinkedHashMap<>();
            Map<EquipmentSlotGroup, Double> toughnessBySlot = new LinkedHashMap<>();
            double mainhandDamage = 0;

            for (ItemAttributeModifiers.Entry entry : entries) {
                if (entry.modifier().operation() != AttributeModifier.Operation.ADD_VALUE) continue;
                Holder<Attribute> attr = entry.attribute();
                double amount = entry.modifier().amount();
                if (attr.is(Attributes.ARMOR)) {
                    armorBySlot.merge(entry.slot(), amount, Double::sum);
                } else if (attr.is(Attributes.ARMOR_TOUGHNESS)) {
                    toughnessBySlot.merge(entry.slot(), amount, Double::sum);
                } else if (attr.is(Attributes.ATTACK_DAMAGE) && entry.slot().test(EquipmentSlot.MAINHAND)) {
                    mainhandDamage += amount;
                }
            }

            for (Map.Entry<EquipmentSlotGroup, Double> e : armorBySlot.entrySet()) {
                double armor = e.getValue();
                if (armor <= 0) continue;
                EquipmentSlotGroup slot = e.getKey();
                event.addModifier(Attributes.ARMOR, new AttributeModifier(
                        modifierId("armor", slot), armor * (efficacy - 1.0), AttributeModifier.Operation.ADD_VALUE), slot);
                double toughness = toughnessBySlot.getOrDefault(slot, 0.0);
                if (toughness > 0 && ServerConfig.get(ServerConfig.SCALE_ARMOR_TOUGHNESS)) {
                    event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(
                            modifierId("armor_toughness", slot), toughness * (efficacy - 1.0), AttributeModifier.Operation.ADD_VALUE), slot);
                }
            }

            if (mainhandDamage > 0) {
                double multiplier = isMiningTool(stack) ? QualityCalculator.toolAttackMultiplier(efficacy) : efficacy;
                // Scale the full displayed damage (the player's base 1.0 plus the item's bonus).
                double delta = (mainhandDamage + 1.0) * (multiplier - 1.0);
                event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                        modifierId("attack_damage", EquipmentSlotGroup.MAINHAND), delta, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
            }
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.debug("Could not apply smithing efficacy to {}: {}", stack, e.toString());
        }
    }

    private static ResourceLocation modifierId(String attribute, EquipmentSlotGroup slot) {
        return ImmersiveSmithing.id(attribute + "_" + slot.getSerializedName());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack stack = event.getEntity().getMainHandItem();
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack)
                || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.ownsEquipment(stack)) {
            return;
        }
        double efficacy = QualityCalculator.efficacyMultiplier(data.get());
        try {
            for (ISmithingEfficacyHandler handler : ImmersiveSmithingAPI.efficacyHandlers()) {
                if (handler.handles(stack)) {
                    event.setNewSpeed(handler.modifyBreakSpeed(stack, event.getState(), event.getNewSpeed(), efficacy));
                    return;
                }
            }
            if (stack.getDestroySpeed(event.getState()) > 1.0F) {
                event.setNewSpeed((float) (event.getNewSpeed() * efficacy));
            }
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.debug("Could not apply smithing mining speed to {}: {}", stack, e.toString());
        }
    }

    /**
     * Durability conversion: rather than changing an item's maximum durability (which arbitrary modded items
     * may read directly), each incoming damage point is scaled by 1 / multiplier. The fractional remainder is
     * kept in {@link ModDataComponents#DURABILITY_CARRY} so the conversion is deterministic. Unbreaking and Mending
     * run unchanged on top of this. Called from {@code ItemStackMixin} inside {@code ItemStack#hurtAndBreak}.
     */
    public static int adjustDamage(ItemStack stack, int amount) {
        if (amount <= 0) return amount;
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack)
                || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.ownsEquipment(stack)) {
            return amount;
        }
        double multiplier = Math.max(0.01, QualityCalculator.durabilityMultiplier(data.get()));
        if (Math.abs(multiplier - 1.0) < 1.0E-6) return amount;
        double carry = stack.getOrDefault(ModDataComponents.DURABILITY_CARRY.get(), 0.0) + amount / multiplier;
        int applied = (int) Math.floor(carry);
        stack.set(ModDataComponents.DURABILITY_CARRY.get(), carry - applied);
        return applied;
    }

    public static boolean isMiningTool(ItemStack stack) {
        return stack.getItem() instanceof DiggerItem
                || stack.canPerformAction(ItemAbilities.PICKAXE_DIG)
                || stack.canPerformAction(ItemAbilities.AXE_DIG)
                || stack.canPerformAction(ItemAbilities.SHOVEL_DIG)
                || stack.canPerformAction(ItemAbilities.HOE_DIG);
    }

    /** Shields stay efficacy-neutral; a weapon that can also block is still a weapon (see EquipmentClassifier). */
    public static boolean isShield(ItemStack stack) {
        return com.otectus.immersivesmithing.minigame.EquipmentClassifier.isShield(stack);
    }

    private QualityHooks() {}
}
