package com.otectus.immersivesmithing.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivesmithing.block.SmithsGrindstoneBlock;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.client.work.WorkEffects;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.StationLayout;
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

/**
 * The grinding wheel (a GeckoLib assembly that turns with the grindstone's synchronised wheel angle, only while an accepted
 * edge is held to it, {@code client.presentation.geo.StationRigs}) and the piece: resting on the base, or held with its edge
 * on the top of the wheel during a pass, moving between the two over a few ticks instead of jumping.
 */
public class SmithsGrindstoneRenderer implements BlockEntityRenderer<SmithsGrindstoneBlockEntity> {
    /** Ticks the piece takes to travel from the rest to the wheel's top. */
    private static final float CONTACT_TICKS = 5F;
    private final ItemRenderer itemRenderer;
    private final com.otectus.immersivesmithing.client.presentation.geo.StationRigRenderer<SmithsGrindstoneBlockEntity> wheel =
            new com.otectus.immersivesmithing.client.presentation.geo.StationRigRenderer<>(
                    com.otectus.immersivesmithing.client.presentation.geo.StationRigs.GRINDSTONE);

    public SmithsGrindstoneRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public int getViewDistance() { return 48; }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SmithsGrindstoneBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1.0, 1.5, 1.0);
    }

    @Override
    public void render(SmithsGrindstoneBlockEntity stone, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        WorkEffects.seen(stone);
        BlockState state = stone.getBlockState();
        Direction facing = state.getBlock() instanceof SmithsGrindstoneBlock ? state.getValue(SmithsGrindstoneBlock.FACING) : Direction.NORTH;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(StationLayout.yaw(facing)));
        pose.translate(-0.5, 0, -0.5);
        wheel.renderInStationFrame(stone, partialTick, pose, buffers, light, overlay);
        ItemStack piece = stone.piece();
        if (!piece.isEmpty()) {
            pose.pushPose();
            // Rest (0) to edge on the wheel (1), over a few ticks of accepted contact; back at once when contact ends.
            float t = stone.contact() != null ? Math.min(1F, (stone.contactTicks() + partialTick) / CONTACT_TICKS) : 0F;
            if (ClientConfig.reducedStationMotion()) t = stone.contact() != null ? 1F : 0F;
            float e = t * t * (3F - 2F * t);
            float settle = ClientConfig.reducedStationMotion() || t < 1F ? 0F : 3F * Mth.sin(stone.clock() * 0.6F);
            pose.translate(Mth.lerp(e, (float) StationLayout.GRINDSTONE_REST.x, (float) StationLayout.WHEEL_CONTACT.x),
                    Mth.lerp(e, (float) StationLayout.GRINDSTONE_REST.y + 0.01F, (float) StationLayout.WHEEL_CONTACT.y + 0.012F),
                    Mth.lerp(e, (float) StationLayout.GRINDSTONE_REST.z, (float) StationLayout.WHEEL_CONTACT.z));
            // Lying flat on the rest; edge to the top of the wheel, blade angled away from the smith, during a pass.
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(e, 90F, 74F)));
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(e, 45F, -45F + settle)));
            pose.scale(0.5F, 0.5F, 0.5F);
            itemRenderer.renderStatic(piece, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, stone.getLevel(),
                    (int) stone.getBlockPos().asLong());
            pose.popPose();
        }
        pose.popPose();
    }
}
