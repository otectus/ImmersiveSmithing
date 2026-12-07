package com.otectus.immersivesmithing.client.presentation.geo;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * A station's GeckoLib assembly: one geometry, one texture, one animation file, and a {@link Poser} that sets the bones
 * from the station's own presentation state on every render. GeckoLib's controller pass is replaced by the poser (see
 * {@link GeoClip} for why), so a rig shows exactly the phase Smithing names: the same in a paused game, a tutorial and a
 * late observer's view.
 */
public class StationRigModel<T extends GeoAnimatable> extends GeoModel<T> {
    /** Sets a rig's bones for one render. */
    @FunctionalInterface
    public interface Poser<T> {
        void pose(T animatable, BakedGeoModel model, float partialTick);
    }

    private final ResourceLocation model;
    private final ResourceLocation texture;
    private final ResourceLocation animations;
    @Nullable
    private final Poser<T> poser;

    public StationRigModel(String name, @Nullable Poser<T> poser) {
        this.model = ImmersiveSmithing.id("geo/" + name + ".geo.json");
        this.texture = ImmersiveSmithing.id("textures/entity/workstations/" + name + ".png");
        this.animations = ImmersiveSmithing.id("animations/" + name + ".animation.json");
        this.poser = poser;
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return model;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return texture;
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return animations;
    }

    public ResourceLocation animations() {
        return animations;
    }

    /** The poser runs on every render (GeckoLib's controller pass, with its model-wide clock, is not used for rigs). */
    @Override
    public void handleAnimations(T animatable, long instanceId, AnimationState<T> animationState, float partialTick) {
        setCustomAnimations(animatable, instanceId, animationState);
    }

    @Override
    public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> animationState) {
        if (poser == null) return;
        BakedGeoModel baked = getBakedModel(model);
        poser.pose(animatable, baked, animationState.getPartialTick());
    }
}
