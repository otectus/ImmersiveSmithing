package com.otectus.immersivesmithing.client.work;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingHammerItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The focused smith's own hammer, drawn at the anvil where the work is (in the work view Diegesis hides the first-person
 * hand and the scene hides the smith's own body, so there is exactly one hammer on screen). A blow is predicted at once: lift, a fast downswing, then it rests on the
 * metal until the server accepts or refuses the blow; only then does the material change, the sound play and the
 * hammer rebound. Observers do not see this tool; they see the smith's own arm swing and the accepted impact.
 */
public final class SceneTools {
    private static final long WIND_UP = 110, DOWN = 70, HOLD_MAX = 450, REBOUND = 160;

    @Nullable
    private static BlockPos strikePos;
    private static int strikeSeq = -1;
    /** Presentation milliseconds ({@link WorkEffects#nowMillis()}): paused with the game, never the wall clock. */
    private static double strikeStart;
    private static Vec3 strikePoint = Vec3.ZERO;
    private static double resolvedAt = -1;
    private static boolean heavy;

    public static void strike(BlockPos pos, int seq, Vec3 world, boolean heavyBlow) {
        strikePos = pos.immutable();
        strikeSeq = seq;
        strikeStart = WorkEffects.nowMillis();
        strikePoint = world;
        resolvedAt = -1;
        heavy = heavyBlow;
        LocalPlayer player = Minecraft.getInstance().player;
        // The arm swing is broadcast by vanilla: observers whose body animations are off still see the blow; where
        // Smithing's body layer plays the accepted strike clip, that clip owns the arm and the swing does not show.
        if (player != null) player.swing(player.getMainHandItem().getItem() instanceof SmithingHammerItem ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    /** The server answered this blow (accepted or not): rebound now. */
    public static void resolve(int seq) {
        if (seq == strikeSeq && resolvedAt < 0) resolvedAt = WorkEffects.nowMillis();
    }

    public static boolean pending(int seq) {
        return seq == strikeSeq;
    }

    /** Accepted impact effects wait for the predicted head to reach the metal, even on a fast local server. */
    public static double millisUntilImpact(int seq) {
        return seq == strikeSeq ? Math.max(0, strikeStart + WIND_UP + DOWN - WorkEffects.nowMillis()) : 0;
    }

    /**
     * Draws the hammer for the focused smith at this anvil; {@code origin} is the block's world corner, the pose is the
     * block entity renderer's (block-local, not yet turned by facing).
     */
    public static void renderHammer(PoseStack pose, MultiBufferSource buffers, BlockPos pos, int light) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !StationFocus.focusedOn(pos)) return;
        ItemStack hammer = hammer(player);
        if (hammer.isEmpty()) return;
        WorkTargets.Target target = StationFocus.target(pos);
        double now = WorkEffects.nowMillis();
        Vec3 point;
        float swing; // 0 = resting above the work, 1 = head on the metal, negative = lifted back
        boolean striking = strikePos != null && strikePos.equals(pos) && now - strikeStart < WIND_UP + DOWN + HOLD_MAX + REBOUND;
        boolean reduced = ClientConfig.get(ClientConfig.REDUCED_MOTION);
        if (striking) {
            point = strikePoint;
            double t = now - strikeStart;
            // The authored swing curve (GeckoLib clip smithing_hammer/strike_*): wind-up and downstroke up to contact, a
            // hold on the metal until the server answers, then the rebound from contact. Same timing as 1.3.0's blow.
            double clipTick;
            if (t < WIND_UP + DOWN) clipTick = t / 50.0;
            else if (resolvedAt < 0 && t < WIND_UP + DOWN + HOLD_MAX) clipTick = CONTACT_TICK;
            else {
                double since = resolvedAt < 0 ? t - WIND_UP - DOWN - HOLD_MAX : now - Math.max(resolvedAt, strikeStart + WIND_UP + DOWN);
                clipTick = CONTACT_TICK + since / 50.0;
            }
            swing = swingAt(clipTick, t, since(t, now));
            if (reduced) swing = Math.max(0F, swing);
        } else {
            if (target == null || target.kind() != WorkTargets.Kind.OPERATION) return;
            point = target.world();
            swing = 0F;
        }
        Vec3 local = point.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition().subtract(pos.getX(), pos.getY(), pos.getZ());
        double hx = camera.x - local.x, hz = camera.z - local.z;
        double len = Math.sqrt(hx * hx + hz * hz);
        if (len < 1e-3) {
            hx = 0;
            hz = 1;
            len = 1;
        }
        double yaw = Math.atan2(hx, hz);
        // Between blows the hammer is held ready beside the work, so the piece stays in view; it comes over the point on
        // the downswing and goes back on the rebound.
        float aside = 1F - Math.max(0F, swing);
        double fx = -hx / len, fz = -hz / len;
        pose.pushPose();
        pose.translate(local.x - fz * 0.22 * aside, local.y + 0.025 + 0.18 * (1F - swing), local.z + fx * 0.22 * aside);
        pose.mulPose(Axis.YP.rotation((float) yaw));
        // Anchor the head, not the centre of the sprite: at contact the handle extends toward the smith, clear of
        // the work. NONE avoids the item-frame transform turning the head away from the intended contact point.
        pose.mulPose(Axis.XP.rotationDegrees(-25F - 65F * swing));
        pose.mulPose(Axis.ZP.rotationDegrees(45F));
        pose.scale(0.32F, 0.32F, 0.32F);
        pose.translate(-2 / 16F, -3 / 16F, 0);
        mc.getItemRenderer().renderStatic(hammer, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        pose.popPose();
    }

    /** The contact frame of the hammer clips, in ticks (110 ms wind-up + 70 ms downstroke). */
    private static final double CONTACT_TICK = (WIND_UP + DOWN) / 50.0;
    private static final net.minecraft.resources.ResourceLocation HAMMER_CLIPS =
            com.otectus.immersivesmithing.client.presentation.geo.SmithingToolModel.HAMMER_ANIMATIONS;

    private static double since(double t, double now) {
        return resolvedAt < 0 ? t - WIND_UP - DOWN - HOLD_MAX : now - Math.max(resolvedAt, strikeStart + WIND_UP + DOWN);
    }

    /**
     * The swing (0 ready beside the work, 1 head on the metal, negative lifted back) at a time on the authored clip; the
     * root's X rotation in degrees / 90. Without the clip (a broken resource pack) the 1.3.0 curve is used.
     */
    private static float swingAt(double clipTick, double t, double since) {
        double[] rotation = com.otectus.immersivesmithing.client.presentation.geo.GeoClip.sample(HAMMER_CLIPS,
                heavy ? "strike_heavy" : "strike_light", "root", "rotation", clipTick);
        if (rotation != null) return (float) (Math.toDegrees(rotation[0]) / 90.0);
        float lift = heavy ? 0.6F : 0.4F;
        if (t < WIND_UP) return -smooth((float) (t / WIND_UP)) * lift;
        if (t < WIND_UP + DOWN) return -lift + (1F + lift) * smooth((float) ((t - WIND_UP) / DOWN));
        if (resolvedAt < 0 && t < WIND_UP + DOWN + HOLD_MAX) return 1F;
        return 1F - smooth((float) Math.min(1.0, since / REBOUND));
    }

    private static ItemStack hammer(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SmithingHammerItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    /**
     * The smith's tongs as a station rig: the 3D tongs of the smith's tier, jaws closed on the work at {@code x, y, z}.
     * The piece itself is the station's real one, drawn by the station; the tongs carry no copy of it.
     */
    public static void renderTongs(PoseStack pose, MultiBufferSource buffers, double x, double y, double z, int light) {
        renderTongs(pose, buffers, x, y, z, light, 1.5F);
    }

    /** As {@link #renderTongs(PoseStack, MultiBufferSource, double, double, double, int)}, with the jaws' opening per lever. */
    public static void renderTongs(PoseStack pose, MultiBufferSource buffers, double x, double y, double z, int light, float opening) {
        Minecraft mc = Minecraft.getInstance();
        ItemStack tool = new ItemStack(com.otectus.immersivesmithing.registry.ModItems.tongs(com.otectus.immersivesmithing.item.SmithingTier.IRON));
        if (mc.player != null) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack held = mc.player.getItemInHand(hand);
                if (held.getItem() instanceof com.otectus.immersivesmithing.item.SmithingTongsItem) {
                    tool = new ItemStack(held.getItem());
                    break;
                }
            }
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(90F));
        // A steep grip clears the recessed forge rim and the water basin's wall before the handles lean outward.
        pose.mulPose(Axis.XP.rotationDegrees(155F));
        pose.mulPose(Axis.ZP.rotationDegrees(45F));
        pose.scale(0.4F, 0.4F, 0.4F);
        pose.translate(-3.5 / 16F, -3.5 / 16F, 0);
        ItemStack drawn = tool;
        com.otectus.immersivesmithing.client.presentation.geo.ToolRenderContext.withRig(opening, () ->
                mc.getItemRenderer().renderStatic(drawn, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0));
        pose.popPose();
    }

    private static float smooth(float t) {
        t = Math.max(0F, Math.min(1F, t));
        return t * t * (3F - 2F * t);
    }

    private SceneTools() {}
}
