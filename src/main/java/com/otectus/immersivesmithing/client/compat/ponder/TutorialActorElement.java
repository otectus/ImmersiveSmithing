package com.otectus.immersivesmithing.client.compat.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.client.presentation.ActorPoses;
import com.otectus.immersivesmithing.client.presentation.geo.ToolRenderContext;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedSceneElementBase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The demonstrating smith: a player model standing in the tutorial's own little world, posed by the very clips a real
 * smith plays (through {@link ActorPoses#driver()}, so without the optional playerAnimator it walks and holds its tools
 * but its arms stay at rest) and holding the same 3D tongs and hammers. Poses are sampled at the scene's time, so pause,
 * replay, speed and chapter jumps always show the right frame, and nothing runs while the scene is paused.
 *
 * <p>A local preview actor only: there is no entity and no player behind it, no layer is registered on any real player,
 * and nothing is sent anywhere. Everything it shows is set by scene instructions; {@link #reset} restores the opening
 * state before Ponder replays a scene, so every replay is the same.</p>
 */
final class TutorialActorElement extends AnimatedSceneElementBase {
    private static final ResourceLocation SKIN = DefaultPlayerSkin.getDefaultSkin();
    @Nullable
    private static PlayerModel<AbstractClientPlayer> model;

    private final Vec3 startPos;
    private final float startYaw;
    private final ItemStack startMain, startOff;

    private Vec3 from, to;
    private int walkStart, walkTicks;
    private float yaw;
    private ItemStack main, off;
    @Nullable
    private SmithClip clip;
    private boolean mirrored;
    private int clipStart;
    /** The pose held between actions (standing ready at a station), or null to stand plainly. */
    @Nullable
    private SmithClip idle;
    private boolean idleMirrored;

    TutorialActorElement(Vec3 pos, float yaw, ItemStack main, ItemStack off) {
        this.startPos = pos;
        this.startYaw = yaw;
        this.startMain = main.copy();
        this.startOff = off.copy();
        restore();
    }

    private void restore() {
        from = to = startPos;
        walkStart = walkTicks = 0;
        yaw = startYaw;
        main = startMain.copy();
        off = startOff.copy();
        clip = idle = null;
        mirrored = idleMirrored = false;
        clipStart = 0;
    }

    @Override
    public void reset(PonderScene scene) {
        super.reset(scene);
        restore();
    }

    // ------------------------------------------------------------------ scene instructions

    /** Plays one clip from now; the acting arm is the hand's (a left hand mirrors the right-armed clip). */
    void play(SmithClip next, InteractionHand hand, int now) {
        clip = next;
        mirrored = !next.twoHanded && hand == InteractionHand.OFF_HAND;
        clipStart = now;
    }

    /** The pose held when no clip is playing (null: stand plainly). */
    void idle(@Nullable SmithClip ready, InteractionHand hand) {
        idle = ready;
        idleMirrored = ready != null && !ready.twoHanded && hand == InteractionHand.OFF_HAND;
    }

    void walk(Vec3 target, int now, int ticks) {
        from = position(now);
        to = target;
        walkStart = now;
        walkTicks = Math.max(1, ticks);
    }

    void face(float degrees) {
        yaw = degrees;
    }

    void hold(ItemStack mainHand, ItemStack offHand) {
        main = mainHand.copy();
        off = offHand.copy();
    }

    ItemStack mainHand() {
        return main;
    }

    // ------------------------------------------------------------------ rendering

    private Vec3 position(double now) {
        if (walkTicks <= 0) return to;
        double t = Mth.clamp((now - walkStart) / walkTicks, 0, 1);
        return from.lerp(to, t);
    }

    @Override
    protected void renderLast(PonderLevel world, MultiBufferSource buffer, GuiGraphics graphics, float fade, float pt) {
        PonderScene scene = world.scene;
        if (scene == null) return;
        double now = scene.getCurrentTime() + pt;
        PlayerModel<AbstractClientPlayer> m = model();
        Vec3 at = position(now);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(180F - shownYaw(now)));
        pose.scale(-1F, -1F, 1F);
        pose.scale(0.9375F, 0.9375F, 0.9375F);
        pose.translate(0F, -1.501F, 0F);
        posture(m, now);
        int light = lightCoordsFromFade(fade);
        m.renderToBuffer(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        held(m, pose, buffer, HumanoidArm.RIGHT, main, light, world);
        held(m, pose, buffer, HumanoidArm.LEFT, off, light, world);
        pose.popPose();
    }

    /** Facing the way it walks while walking (Minecraft's yaw: 0 is south), else the way it was set to face. */
    private float shownYaw(double now) {
        boolean walking = walkTicks > 0 && now - walkStart < walkTicks && from.distanceToSqr(to) > 1.0E-4;
        if (!walking) return yaw;
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    /** Default pose, a walk while moving, then the clip (or the held ready pose) at the scene's time. */
    private void posture(PlayerModel<AbstractClientPlayer> m, double now) {
        m.head.resetPose();
        m.body.resetPose();
        m.rightArm.resetPose();
        m.leftArm.resetPose();
        m.rightLeg.resetPose();
        m.leftLeg.resetPose();
        m.crouching = false;
        m.young = false;
        boolean walking = walkTicks > 0 && now - walkStart < walkTicks;
        if (walking) {
            double walked = from.distanceTo(to) * Mth.clamp((now - walkStart) / walkTicks, 0, 1);
            float swing = (float) (walked * 4.0);
            m.rightLeg.xRot = Mth.cos(swing * 0.6662F) * 1.1F;
            m.leftLeg.xRot = Mth.cos(swing * 0.6662F + Mth.PI) * 1.1F;
            m.rightArm.xRot = Mth.cos(swing * 0.6662F + Mth.PI) * 0.7F;
            m.leftArm.xRot = Mth.cos(swing * 0.6662F) * 0.7F;
        }
        SmithClip playing = clip;
        boolean mirror = mirrored;
        double elapsed = now - clipStart;
        if (playing != null && !playing.loop && elapsed >= playing.length + 2) playing = null;
        int start = clipStart;
        if (playing == null && idle != null && !walking) {
            playing = idle;
            mirror = idleMirrored;
            start = 0;
        }
        if (playing != null) ActorPoses.driver().sample(m, playing, mirror, now - start, ClientConfig.reducedWorkAnimations());
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** A held tool, placed as the vanilla held-item layer places it; tongs with work in them close on it. */
    private static void held(PlayerModel<AbstractClientPlayer> m, PoseStack pose, MultiBufferSource buffer, HumanoidArm arm, ItemStack stack,
                             int light, PonderLevel world) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        m.translateToHand(arm, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90F));
        pose.mulPose(Axis.YP.rotationDegrees(180F));
        boolean left = arm == HumanoidArm.LEFT;
        pose.translate((left ? -1F : 1F) / 16F, 0.125F, -0.625F);
        ItemDisplayContext context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        Runnable draw = () -> Minecraft.getInstance().getItemRenderer().renderStatic(null, stack, context, left, pose, buffer, world, light,
                OverlayTexture.NO_OVERLAY, 0);
        if (stack.getItem() instanceof SmithingTongsItem && WorkpieceCodec.isHolding(stack)) ToolRenderContext.withRig(0F, draw);
        else draw.run();
        pose.popPose();
    }

    private static PlayerModel<AbstractClientPlayer> model() {
        if (model == null) model = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        return model;
    }

    /** A resource reload rebakes model layers: the actor's model is built again on next use. */
    static void reload() {
        model = null;
    }
}
