package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Draws what is not there yet, see-through: a component waiting in its socket at the anvil. An item model's faces all come
 * from the block atlas, so every part of it goes into the see-through item sheet with its colour's alpha scaled down; its
 * enchantment glint is left out. Items drawn by their own renderer (a shield, a banner) are left out entirely.
 */
public final class SeeThrough {
    private static final Set<RenderType> GLINTS = Set.of(RenderType.glint(), RenderType.glintTranslucent(), RenderType.glintDirect(),
            RenderType.entityGlint(), RenderType.entityGlintDirect(), RenderType.armorGlint(), RenderType.armorEntityGlint());
    private static final VertexConsumer NOWHERE = new Faded(null, 0F);

    /** Draws {@code stack} as the item renderer would ({@link ItemDisplayContext#NONE}), at {@code opacity} (0 to 1). */
    public static void renderItem(ItemRenderer renderer, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light,
                                  @Nullable Level level, int seed, float opacity) {
        BakedModel model = renderer.getModel(stack, level, null, seed);
        if (model.isCustomRenderer()) return;
        int alpha = Math.round(Math.max(0F, Math.min(1F, opacity)) * 255F);
        MultiBufferSource faded = type -> GLINTS.contains(type) ? NOWHERE : new Faded(buffers.getBuffer(Sheets.translucentItemSheet()), alpha / 255F);
        renderer.render(stack, ItemDisplayContext.NONE, false, pose, faded, light, OverlayTexture.NO_OVERLAY, model);
    }

    /** Every vertex as given, its alpha scaled; with no buffer behind it, nothing is drawn. */
    private record Faded(@Nullable VertexConsumer out, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            if (out != null) out.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int a) {
            if (out != null) out.color(red, green, blue, Math.round(a * alpha));
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            if (out != null) out.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            if (out != null) out.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            if (out != null) out.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            if (out != null) out.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            if (out != null) out.endVertex();
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float a, float u, float v, int overlay, int light,
                           float nx, float ny, float nz) {
            if (out != null) out.vertex(x, y, z, red, green, blue, a * alpha, u, v, overlay, light, nx, ny, nz);
        }

        @Override
        public void defaultColor(int red, int green, int blue, int a) {
            if (out != null) out.defaultColor(red, green, blue, Math.round(a * alpha));
        }

        @Override
        public void unsetDefaultColor() {
            if (out != null) out.unsetDefaultColor();
        }
    }

    private SeeThrough() {}
}
