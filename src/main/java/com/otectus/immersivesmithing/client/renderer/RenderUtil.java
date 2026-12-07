package com.otectus.immersivesmithing.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Draws flat horizontal surfaces (lava, water, molten metal) from block-atlas sprites. */
public final class RenderUtil {

    /** Packed light is two independent channels, never a numerically ordered brightness. */
    public static int atLeastBlockLight(int light, int minimum) {
        return LightTexture.pack(Math.max(LightTexture.block(light), minimum), LightTexture.sky(light));
    }

    public static int mixColor(int a, int b, float amount) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (a >> shift) & 255;
            result |= Math.round(from + (((b >> shift) & 255) - from) * amount) << shift;
        }
        return result;
    }

    public static TextureAtlasSprite sprite(ResourceLocation location) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(location);
    }

    /** An upward-facing quad at height {@code y}, spanning x0..x1 and z0..z1 in block units. */
    public static void horizontalQuad(PoseStack pose, VertexConsumer buffer, TextureAtlasSprite sprite,
                                      float x0, float z0, float x1, float z1, float y, int argb, int light) {
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        float u0 = sprite.getU(x0);
        float u1 = sprite.getU(x1);
        float v0 = sprite.getV(z0);
        float v1 = sprite.getV(z1);
        buffer.addVertex(m, x0, y, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        buffer.addVertex(m, x0, y, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        buffer.addVertex(m, x1, y, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        buffer.addVertex(m, x1, y, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
    }

    private RenderUtil() {}
}
