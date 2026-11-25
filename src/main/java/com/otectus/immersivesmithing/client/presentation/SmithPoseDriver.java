package com.otectus.immersivesmithing.client.presentation;

import com.otectus.immersivesmithing.work.presentation.SmithClip;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The backend that moves a smith's visible body. Smithing decides <i>what</i> a smith is doing (a {@link SmithClip}, the
 * arm it uses, where the contact is); the driver decides how a body animation library shows it. Isolated so a later port
 * can change animation backends without touching the presentation rules. Every method is client-side and cosmetic.
 */
public interface SmithPoseDriver {

    /** Whether the backend is installed and working. */
    boolean available();

    /**
     * Plays a clip on the player's Smithing layer, mirrored when the acting arm is the left one, starting {@code offset}
     * ticks into it (a late observer, a catch-up), blending in over {@code fadeIn} ticks from whatever the layer showed.
     * {@code target} is the world point the hands work at (null: none), for a bounded contact correction.
     */
    void play(AbstractClientPlayer player, SmithClip clip, HumanoidArm arm, float offset, int fadeIn, boolean reduced, @Nullable Vec3 target);

    /** Ends the player's Smithing pose over {@code fadeOut} ticks (0 = at once). Only Smithing's own layer is touched. */
    void stop(AbstractClientPlayer player, int fadeOut);

    /** Whether Smithing's layer currently owns this entity's arms (so other Smithing pose code must not move them). */
    boolean owns(LivingEntity entity);

    /** After a resource reload: clips are fetched again; layers playing a stale clip end at once. */
    void reload();

    /**
     * Poses a bare model (no player behind it, nothing registered) at {@code elapsed} ticks into a clip: the demonstrating
     * smith of the tutorials. Head, body and arms only; the model is left as it is when the backend or the clip is missing.
     */
    void sample(HumanoidModel<?> model, SmithClip clip, boolean mirrored, double elapsed, boolean reduced);

    /** A no-op backend, used when the library is missing or its mixins failed. */
    SmithPoseDriver NONE = new SmithPoseDriver() {
        @Override public boolean available() { return false; }
        @Override public void play(AbstractClientPlayer p, SmithClip c, HumanoidArm a, float o, int f, boolean r, @Nullable Vec3 t) {}
        @Override public void stop(AbstractClientPlayer p, int f) {}
        @Override public boolean owns(LivingEntity e) { return false; }
        @Override public void reload() {}
        @Override public void sample(HumanoidModel<?> m, SmithClip c, boolean mi, double e, boolean r) {}
    };
}
