package com.otectus.immersivesmithing.client.station;

import com.pockyl.diegesis.api.client.DiegesisClient;
import net.minecraft.client.renderer.MultiBufferSource;

/** Draws what is not there yet, see-through, as Diegesis shows what goes into an empty slot of its own. */
public final class SeeThrough {

    /** Buffers for an item drawn at {@code opacity} (0 to 1), whatever its model is drawn with. */
    public static MultiBufferSource faded(MultiBufferSource buffers, float opacity) {
        return DiegesisClient.tinted(buffers, Math.round(opacity * 255F) << 24 | 0xFFFFFF);
    }

    private SeeThrough() {}
}
