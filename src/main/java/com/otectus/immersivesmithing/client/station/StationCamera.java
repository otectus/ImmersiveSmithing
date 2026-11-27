package com.otectus.immersivesmithing.client.station;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The camera of the work view for {@code mixin.client.CameraMixin}, which places it each frame. */
public final class StationCamera {
    /** Where the camera stands and where it looks. */
    public record Pose(Vec3 position, float yaw, float pitch) {}

    /** The work view's camera for this frame, or null for the player's own. Each call also tells the view that the hook works. */
    @Nullable
    public static Pose pose(float partialTick) {
        WorkView.hookAlive();
        WorkView.Pose pose = WorkView.cameraPose(partialTick);
        return pose == null ? null : new Pose(pose.position(), pose.yaw(), pose.pitch());
    }

    private StationCamera() {}
}
