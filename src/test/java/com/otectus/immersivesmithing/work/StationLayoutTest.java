package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.work.StationLayout.ForgePart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StationLayoutTest {
    private static final double EPS = 1.0E-6;

    private static Vec3 px(double x, double y, double z) {
        return new Vec3(x / 16.0, y / 16.0, z / 16.0);
    }

    @Test
    void horizontalFacingsRoundTripWorldAndLocalBookCoordinates() {
        BlockPos pos = new BlockPos(12, 65, -24);
        List<Vec3> locals = List.of(
                px(1.5, 14.0, 6.0),
                px(3.0, 12.0, 6.0),
                px(1.5, 14.0, 10.75),
                px(2.75, 14.0, 12.5),
                px(3.0, 10.0, 10.0),
                px(3.0, 10.0, 5.0),
                px(1.5, 14.0, 14.5),
                px(8.0, 14.0, 14.5),
                px(13.0, 12.0, 8.0)
        );
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Vec3 local : locals) {
                Vec3 world = StationLayout.toWorld(pos, facing, local.x, local.y, local.z);
                Vec3 back = StationLayout.toLocal(pos, facing, world);
                assertEquals(local.x, back.x, EPS, facing + " x round-trip for " + local);
                assertEquals(local.y, back.y, EPS, facing + " y round-trip for " + local);
                assertEquals(local.z, back.z, EPS, facing + " z round-trip for " + local);
                assertEquals(
                        StationLayout.forgePart(local),
                        StationLayout.forgePart(back),
                        facing + " forgePart round-trip for " + local
                );
            }
        }
    }

    @Test
    void forgePartRoutesBookInnerWallPinnedDrawingAndNeighbors() {
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(1.5, 14.0, 6.0)));
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(3.0, 12.0, 6.0)));
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(3.0 - 1.0E-4, 12.0, 6.0)));
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(3.0 + 1.0E-4, 12.0, 6.0)));
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(1.5, 14.0, 10.75)));
        assertEquals(ForgePart.BOOK, StationLayout.forgePart(px(2.75, 14.0, 12.5)));

        assertEquals(ForgePart.BASIN, StationLayout.forgePart(px(3.0, 10.0, 10.0)));
        assertEquals(ForgePart.TRAY, StationLayout.forgePart(px(3.0, 10.0, 5.0)));
        assertEquals(ForgePart.BASIN, StationLayout.forgePart(px(1.5, 14.0, 14.5)));
        assertEquals(ForgePart.BASIN, StationLayout.forgePart(px(8.0, 14.0, 14.5)));
        assertEquals(ForgePart.SUPPLY, StationLayout.forgePart(px(13.0, 12.0, 8.0)));
    }
}
