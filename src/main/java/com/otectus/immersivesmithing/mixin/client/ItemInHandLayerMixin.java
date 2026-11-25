package com.otectus.immersivesmithing.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivesmithing.client.presentation.ActorPoses;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * One pair of tongs on screen: while a station's rig draws the tongs holding the piece (the trough's quench, and the lift
 * out of it), the smith's own empty tongs are not drawn in that hand as well. Cosmetic only; never required.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true, require = 0, expect = 1)
    private void immersive_smithing$stationHoldsTool(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                                    PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (ActorPoses.stationHoldsTool(entity, stack, arm)) ci.cancel();
    }
}
