package com.otectus.immersivesmithing.client.presentation.geo;

import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.ThermalRules;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * The stations' GeckoLib assemblies and how each is posed from authoritative state:
 * <ul>
 *   <li><b>Forge bellows</b>: the authored {@code pump} clip, at the phase of the forge's last accepted stroke
 *       ({@code clock - lastPump}, both synchronised), so every observer, a late one included, sees the same stroke and a
 *       stroke the server refused never moves the board;</li>
 *   <li><b>Grinding wheel</b>: the grindstone's own synchronised wheel angle, which spins up while an accepted edge is on
 *       the wheel and runs down when it leaves.</li>
 * </ul>
 * The anvil and the trough have no moving mechanism of their own: their rigs are the work tools ({@link SmithingToolModel}),
 * placed by their renderers.
 */
public final class StationRigs {
    public static final StationRigModel<SmithsForgeBlockEntity> FORGE = new StationRigModel<>("forge_bellows", StationRigs::poseForge);
    public static final StationRigModel<SmithsGrindstoneBlockEntity> GRINDSTONE = new StationRigModel<>("grindstone_wheel", StationRigs::poseWheel);

    private static void poseForge(SmithsForgeBlockEntity forge, BakedGeoModel model, float partialTick) {
        GeoClip.rest(model, "root", "bellows_body", "bellows_board", "bellows_handle");
        double since = forge.clock() - forge.lastPump() + partialTick;
        if (since >= 0 && since <= ThermalRules.PUMP_COOLDOWN_TICKS) {
            GeoClip.apply(model, FORGE.animations(), "pump", since, ClientConfig.reducedStationMotion() ? 0.5F : 1F, false);
        }
    }

    private static void poseWheel(SmithsGrindstoneBlockEntity stone, BakedGeoModel model, float partialTick) {
        GeoClip.rest(model, "root", "wheel");
        float from = stone.wheelAngleO, to = stone.wheelAngle;
        if (to < from) to += 360F; // the angle wraps at a full turn; interpolate across it, not backwards
        float angle = Mth.lerp(partialTick, from, to);
        if (ClientConfig.reducedStationMotion()) angle *= 0.5F;
        float radians = angle * Mth.DEG_TO_RAD;
        model.getBone("wheel").ifPresent(bone -> bone.setRotX(bone.getRotX() + radians));
    }

    private StationRigs() {}
}
