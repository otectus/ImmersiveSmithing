package com.otectus.immersivesmithing.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Shared behaviour of tongs and hammers: tiered, configurable durability, repairable with the tier material. Both are
 * GeckoLib items for their 3D presentation (client.presentation.geo): one idle controller, no id written into a stack,
 * no synced animation; the tools move only with the smith and the work rig.
 */
public abstract class SmithingToolItem extends Item implements software.bernie.geckolib.animatable.GeoItem {
    private final SmithingTier tier;
    private final software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache geoCache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    protected SmithingToolItem(SmithingTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public SmithingTier tier() {
        return tier;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return Math.max(1, tier.durability());
    }

    @Override
    public int getEnchantmentValue() {
        return tier.enchantability();
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return tier.repairIngredient().test(repair) || super.isValidRepairItem(stack, repair);
    }

    @Override
    public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new software.bernie.geckolib.core.animation.AnimationController<>(this, "presentation", 0,
                state -> software.bernie.geckolib.core.object.PlayState.STOP));
    }

    @Override
    public software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /**
     * Damages the tool by one without ever breaking it. Used while the tool still holds a workpiece, so wear
     * can never destroy one.
     */
    public static void wearWithoutBreaking(ItemStack stack) {
        if (!stack.isDamageableItem()) return;
        if (stack.getDamageValue() + 1 < stack.getMaxDamage()) {
            stack.setDamageValue(stack.getDamageValue() + 1);
        }
    }
}
