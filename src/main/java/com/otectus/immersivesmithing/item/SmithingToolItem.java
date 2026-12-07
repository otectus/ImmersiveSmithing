package com.otectus.immersivesmithing.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Shared behaviour of tongs and hammers: tiered, configurable durability, repairable with the tier material. Both are
 * GeckoLib items for their 3D presentation (client.presentation.geo): one idle controller, no id written into a stack,
 * no synced animation; the tools move only with the smith and the work rig.
 */
public abstract class SmithingToolItem extends Item implements GeoItem {
    private final SmithingTier tier;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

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
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "presentation", 0, state -> PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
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
