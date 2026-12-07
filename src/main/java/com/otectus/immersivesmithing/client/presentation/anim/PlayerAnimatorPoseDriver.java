package com.otectus.immersivesmithing.client.presentation.anim;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.presentation.SmithPoseDriver;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * The smith's body on playerAnimator (Forge 1.20.1, {@code 1.0.2-rc1+1.20}): the only class, with {@link SmithLayer},
 * that touches the library. One {@link SmithLayer} is created for every client player as it is constructed, local and
 * remote, through the library's per-player factory (never also through its registration event), stored as the player's
 * associated animation {@link #LAYER} and reused for every action; nothing is added per blow.
 *
 * <p>Priority {@value #PRIORITY}: above weapon idle poses (Better Combat's layers 1-4) and the library's example emote
 * layer (1000), below Better Combat's attack layer (2000), so a real attack takes the arms at once. Only this layer is ever
 * changed; other mods' layers are never touched. Clips come from {@code assets/<namespace>/player_animation/}; a missing
 * clip is reported once and the pose falls back to none, never to a stretched arm.</p>
 */
public final class PlayerAnimatorPoseDriver implements SmithPoseDriver {
    public static final ResourceLocation LAYER = ImmersiveSmithing.id("work");
    public static final int PRIORITY = 1200;
    private static boolean registered;
    private static boolean failed;
    private static final Set<ResourceLocation> MISSING = new HashSet<>();

    /** Registers the per-player layer factory once, during client setup. */
    public static void register() {
        if (registered) return;
        registered = true;
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, PRIORITY, player -> new SmithLayer(player));
    }

    @Override
    public boolean available() {
        return registered && !failed;
    }

    @Nullable
    static SmithLayer layer(AbstractClientPlayer player) {
        if (failed) return null;
        try {
            IAnimation animation = PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER);
            return animation instanceof SmithLayer layer ? layer : null;
        } catch (IllegalArgumentException | LinkageError e) {
            // The library's mixins did not apply: no body animation at all, the vanilla swing remains.
            failed = true;
            ImmersiveSmithing.LOGGER.error("playerAnimator is not working for {}; smith body animations are off", player.getName().getString(), e);
            return null;
        }
    }

    @Override
    public void play(AbstractClientPlayer player, SmithClip clip, HumanoidArm arm, float offset, int fadeIn, boolean reduced, @Nullable Vec3 target) {
        SmithLayer layer = layer(player);
        if (layer == null) return;
        KeyframeAnimation animation = clip(clip, reduced);
        if (animation == null) {
            layer.stopNow();
            return;
        }
        boolean mirrored = !clip.twoHanded && arm == HumanoidArm.LEFT;
        layer.play(clip, animation, mirrored, Math.max(0, Math.round(offset)), fadeIn, target);
    }

    @Override
    public void stop(AbstractClientPlayer player, int fadeOut) {
        SmithLayer layer = layer(player);
        if (layer == null) return;
        if (fadeOut <= 0) layer.stopNow();
        else layer.stop(fadeOut);
    }

    @Override
    public boolean owns(LivingEntity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) return false;
        SmithLayer layer = layer(player);
        return layer != null && layer.isActive();
    }

    @Override
    public void reload() {
        MISSING.clear();
    }

    /** Sampled at the scene's time ({@code KeyframeAnimationPlayer} started at the clip's elapsed tick), so pause and seek show the right frame. */
    @Override
    public void sample(HumanoidModel<?> model, SmithClip playing, boolean mirror, double elapsed, boolean reduced) {
        KeyframeAnimation animation = clip(playing, reduced);
        if (animation == null) return;
        int tick = (int) Math.floor(Math.max(0, elapsed));
        if (playing.loop && playing.length > 0) tick %= playing.length;
        float delta = (float) (Math.max(0, elapsed) - Math.floor(Math.max(0, elapsed)));
        KeyframeAnimationPlayer keyframes = new KeyframeAnimationPlayer(animation, tick);
        IAnimation layer = mirror ? new ModifierLayer<>(keyframes, new MirrorModifier(true)) : keyframes;
        if (!layer.isActive()) return;
        layer.setupAnim(delta);
        AnimationApplier applier = new AnimationApplier(layer);
        applier.setTickDelta(delta);
        applier.updatePart("head", model.head);
        applier.updatePart("torso", model.body);
        applier.updatePart("rightArm", model.rightArm);
        applier.updatePart("leftArm", model.leftArm);
    }

    /** The clip's asset (the reduced variant when asked, the full clip if a pack removed the reduced one). */
    @Nullable
    static KeyframeAnimation clip(SmithClip clip, boolean reduced) {
        KeyframeAnimation animation = PlayerAnimationRegistry.getAnimation(clip.id(reduced)) instanceof KeyframeAnimation kf ? kf : null;
        if (animation == null && reduced) {
            animation = PlayerAnimationRegistry.getAnimation(clip.id(false)) instanceof KeyframeAnimation kf ? kf : null;
        }
        if (animation == null && MISSING.add(clip.id(false))) {
            ImmersiveSmithing.LOGGER.error("Smith body clip {} is missing (assets/immersive_smithing/player_animation/{}.json)",
                    clip.id(false), clip.assetName());
        }
        return animation;
    }

    /** For the asset checks of the client pack test: whether every clip and reduced variant is loaded. */
    public static Set<ResourceLocation> missingClips() {
        Set<ResourceLocation> missing = new HashSet<>();
        for (SmithClip clip : SmithClip.values()) {
            if (PlayerAnimationRegistry.getAnimation(clip.id(false)) == null) missing.add(clip.id(false));
            if (PlayerAnimationRegistry.getAnimation(clip.id(true)) == null) missing.add(clip.id(true));
        }
        return missing;
    }
}
