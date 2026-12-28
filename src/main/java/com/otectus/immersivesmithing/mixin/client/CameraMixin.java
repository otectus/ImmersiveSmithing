package com.otectus.immersivesmithing.mixin.client;

import com.otectus.immersivesmithing.client.station.FocusCoordinatorBridge;
import com.otectus.immersivesmithing.client.station.StationCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Places the camera for a station's work view after vanilla (and any camera mod before it) has set it up. Presentation only:
 * the player entity, its collision and every server check are untouched. Optional ({@code require = 0}): where a camera mod
 * keeps it from applying, the view notices within a few frames, and until the world is left stations are worked as in World
 * view.
 */
@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"), require = 0)
    private void immersive_smithing$workView(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (FocusCoordinatorBridge.hasOtherOwner("immersive_smithing")) return;
        StationCamera.Pose pose = StationCamera.pose(partialTick);
        if (pose == null) return;
        setRotation(pose.yaw(), pose.pitch());
        setPosition(pose.position());
    }
}
