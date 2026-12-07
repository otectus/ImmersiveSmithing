package com.otectus.immersivesmithing.mixin;

import com.otectus.immersivesmithing.quality.ProjectileEfficacy;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

@Mixin(ProjectileWeaponItem.class)
public abstract class ProjectileWeaponShotMixin {
    @Redirect(method = "shoot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean immersive_smithing$snapshot(ServerLevel receiver, Entity projectile,
                                               ServerLevel level, LivingEntity shooter, InteractionHand hand, ItemStack weapon,
                                               List<ItemStack> projectileItems, float velocity, float inaccuracy, boolean isCrit,
                                               @Nullable LivingEntity target) {
        ProjectileEfficacy.snapshot(projectile, weapon);
        return receiver.addFreshEntity(projectile);
    }
}
