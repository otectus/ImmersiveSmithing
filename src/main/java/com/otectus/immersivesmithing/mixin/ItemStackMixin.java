package com.otectus.immersivesmithing.mixin;

import com.otectus.immersivesmithing.quality.QualityHooks;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ItemStack.class, priority = 1500)
public abstract class ItemStackMixin {

    /** Scales incoming durability damage for smith-forged stacks before Unbreaking is applied. */
    @ModifyVariable(
            method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I",
                    shift = At.Shift.BEFORE),
            argsOnly = true, ordinal = 0)
    private int immersive_smithing$scaleDurabilityDamage(int amount) {
        return QualityHooks.adjustDamage((ItemStack) (Object) this, amount);
    }
}
