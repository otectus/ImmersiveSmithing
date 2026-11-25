package com.otectus.immersivesmithing.mixin.client;

import com.otectus.immersivesmithing.client.TongsClientExtensions;
import com.otectus.immersivesmithing.client.HammerClientExtensions;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    /**
     * Replaces the third-person swing with a stab while the swinging hand holds tongs, and with a hammer stroke for a
     * hammer. Cosmetic: never required. Where Smithing's body layer (playerAnimator) owns the smith's arms, it shows the
     * accepted action itself, so this fallback stays out and never adds a second torso turn or swing.
     */
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true, require = 0, expect = 1)
    private void immersive_smithing$tongsStab(LivingEntity entity, float ageInTicks, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (com.otectus.immersivesmithing.client.presentation.ActorPoses.owns(entity)) return;
        if (TongsClientExtensions.isStabbing(entity, model.attackTime)) {
            TongsClientExtensions.applyStab(model, entity, model.attackTime);
            ci.cancel();
        } else if (HammerClientExtensions.isHammering(entity, model.attackTime)) {
            HammerClientExtensions.applyStrike(model, entity, model.attackTime);
            ci.cancel();
        }
    }
}
