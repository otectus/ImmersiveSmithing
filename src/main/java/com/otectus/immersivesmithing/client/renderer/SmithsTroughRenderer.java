package com.otectus.immersivesmithing.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.block.SmithsTroughBlock;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.work.HeatColors;
import com.otectus.immersivesmithing.client.work.WorkEffects;
import com.otectus.immersivesmithing.client.work.WorkpieceRenderer;
import com.otectus.immersivesmithing.client.work.WorkpieceShape;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.QuenchRules;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The trough's water surface (its height follows the quenches left) and a piece being quenched: held in the trough's rig
 * tongs (the 3D tongs, jaws closed on the piece's tang), lowered from above the rim through the actual waterline and kept
 * under it while it hisses, with a restrained settle. The real piece is in the trough's block entity only; the rig's tongs
 * are a drawn tool, and while they hold the piece the smith's own empty tongs are not drawn in their hand, so there is one
 * pair of tongs. When the piece is lifted out it rises clear of the water for a few ticks ({@code StationVisuals}) before
 * it shows in the smith's tongs again.
 */
public class SmithsTroughRenderer implements BlockEntityRenderer<SmithsTroughBlockEntity> {
    private static final ResourceLocation WATER = ResourceLocation.parse("block/water_still");

    public SmithsTroughRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() { return 48; }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SmithsTroughBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1.0, 1.5, 1.0);
    }

    @Override
    public void render(SmithsTroughBlockEntity trough, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        WorkEffects.seen(trough);
        float fill = trough.clientFillFraction();
        BlockState state = trough.getBlockState();
        Direction facing = state.getBlock() instanceof SmithsTroughBlock ? state.getValue(SmithsTroughBlock.FACING) : Direction.NORTH;
        float surface = surfaceHeight(fill);
        WorkpieceData piece = trough.quenchPiece();
        double now = com.otectus.immersivesmithing.client.presentation.PresentationClock.ticks(trough.getLevel(), partialTick);
        if (piece != null) {
            renderPiece(trough, piece, facing, surface, partialTick, now, pose, buffers, light);
        } else {
            WorkpieceData rising = com.otectus.immersivesmithing.client.presentation.StationVisuals.lift(trough, null, 0F, now);
            if (rising != null) renderLift(trough, rising, facing, surface, now, pose, buffers, light);
        }
        if (fill <= 0F) return;
        boolean alongX = !(state.getBlock() instanceof SmithsTroughBlock) || facing.getAxis() == Direction.Axis.Z;
        int color = trough.getLevel() != null ? BiomeColors.getAverageWaterColor(trough.getLevel(), trough.getBlockPos()) : 0x3F76E4;
        float x0 = alongX ? 2 / 16F : 4 / 16F;
        float x1 = alongX ? 14 / 16F : 12 / 16F;
        float z0 = alongX ? 4 / 16F : 2 / 16F;
        float z1 = alongX ? 12 / 16F : 14 / 16F;
        RenderUtil.horizontalQuad(pose, buffers.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS)),
                RenderUtil.sprite(WATER), x0, z0, x1, z1, surface, 0xC0000000 | (color & 0xFFFFFF), light);
    }

    private void renderPiece(SmithsTroughBlockEntity trough, WorkpieceData piece, Direction facing, float surface, float partialTick,
                             double now, PoseStack pose, MultiBufferSource buffers, int light) {
        ProcessState p = piece.process();
        float above = surface + 0.42F;
        float under = Math.max(3.4F / 16F, surface - 0.06F - 0.08F * p.profile.immersionMin() / 1000F);
        float lowering = trough.immersed() ? 1F : Math.min(1F, (trough.lowerTicks() + partialTick) / QuenchRules.BOUNDARY_TICKS);
        float eased = lowering * lowering * (3F - 2F * lowering);
        float y = above + (under - above) * eased;
        if (trough.immersed() && !com.otectus.immersivesmithing.config.ClientConfig.reducedStationMotion()) {
            // A held piece settles very slightly in the water; never enough to cross back over the waterline.
            y += 0.004F * net.minecraft.util.Mth.sin((float) now * 0.25F);
        }
        com.otectus.immersivesmithing.client.presentation.StationVisuals.lift(trough, piece, y, now);
        drawHeld(trough, piece, facing, y, pose, buffers, light);
    }

    /** A piece just lifted out: it rises from where it was held to above the rim, then the smith's tongs show it. */
    private void renderLift(SmithsTroughBlockEntity trough, WorkpieceData piece, Direction facing, float surface, double now,
                            PoseStack pose, MultiBufferSource buffers, int light) {
        float t = com.otectus.immersivesmithing.client.presentation.StationVisuals.liftProgress(trough, now);
        float e = t * t * (3F - 2F * t);
        float from = com.otectus.immersivesmithing.client.presentation.StationVisuals.of(trough).liftFromY;
        drawHeld(trough, piece, facing, from + (surface + 0.42F - from) * e, pose, buffers, light);
    }

    private void drawHeld(SmithsTroughBlockEntity trough, WorkpieceData piece, Direction facing, float y, PoseStack pose,
                          MultiBufferSource buffers, int light) {
        ProcessState p = piece.process();
        WorkpieceShape shape = WorkpieceShape.of(piece);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(StationLayout.yaw(facing)));
        pose.translate(-0.5, 0, -0.5);
        pose.pushPose();
        pose.translate(0.5, y, 0.5);
        float scale = Math.min(1F, 0.72F / Math.max(0.05F, shape.length));
        pose.scale(scale, scale, scale);
        WorkpieceRenderer.render(pose, buffers, shape, p.heat, HeatColors.coldColor(piece.family().getPath()), light, null, -1, false);
        pose.popPose();
        // The rig's tongs grip the tang end, jaws closed on the piece's thickness, and rise toward the smith's side.
        com.otectus.immersivesmithing.client.work.SceneTools.renderTongs(pose, buffers,
                0.5 - shape.length * scale / 2F + Math.min(0.1, shape.length * scale / 4F), y + shape.thickness[0] * scale / 2F, 0.5, light,
                net.minecraft.util.Mth.clamp(shape.maxThickness() * scale * 40F, 0.8F, 5F));
        pose.popPose();
    }

    public static float surfaceHeight(float fill) {
        return (float) StationLayout.troughSurface(fill);
    }
}
