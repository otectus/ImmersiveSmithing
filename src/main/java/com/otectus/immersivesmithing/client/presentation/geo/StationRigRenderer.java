package com.otectus.immersivesmithing.client.presentation.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Draws a station's GeckoLib assembly inside the station renderer's own frame. The station renderer has already turned the
 * pose into the north-facing station layout ({@code StationLayout}); this renderer therefore applies no facing of its own,
 * so the facing is applied exactly once and every part lines up with the baked shell, the procedural workpiece and the
 * contact points in all four facings. A rig that fails to render (a broken resource pack) is reported once and skipped:
 * the station, its contents and its work stay visible.
 */
public class StationRigRenderer<T extends BlockEntity & GeoAnimatable> extends GeoBlockRenderer<T> {
    private boolean failed;

    public StationRigRenderer(StationRigModel<T> model) {
        super(model);
    }

    /** The station renderer turned the frame already: no second facing rotation here. */
    @Override
    protected Direction getFacing(T animatable) {
        return Direction.NORTH;
    }

    /** Never only the position: a tutorial's station can stand at the same coordinates as a real one. */
    @Override
    public long getInstanceId(T animatable) {
        return animatable.getBlockPos().asLong() * 31L + System.identityHashCode(animatable.getLevel());
    }

    /** Draws the assembly with {@code pose} in the station's block-local, north-facing frame (origin at the block corner). */
    public void renderInStationFrame(T station, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (failed) return;
        if (software.bernie.geckolib.cache.GeckoLibCache.getBakedModels().get(getGeoModel().getModelResource(station)) == null) {
            failed = true;
            ImmersiveSmithing.LOGGER.error("The GeckoLib model {} is missing; that station's moving parts stay hidden, its work is unaffected",
                    getGeoModel().getModelResource(station));
            return;
        }
        try {
            render(station, partialTick, pose, buffers, light, overlay);
        } catch (RuntimeException e) {
            failed = true;
            ImmersiveSmithing.LOGGER.error("The GeckoLib assembly of {} could not be drawn and is left out; the station still works",
                    station.getType(), e);
        }
    }

    /** After a resource reload a rig is tried again. */
    public void reset() {
        failed = false;
    }
}
