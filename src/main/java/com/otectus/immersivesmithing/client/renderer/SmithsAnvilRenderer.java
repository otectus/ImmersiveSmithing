package com.otectus.immersivesmithing.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.block.SmithsAnvilBlock;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.client.station.SeeThrough;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.client.work.BladeWorkpieceModel;
import com.otectus.immersivesmithing.client.work.HeatColors;
import com.otectus.immersivesmithing.client.work.SceneTools;
import com.otectus.immersivesmithing.client.work.WorkEffects;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.client.work.WorkpieceRenderer;
import com.otectus.immersivesmithing.client.work.WorkpieceShape;
import com.otectus.immersivesmithing.client.work.WorkpieceVisuals;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The anvil's face: the piece as it is being worked (its shape from the shared work geometry, glowing by zone, chalk guides
 * for the smith working it), the reserved components on the fitting tray and fitted ones in their sockets, the finished
 * piece waiting to be collected (its real item model), and, for the focused smith only, their hammer at the work (the
 * work rig: the 3D tool on the authored swing curve, {@code SceneTools}). The anvil itself never moves. When the piece is
 * turned over it rolls over about its length, and a component that was just fitted travels from the tray to its socket,
 * over a few ticks ({@code StationVisuals}); the state they show changed at once.
 */
public class SmithsAnvilRenderer implements BlockEntityRenderer<SmithsAnvilBlockEntity> {
    /** The size of a component in its socket. */
    private static final float SEATED = 0.3F;
    private final ItemRenderer itemRenderer;

    public SmithsAnvilRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public int getViewDistance() { return 48; }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SmithsAnvilBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1.0, 1.5, 1.0);
    }

    @Override
    public void render(SmithsAnvilBlockEntity anvil, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = anvil.getBlockState();
        Direction facing = state.getBlock() instanceof SmithsAnvilBlock ? state.getValue(SmithsAnvilBlock.FACING) : Direction.NORTH;
        WorkEffects.seen(anvil);
        boolean world = com.otectus.immersivesmithing.client.presentation.PresentationClock.isWorld(anvil.getLevel());
        double now = com.otectus.immersivesmithing.client.presentation.PresentationClock.ticks(anvil.getLevel(), partialTick);
        if (anvil.hasOutput()) renderOutput(anvil, anvil.output(), facing, pose, buffers, light);
        WorkpieceData piece = anvil.workpiece();
        if (piece != null) {
            ProcessState p = piece.process();
            WorkpieceShape shape = WorkpieceShape.of(piece);
            BladeWorkpieceModel blade = BladeWorkpieceModel.get(piece.target(), shape.visual);
            boolean focused = world && StationFocus.focusedOn(anvil.getBlockPos());
            WorkTargets.Target target = world ? StationFocus.target(anvil.getBlockPos()) : null;
            float flip = com.otectus.immersivesmithing.client.presentation.StationVisuals.flip(anvil, piece, p.flipped, now);
            if (ClientConfig.reducedStationMotion()) flip = 1F;
            int hover = target != null && target.kind() == WorkTargets.Kind.OPERATION ? target.index() : -1;
            boolean guides = ClientConfig.get(ClientConfig.SHOW_WORK_GUIDES) && (focused || p.stage.shapeable());
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(StationLayout.yaw(facing)));
            pose.translate(-0.5, 0, -0.5);
            pose.pushPose();
            pose.translate(StationLayout.ANVIL_WORK_CENTER.x, StationLayout.ANVIL_FACE + 0.002, StationLayout.ANVIL_WORK_CENTER.z);
            pose.mulPose(Axis.YP.rotationDegrees(90F));
            if (flip < 1F) {
                // Turned over: the piece rolls a half turn about its length, lifting clear of the face mid-turn.
                float e = flip * flip * (3F - 2F * flip);
                float half = shape.maxThickness() * 0.5F;
                pose.translate(0, half + Mth.sin(e * Mth.PI) * 0.07F, 0);
                pose.mulPose(Axis.XP.rotationDegrees(180F * (1F - e)));
                pose.translate(0, -half, 0);
            }
            if (blade != null && (p.allComplete() || p.stage.quenched())) {
                blade.render(pose, buffers, shape.visual, p, anvil.currentHeat(), HeatColors.coldColor(piece.family().getPath()), light);
            } else {
                WorkpieceRenderer.render(pose, buffers, shape, anvil.currentHeat(), HeatColors.coldColor(piece.family().getPath()), light,
                        p.stage.shapeable() ? p : null, hover, guides && p.stage.shapeable());
            }
            pose.popPose();
            if (!p.sockets.isEmpty()) renderComponents(anvil, piece, p, shape, blade != null, guides, target, now, pose, buffers, light);
            pose.popPose();
        }
        if (world && StationFocus.focusedOn(anvil.getBlockPos())) {
            pose.pushPose();
            SceneTools.renderHammer(pose, buffers, anvil.getBlockPos(), light);
            pose.popPose();
        }
    }

    /**
     * Unfitted components wait on the tray beside the work; fitted ones sit in their sockets on the piece. For the smith
     * fitting them (with the work guides on), each one waiting also shows see-through in its socket, where it goes.
     */
    private void renderComponents(SmithsAnvilBlockEntity anvil, WorkpieceData piece, ProcessState p, WorkpieceShape shape, boolean blade,
                                  boolean guides, @Nullable WorkTargets.Target target, double now, PoseStack pose,
                                  MultiBufferSource buffers, int light) {
        boolean quenched = p.stage.quenched();
        int waiting = 0;
        int attached = 0, newest = -1;
        for (int i = 0; i < p.sockets.size(); i++) if (p.sockets.get(i).attached()) {
            attached++;
            newest = i;
        }
        float seat = com.otectus.immersivesmithing.client.presentation.StationVisuals.fit(anvil, piece, attached, newest, now);
        int seating = seat < 1F && !ClientConfig.reducedStationMotion()
                ? com.otectus.immersivesmithing.client.presentation.StationVisuals.fitIndex(anvil) : -1;
        for (int i = 0; i < p.sockets.size(); i++) {
            ProcessState.Socket s = p.sockets.get(i);
            ItemStack shown = s.display();
            if (shown.isEmpty()) continue;
            // These components are already represented by the blade's own fitted grip/guard pixels.
            boolean grip = s.name().equals("grip") || s.name().equals("haft") || s.name().equals("strap");
            if (blade && s.attached() && (grip || s.name().equals("guard"))) continue;
            float[] uv = shape.visual.socket(s.name(), i);
            Vec3 socket = WorkTargets.pieceToAnvil(shape.point(uv[0], WorkpieceShape.visibleV(uv[1], p.flipped)));
            float seatedYaw = grip ? 90F : 0F;
            Vec3 at;
            float yaw;
            if (s.attached()) {
                at = socket;
                yaw = seatedYaw;
                if (i == seating) {
                    // Just fitted: it travels from the tray to its socket in a low arc, then seats.
                    float e = seat * seat * (3F - 2F * seat);
                    at = StationLayout.ANVIL_SUPPLY.add(0, 0.004, 0).lerp(at, e).add(0, Mth.sin(e * Mth.PI) * 0.09, 0);
                    yaw = Mth.lerp(e, 90F, yaw);
                }
            } else {
                // A blade's tang reaches over the supply strip. Keep its waiting grip alongside it, in view.
                at = StationLayout.ANVIL_SUPPLY.add((blade ? 0.18 : 0) + (waiting - (p.socketsLeft() - 1) / 2.0) * 0.14, 0.004, 0);
                waiting++;
                yaw = 90F;
            }
            float scale = s.attached() ? SEATED : 0.22F;
            if (!s.attached() && quenched && ClientConfig.get(ClientConfig.SHOW_WORK_GUIDES)) {
                // The component that fits next lifts slightly: the cue for what the next action uses.
                scale *= 1.0F + 0.08F * Mth.sin((anvil.clock() % 40) / 40F * Mth.TWO_PI);
            }
            renderComponent(anvil, shown, i, at, yaw, scale, pose, buffers, light, 1F);
            if (!s.attached() && quenched && guides) {
                boolean aimed = target != null && target.kind() == WorkTargets.Kind.SOCKET && target.index() == i;
                renderComponent(anvil, shown, i, socket, seatedYaw, SEATED, pose, buffers, light, aimed ? 0.6F : 0.35F);
            }
        }
    }

    /** A component lying at {@code at}; below an {@code opacity} of 1 it is only a hint of where it goes ({@link SeeThrough}). */
    private void renderComponent(SmithsAnvilBlockEntity anvil, ItemStack shown, int seed, Vec3 at, float yaw, float scale, PoseStack pose,
                                 MultiBufferSource buffers, int light, float opacity) {
        pose.pushPose();
        pose.translate(at.x, at.y + 0.01, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-90F));
        pose.mulPose(Axis.ZP.rotationDegrees(-45F));
        pose.scale(scale, scale, scale);
        if (opacity < 1F) SeeThrough.renderItem(itemRenderer, shown, pose, buffers, light, anvil.getLevel(), seed, opacity);
        else itemRenderer.renderStatic(shown, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, anvil.getLevel(), seed);
        pose.popPose();
    }

    /** The finished piece: its own item model, lying on the face. */
    private void renderOutput(SmithsAnvilBlockEntity anvil, ItemStack output, Direction facing, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(StationLayout.yaw(facing)));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(StationLayout.ANVIL_WORK_CENTER.x, StationLayout.ANVIL_FACE + 0.002, StationLayout.ANVIL_WORK_CENTER.z);
        pose.mulPose(Axis.YP.rotationDegrees(90F));
        var visual = WorkpieceVisuals.get(anvil.outputVisual());
        BladeWorkpieceModel blade = BladeWorkpieceModel.get(output, visual);
        if (blade != null) {
            blade.pose(pose, visual.length(), anvil.outputFlipped());
        } else {
            pose.translate(0, 0.03, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90F));
            pose.mulPose(Axis.ZP.rotationDegrees(-45F));
            pose.scale(0.55F, 0.55F, 0.55F);
        }
        itemRenderer.renderStatic(output, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, anvil.getLevel(),
                (int) anvil.getBlockPos().asLong());
        pose.popPose();
    }
}
