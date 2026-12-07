package com.otectus.immersivesmithing.client.presentation.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.work.BladeWorkpieceModel;
import com.otectus.immersivesmithing.client.work.HeatColors;
import com.otectus.immersivesmithing.client.work.WorkpieceRenderer;
import com.otectus.immersivesmithing.client.work.WorkpieceShape;
import com.otectus.immersivesmithing.client.work.WorkpieceVisuals;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.item.SmithingToolItem;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.minecraft.core.registries.BuiltInRegistries;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Smithing tongs and hammers, all four tiers. In inventories (GUI) a tool keeps its 2D tier sprite, so its identity and
 * silhouette are unchanged, with a loaded piece drawn at the jaws as before; everywhere else (in hand, on the ground, in a
 * frame, on a station) it is the 3D GeckoLib tool, which occupies the sprite's diagonal so every display transform of the
 * item models (resource-pack replaceable) still applies. Glint follows the stack. A loaded piece is drawn once, from its
 * own saved data, at the tongs' {@code workpiece_anchor} bone; the stack is never copied or rewritten to draw it.
 *
 * <p>A tool never plays a strike of its own: the work rig and the smith's arm move it, so there is exactly one blow on
 * screen. If the GeckoLib model is missing (a broken resource pack) the sprite is drawn in every context instead.</p>
 */
public final class SmithingToolRenderer extends GeoItemRenderer<SmithingToolItem> {
    private static final float JAW_X = 12F / 16F;
    private static final float JAW_Y = 1F - 4F / 16F;
    private static final float JAW_Z = 0.5F;
    private static final float MAX_PIECE_SPAN = 0.42F;
    private static final int SHAPE_CACHE_LIMIT = 64;

    /** The tier sprites, replaced atomically after every model bake. */
    private static volatile Map<Item, BakedModel> baseModels = Map.of();
    private static final LinkedHashMap<UUID, CachedShape> SHAPES = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, CachedShape> eldest) {
            return size() > SHAPE_CACHE_LIMIT;
        }
    };
    private static SmithingToolRenderer instance;

    private SmithingToolRenderer() {
        super(new SmithingToolModel());
        addRenderLayer(new AnchorLayer(this));
    }

    public static SmithingToolRenderer get() {
        if (instance == null) instance = new SmithingToolRenderer();
        return instance;
    }

    /** Flags every tool model as custom-rendered without replacing a resource pack's transforms or sprite quads. */
    public static void modifyModels(ModelEvent.ModifyBakingResult event) {
        Map<Item, BakedModel> next = new IdentityHashMap<>();
        for (SmithingTier tier : SmithingTier.values()) {
            for (Item item : new Item[]{ModItems.tongs(tier), ModItems.hammer(tier)}) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                if (id == null) continue;
                ModelResourceLocation modelId = ModelResourceLocation.inventory(id);
                BakedModel model = event.getModels().get(modelId);
                if (model == null) continue;
                next.put(item, new RenderDelegate(model));
                event.getModels().put(modelId, new CustomToolModel(model));
            }
        }
        baseModels = Map.copyOf(next);
        synchronized (SHAPES) {
            SHAPES.clear();
        }
        SmithingToolModel.reset();
    }

    /** Runtime pack-test hook: model routing, and that the saved sprite delegate cannot recurse into this renderer. */
    public static boolean modelContract(ItemStack stack) {
        BakedModel routed = Minecraft.getInstance().getItemRenderer().getModel(stack, Minecraft.getInstance().level, null, 0);
        BakedModel delegate = baseModels.get(stack.getItem());
        return routed instanceof CustomToolModel && routed.isCustomRenderer() && routed.getOverrides() == ItemOverrides.EMPTY
                && delegate instanceof RenderDelegate && !delegate.isCustomRenderer() && delegate.getOverrides() == ItemOverrides.EMPTY;
    }

    /** Whether the 3D model of this tool is loaded (the client pack test checks every tier). */
    public static boolean geckoReady(ItemStack stack) {
        return stack.getItem() instanceof SmithingToolItem tool
                && GeckoLibCache.getBakedModels().get(get().getGeoModel().getModelResource(tool)) != null;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof SmithingToolItem tool)) return;
        boolean gecko = context != ItemDisplayContext.GUI
                && GeckoLibCache.getBakedModels().get(getGeoModel().getModelResource(tool)) != null;
        if (!gecko) {
            renderSprite(stack, pose, buffers, light, overlay);
            return;
        }
        super.renderByItem(stack, context, pose, buffers, light, overlay);
    }

    /** The 2D tier sprite (and a loaded piece at its jaws), exactly as the item looked before the 3D tools. */
    private void renderSprite(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BakedModel base = baseModels.get(stack.getItem());
        if (base == null) return;
        WorkpieceData piece = WorkpieceCodec.getHeld(stack).orElse(null);
        if (piece != null) {
            pose.pushPose();
            pose.translate(JAW_X, JAW_Y, JAW_Z);
            pose.mulPose(Axis.ZP.rotationDegrees(45F));
            drawPiece(piece, pose, buffers, light);
            pose.popPose();
        }
        // ItemRenderer has already translated the custom-render pose by -0.5; compensate before drawing the sprite model.
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        Minecraft.getInstance().getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, overlay, base);
        pose.popPose();
    }

    /**
     * The piece, in a frame whose x axis runs along the tongs toward the tips: rotated so its broad face shows and its
     * thickness passes between the jaws, gripped near its tang so the recognisable silhouette projects past the tips.
     */
    static void drawPiece(WorkpieceData piece, PoseStack pose, MultiBufferSource buffers, int light) {
        ProcessState process = piece.process();
        WorkpieceShape shape = shape(piece);
        BladeWorkpieceModel blade = BladeWorkpieceModel.get(piece.target(), shape.visual);
        float widest = 0F;
        for (float width : shape.width) widest = Math.max(widest, width);
        float scale = MAX_PIECE_SPAN / Math.max(0.72F, Math.max(shape.length, widest));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(90F));
        pose.scale(scale, scale, scale);
        pose.translate(shape.length * 0.32F, -shape.maxThickness() * 0.5F, 0F);
        int coldColor = HeatColors.coldColor(piece.family().getPath());
        if (blade != null && (process.allComplete() || process.stage.quenched())) {
            blade.render(pose, buffers, shape.visual, process, process.heat, coldColor, light);
        } else {
            WorkpieceRenderer.render(pose, buffers, shape, process.heat, coldColor, light, process, -1, false);
        }
        pose.popPose();
    }

    /** Reuses the deterministic mesh description until the shaping state or the resource-pack visuals change. */
    private static WorkpieceShape shape(WorkpieceData piece) {
        ProcessState process = piece.process();
        int workHash = Arrays.hashCode(process.work);
        int generation = WorkpieceVisuals.generation();
        ResourceLocation visualId = process.profile.visual();
        Minecraft mc = Minecraft.getInstance();
        BakedModel targetModel = mc.getItemRenderer().getModel(piece.target(), mc.level, null, 0);
        synchronized (SHAPES) {
            CachedShape cached = SHAPES.get(process.id);
            if (cached != null && cached.workHash == workHash && cached.flipped == process.flipped && cached.generation == generation
                    && cached.visualId.equals(visualId) && cached.targetModel == targetModel) {
                return cached.shape;
            }
            WorkpieceShape shape = WorkpieceShape.of(piece);
            SHAPES.put(process.id, new CachedShape(workHash, process.flipped, generation, visualId, targetModel, shape));
            return shape;
        }
    }

    private record CachedShape(int workHash, boolean flipped, int generation, ResourceLocation visualId, BakedModel targetModel,
                               WorkpieceShape shape) {}

    /** Draws a loaded piece at the jaws: the {@code workpiece_anchor} bone, in the upright tongs' frame (x along the tongs). */
    private static final class AnchorLayer extends GeoRenderLayer<SmithingToolItem> {
        private AnchorLayer(SmithingToolRenderer renderer) {
            super(renderer);
        }

        @Override
        public void renderForBone(PoseStack pose, SmithingToolItem item, GeoBone bone, RenderType renderType, MultiBufferSource buffers,
                                  VertexConsumer buffer, float partialTick, int light, int overlay) {
            if (!(item instanceof SmithingTongsItem) || !"workpiece_anchor".equals(bone.getName())) return;
            ItemStack stack = ((SmithingToolRenderer) renderer).getCurrentItemStack();
            WorkpieceData piece = stack == null ? null : WorkpieceCodec.getHeld(stack).orElse(null);
            if (piece == null) return;
            pose.pushPose();
            pose.translate(bone.getPivotX() / 16F, bone.getPivotY() / 16F, bone.getPivotZ() / 16F);
            pose.mulPose(Axis.ZP.rotationDegrees(90F));
            try {
                drawPiece(piece, pose, buffers, light);
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.error("Could not draw the piece held in tongs", e);
            }
            pose.popPose();
            // Reopen the model's own batch: the tool's remaining cubes keep drawing into the same buffer.
            buffers.getBuffer(renderType);
        }
    }

    private static final class CustomToolModel extends BakedModelWrapper<BakedModel> {
        private CustomToolModel(BakedModel original) {
            super(original);
        }

        @Override
        public boolean isCustomRenderer() {
            return true;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(context, pose, leftHand);
            return this;
        }
    }

    private static final class RenderDelegate extends BakedModelWrapper<BakedModel> {
        private RenderDelegate(BakedModel original) {
            super(original);
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
