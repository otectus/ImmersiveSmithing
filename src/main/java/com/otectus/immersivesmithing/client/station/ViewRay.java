package com.otectus.immersivesmithing.client.station;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * A ray from the camera through a point of the screen, for aiming at a station's parts in its work view. It uses the
 * projection and camera rotation the level was drawn with in the last frame, so it follows whatever placed the camera
 * (the work view's shot and its flights, a glance, a narrow window's wider field of view, view bobbing) and what is
 * aimed at is exactly what is seen.
 */
public final class ViewRay {
    private static final Matrix4f FORWARD = new Matrix4f();
    private static final Matrix4f INVERSE = new Matrix4f();
    private static Vec3 origin = Vec3.ZERO;
    private static boolean valid;

    /**
     * Remembers the frame's matrices, from the {@code AFTER_SKY} stage. Not from every stage: Forge 47 dispatches
     * {@code AFTER_LEVEL} with the projection's own pose stack where the camera's rotation belongs, and a ray from those
     * matrices points nowhere near the pointer.
     */
    static void capture(RenderLevelStageEvent event) {
        FORWARD.set(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
        valid = Math.abs(FORWARD.determinant()) > 1e-12;
        if (valid) INVERSE.set(FORWARD).invert();
        origin = event.getCamera().getPosition();
    }

    /** The camera position of the last frame. */
    public static Vec3 origin() {
        return origin;
    }

    /** The direction through a point of the GUI ({@code x}, {@code y} in scaled GUI pixels), or null before a frame was drawn. */
    @Nullable
    public static Vec3 through(double x, double y) {
        if (!valid) return null;
        var window = Minecraft.getInstance().getWindow();
        float ndcX = (float) (2.0 * x / Math.max(1, window.getGuiScaledWidth()) - 1.0);
        float ndcY = (float) (1.0 - 2.0 * y / Math.max(1, window.getGuiScaledHeight()));
        Vector4f near = new Vector4f(ndcX, ndcY, -1F, 1F).mul(INVERSE);
        Vector4f far = new Vector4f(ndcX, ndcY, 1F, 1F).mul(INVERSE);
        if (Math.abs(near.w) < 1e-9 || Math.abs(far.w) < 1e-9) return null;
        Vec3 a = new Vec3(near.x / near.w, near.y / near.w, near.z / near.w);
        Vec3 b = new Vec3(far.x / far.w, far.y / far.w, far.z / far.w);
        Vec3 dir = b.subtract(a);
        return dir.lengthSqr() < 1e-12 ? null : dir.normalize();
    }

    /** Where a point of the world was on the screen in the last frame, in GUI pixels; null behind the camera or before a frame. */
    @Nullable
    public static double[] toScreen(Vec3 world) {
        if (!valid) return null;
        Vector4f clip = new Vector4f((float) (world.x - origin.x), (float) (world.y - origin.y), (float) (world.z - origin.z), 1F).mul(FORWARD);
        if (clip.w < 1e-6) return null;
        var window = Minecraft.getInstance().getWindow();
        return new double[]{(clip.x / clip.w + 1.0) / 2.0 * window.getGuiScaledWidth(), (1.0 - clip.y / clip.w) / 2.0 * window.getGuiScaledHeight()};
    }

    /** The ray through the mouse pointer. */
    @Nullable
    public static Vec3 throughPointer() {
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        double x = mc.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth());
        double y = mc.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
        return through(x, y);
    }

    static void reset() {
        valid = false;
    }

    private ViewRay() {}
}
