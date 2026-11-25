package com.otectus.immersivesmithing.client.presentation.anim;

import com.otectus.immersivesmithing.work.presentation.SmithClip;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Optional;

/**
 * One player's Smithing layer: the current clip (mirrored inside its own container when a left arm acts, so a blend from
 * one arm's clip to the other's stays correct), fades between clips, and a bounded contact correction outermost. The clip
 * keys only the arms, the torso and (lightly) the head; legs and ordinary movement stay with the game. First person is
 * explicitly {@link FirstPersonMode#DISABLED}: this layer never draws a second pair of hands, the native first-person view
 * stays in charge there.
 *
 * <p>The correction turns the working arm(s) toward the station's actual contact point, by at most
 * {@value #MAX_YAW_DEGREES}° in yaw and a pitch for a station standing higher or lower than the smith, fading out as the
 * smith moves away. It is presentation only and never implies reach.</p>
 */
final class SmithLayer extends ModifierLayer<IAnimation> {
    static final float MAX_YAW_DEGREES = 25F;
    private static final float MAX_PITCH = 0.5F;

    private final WeakReference<AbstractClientPlayer> player;
    @Nullable
    private Vec3 target;
    @Nullable
    private SmithClip clip;
    private boolean mirrored;

    SmithLayer(AbstractClientPlayer player) {
        super(null);
        this.player = new WeakReference<>(player);
        addModifierLast(new AdjustmentModifier(this::correction));
    }

    void play(SmithClip clip, KeyframeAnimation animation, boolean mirrored, int startTick, int fadeIn, @Nullable Vec3 target) {
        KeyframeAnimationPlayer keyframes = new KeyframeAnimationPlayer(animation, startTick).setFirstPersonMode(FirstPersonMode.DISABLED);
        IAnimation next = new ModifierLayer<>(keyframes, new MirrorModifier(mirrored));
        this.clip = clip;
        this.mirrored = mirrored;
        this.target = target;
        if (fadeIn > 0) replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeIn, Ease.INOUTSINE), next, true);
        else setAnimation(next);
    }

    void stop(int fadeOut) {
        clip = null;
        target = null;
        replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeOut, Ease.INOUTSINE), null);
    }

    /** At once (death, a dimension change, logout): the clip and any blend in progress go; the correction stays idle. */
    void stopNow() {
        clip = null;
        target = null;
        while (size() > 1) removeModifier(size() - 1);
        setAnimation(null);
    }

    @Nullable
    SmithClip clip() {
        return clip;
    }

    private Optional<AdjustmentModifier.PartModifier> correction(String part) {
        AbstractClientPlayer smith = player.get();
        Vec3 at = target;
        SmithClip current = clip;
        if (smith == null || at == null || current == null) return Optional.empty();
        boolean right = part.equals("rightArm");
        if (!right && !part.equals("leftArm")) return Optional.empty();
        boolean acting = mirrored ? !right : right;
        if (!acting && !current.twoHanded) return Optional.empty();
        double dx = at.x - smith.getX(), dz = at.z - smith.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        // Blend out instead of stretching an arm across the room.
        float weight = (float) Mth.clamp((4.0 - horizontal) / 1.5, 0.0, 1.0);
        if (weight <= 0F) return Optional.empty();
        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float yaw = Mth.clamp(Mth.wrapDegrees(targetYaw - smith.yBodyRot), -MAX_YAW_DEGREES, MAX_YAW_DEGREES) * Mth.DEG_TO_RAD;
        // A station on the floor of the smith's feet is what the clips are authored for; higher raises the arm.
        double floor = Math.floor(at.y - 0.001) - smith.getY();
        float pitch = (float) Mth.clamp(-floor * 0.45, -MAX_PITCH, MAX_PITCH);
        return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch * weight, yaw * weight, 0F), Vec3f.ZERO));
    }
}
