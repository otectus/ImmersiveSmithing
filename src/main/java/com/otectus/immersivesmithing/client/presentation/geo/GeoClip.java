package com.otectus.immersivesmithing.client.presentation.geo;

import software.bernie.geckolib.loading.math.MathValue;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.loading.object.BakedAnimations;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Evaluates an authored GeckoLib clip at an explicit time and writes it onto a baked model's bones.
 *
 * <p>GeckoLib 4.8.4 runs every {@code AnimationController} of a model on one model-wide clock that advances with the
 * frame, which cannot give a tutorial's scene time, a paused game, or a late observer's phase. Smithing therefore keeps
 * GeckoLib for what it is (models, baked animations, renderers, easings) and samples the baked keyframes itself at the
 * phase its presentation state names: the bellows from the forge's last stroke, the tongs' jaws from their grip, the work
 * rig's hammer from the predicted blow. Values are GeckoLib's baked values (radians, the model's own mirrored axes), added
 * to each bone's rest pose exactly as a controller would add them.</p>
 *
 * <p>Bones are shared by every render of a baked model, so a rig must set every bone it animates on every render: call
 * {@link #rest} first, then {@link #apply}. Missing files or clips are reported once and leave the bones at rest.</p>
 */
public final class GeoClip {
    private static final Set<String> REPORTED = new HashSet<>();

    /** Puts the named bones back to their rest pose (as authored in the geometry). */
    public static void rest(BakedGeoModel model, String... bones) {
        for (String name : bones) {
            Optional<GeoBone> bone = model.getBone(name);
            if (bone.isEmpty()) continue;
            BoneSnapshot rest = bone.get().getInitialSnapshot();
            bone.get().setRotX(rest.getRotX());
            bone.get().setRotY(rest.getRotY());
            bone.get().setRotZ(rest.getRotZ());
            bone.get().setPosX(rest.getOffsetX());
            bone.get().setPosY(rest.getOffsetY());
            bone.get().setPosZ(rest.getOffsetZ());
            bone.get().setScaleX(rest.getScaleX());
            bone.get().setScaleY(rest.getScaleY());
            bone.get().setScaleZ(rest.getScaleZ());
            bone.get().setHidden(false);
        }
    }

    /**
     * Applies {@code clip} of {@code animations} at {@code tick} (clamped into the clip, or wrapped when {@code loop}),
     * scaled by {@code weight} (reduced motion, a blend), on top of the bones' current values.
     */
    public static boolean apply(BakedGeoModel model, ResourceLocation animations, String clip, double tick, float weight, boolean loop) {
        Animation animation = find(animations, clip);
        if (animation == null || weight <= 0F) return animation != null;
        double length = Math.max(1e-3, animation.length());
        double t = loop ? ((tick % length) + length) % length : Math.max(0, Math.min(length, tick));
        for (BoneAnimation boneAnimation : animation.boneAnimations()) {
            Optional<GeoBone> found = model.getBone(boneAnimation.boneName());
            if (found.isEmpty()) continue;
            GeoBone bone = found.get();
            double[] rotation = sample(boneAnimation.rotationKeyFrames(), t);
            if (rotation != null) {
                bone.setRotX(bone.getRotX() + (float) rotation[0] * weight);
                bone.setRotY(bone.getRotY() + (float) rotation[1] * weight);
                bone.setRotZ(bone.getRotZ() + (float) rotation[2] * weight);
            }
            double[] position = sample(boneAnimation.positionKeyFrames(), t);
            if (position != null) {
                bone.setPosX(bone.getPosX() + (float) position[0] * weight);
                bone.setPosY(bone.getPosY() + (float) position[1] * weight);
                bone.setPosZ(bone.getPosZ() + (float) position[2] * weight);
            }
            double[] scale = sample(boneAnimation.scaleKeyFrames(), t);
            if (scale != null) {
                bone.setScaleX(lerp(bone.getScaleX(), (float) scale[0] * bone.getScaleX(), weight));
                bone.setScaleY(lerp(bone.getScaleY(), (float) scale[1] * bone.getScaleY(), weight));
                bone.setScaleZ(lerp(bone.getScaleZ(), (float) scale[2] * bone.getScaleZ(), weight));
            }
        }
        return true;
    }

    /** One channel of one bone at a time, as baked values, or null when the clip does not key it. */
    @Nullable
    public static double[] sample(ResourceLocation animations, String clip, String bone, String channel, double tick) {
        Animation animation = find(animations, clip);
        if (animation == null) return null;
        double t = Math.max(0, Math.min(animation.length(), tick));
        for (BoneAnimation boneAnimation : animation.boneAnimations()) {
            if (!boneAnimation.boneName().equals(bone)) continue;
            return sample(switch (channel) {
                case "position" -> boneAnimation.positionKeyFrames();
                case "scale" -> boneAnimation.scaleKeyFrames();
                default -> boneAnimation.rotationKeyFrames();
            }, t);
        }
        return null;
    }

    /** A clip's length in ticks, or 0 when it is missing. */
    public static double length(ResourceLocation animations, String clip) {
        Animation animation = find(animations, clip);
        return animation == null ? 0 : animation.length();
    }

    @Nullable
    public static Animation find(ResourceLocation animations, String clip) {
        BakedAnimations baked = GeckoLibCache.getBakedAnimations().get(animations);
        Animation animation = baked == null ? null : baked.getAnimation(clip);
        if (animation == null && REPORTED.add(animations + "#" + clip)) {
            ImmersiveSmithing.LOGGER.error("GeckoLib clip {} in {} is missing; that motion stays at rest", clip, animations);
        }
        return animation;
    }

    /** After a resource reload: a missing clip of the new resources is reported again. */
    public static void reloaded() {
        REPORTED.clear();
    }

    @Nullable
    private static double[] sample(KeyframeStack<Keyframe<MathValue>> stack, double tick) {
        if (stack == null || (stack.xKeyframes().isEmpty() && stack.yKeyframes().isEmpty() && stack.zKeyframes().isEmpty())) return null;
        return new double[]{axis(stack.xKeyframes(), tick), axis(stack.yKeyframes(), tick), axis(stack.zKeyframes(), tick)};
    }

    /** Walks one axis' keyframes (each with its own length) to the one that contains {@code tick}. */
    private static double axis(List<Keyframe<MathValue>> frames, double tick) {
        if (frames.isEmpty()) return 0;
        double remaining = tick;
        for (Keyframe<MathValue> frame : frames) {
            if (remaining <= frame.length() || frame == frames.get(frames.size() - 1)) {
                double start = frame.startValue().get(), end = frame.endValue().get();
                if (frame.length() <= 0) return end;
                double progress = Math.min(remaining, frame.length());
                return EasingType.lerpWithOverride(new AnimationPoint(frame, progress, frame.length(), start, end), null);
            }
            remaining -= frame.length();
        }
        return frames.get(frames.size() - 1).endValue().get();
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private GeoClip() {}
}
