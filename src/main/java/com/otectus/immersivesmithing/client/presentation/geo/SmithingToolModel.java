package com.otectus.immersivesmithing.client.presentation.geo;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.work.WorkpieceShape;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.item.SmithingToolItem;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The tongs' and hammers' GeckoLib model: one shared geometry per family, the tier as the texture
 * ({@code textures/item/tools/<tier>_smithing_<family>.png}). The hammer has no moving parts of its own and is always at
 * rest here (the work rig and the smith's arm move it). The tongs' jaws follow what they actually hold: open when empty,
 * closed on a loaded piece with a gap that fits its thickness, gripping or releasing over a few ticks when that changes in
 * a smith's hand, and held at a fixed grip when a station rig draws them. Bones are set on every render (they are shared by
 * every stack), from the stack and the holder, never from a per-stack id written into the item.
 */
public final class SmithingToolModel extends GeoModel<SmithingToolItem> {
    public static final ResourceLocation TONGS_MODEL = ImmersiveSmithing.id("geo/smithing_tongs.geo.json");
    public static final ResourceLocation HAMMER_MODEL = ImmersiveSmithing.id("geo/smithing_hammer.geo.json");
    public static final ResourceLocation TONGS_ANIMATIONS = ImmersiveSmithing.id("animations/smithing_tongs.animation.json");
    public static final ResourceLocation HAMMER_ANIMATIONS = ImmersiveSmithing.id("animations/smithing_hammer.animation.json");
    /** Degrees each lever turns: wide open (empty), and the reduced-motion opening. */
    static final float OPEN = 9F, OPEN_REDUCED = 6F;
    private static final int JAW_RECORDS = 64;

    private record Holder(int entity, InteractionHand hand) {}

    private static final class Jaws {
        boolean loaded;
        double changedAt = -1e9;
    }

    private static final Map<Holder, Jaws> JAWS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Holder, Jaws> eldest) {
            return size() > JAW_RECORDS;
        }
    };

    @Override
    public ResourceLocation getModelResource(SmithingToolItem item) {
        return item instanceof SmithingTongsItem ? TONGS_MODEL : HAMMER_MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(SmithingToolItem item) {
        String family = item instanceof SmithingTongsItem ? "tongs" : "hammer";
        return ImmersiveSmithing.id("textures/item/tools/" + item.tier().getSerializedName() + "_smithing_" + family + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(SmithingToolItem item) {
        return item instanceof SmithingTongsItem ? TONGS_ANIMATIONS : HAMMER_ANIMATIONS;
    }

    /** No controller pass (GeckoLib's clock is model-wide); the pose below is evaluated on every render. */
    @Override
    public void handleAnimations(SmithingToolItem item, long instanceId, AnimationState<SmithingToolItem> state, float partialTick) {
        setCustomAnimations(item, instanceId, state);
    }

    @Override
    public void setCustomAnimations(SmithingToolItem item, long instanceId, AnimationState<SmithingToolItem> state) {
        BakedGeoModel model = getBakedModel(getModelResource(item));
        if (item instanceof SmithingTongsItem) {
            ItemStack stack = state.getData(DataTickets.ITEMSTACK);
            ItemDisplayContext context = state.getData(DataTickets.ITEM_RENDER_PERSPECTIVE);
            poseTongs(model, stack != null ? stack : ItemStack.EMPTY, context, state.getPartialTick());
        } else {
            GeoClip.rest(model, "root", "handle", "head");
        }
    }

    private static void poseTongs(BakedGeoModel model, ItemStack stack, @Nullable ItemDisplayContext context, float partial) {
        GeoClip.rest(model, "root", "lever_left", "lever_right", "jaw_left", "jaw_right");
        boolean reduced = ClientConfig.reducedStationMotion();
        float rig = ToolRenderContext.rigOpening();
        if (!Float.isNaN(rig)) {
            levers(model, rig);
            return;
        }
        WorkpieceData piece = WorkpieceCodec.getHeld(stack).orElse(null);
        boolean loaded = WorkpieceCodec.isHolding(stack);
        float closed = piece != null ? gripAngle(piece) : 1F;
        float open = reduced ? OPEN_REDUCED : OPEN;
        LivingEntity holder = ToolRenderContext.entity();
        InteractionHand hand = context != null ? ToolRenderContext.hand(context) : null;
        double now = holder != null ? holder.tickCount + partial : 0;
        float angle = loaded ? closed : open;
        if (holder != null && hand != null) {
            Jaws jaws;
            synchronized (JAWS) {
                jaws = JAWS.computeIfAbsent(new Holder(holder.getId(), hand), h -> {
                    Jaws fresh = new Jaws();
                    fresh.loaded = loaded;
                    return fresh;
                });
            }
            if (jaws.loaded != loaded) {
                jaws.loaded = loaded;
                jaws.changedAt = now;
            }
            double since = now - jaws.changedAt;
            double length = GeoClip.length(TONGS_ANIMATIONS, loaded ? "grip" : "release");
            if (!reduced && since >= 0 && since < length) {
                // The authored grip (a slight squeeze past closed) or release, then the gap the piece needs.
                GeoClip.apply(model, TONGS_ANIMATIONS, loaded ? "grip" : "release", since, 1F, false);
                if (loaded) addLevers(model, closed * (float) Mth.clamp(since / length, 0, 1));
                return;
            }
            if (loaded && !reduced && (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) {
                // Carrying: the loaded jaws keep a faint sway with the smith's steps, never enough to look loose.
                GeoClip.apply(model, TONGS_ANIMATIONS, "carry", now, 1F, true);
            }
        }
        levers(model, angle);
    }

    /** Degrees each lever stays open while gripping this piece: its visible thickness between the jaw tips. */
    static float gripAngle(WorkpieceData piece) {
        WorkpieceShape shape = WorkpieceShape.of(piece);
        float widest = 0F;
        for (float width : shape.width) widest = Math.max(widest, width);
        float scale = 0.42F / Math.max(0.72F, Math.max(shape.length, widest));
        float gapPixels = shape.maxThickness() * scale * 16F;
        return Mth.clamp((float) Math.toDegrees(Math.atan2(gapPixels / 2F + 0.15F, 6F)), 0.5F, 7F);
    }

    private static void levers(BakedGeoModel model, float degreesEach) {
        addLevers(model, degreesEach);
    }

    private static void addLevers(BakedGeoModel model, float degreesEach) {
        float radians = degreesEach * Mth.DEG_TO_RAD;
        Optional<GeoBone> left = model.getBone("lever_left");
        Optional<GeoBone> right = model.getBone("lever_right");
        left.ifPresent(b -> b.setRotZ(b.getRotZ() - radians));
        right.ifPresent(b -> b.setRotZ(b.getRotZ() + radians));
    }

    /** Leaving a world: the record of who held what goes. */
    public static void reset() {
        synchronized (JAWS) {
            JAWS.clear();
        }
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
