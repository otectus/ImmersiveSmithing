package com.otectus.immersivesmithing.client.presentation;

import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Short presentation transitions of a station, derived from what its synchronised state did: a piece turned over, a
 * component fitted, a piece lifted out of the water. Keyed by the block entity object itself (weakly), so a tutorial's
 * station never shares a record with a real one at the same coordinates, and a replaced station starts fresh. Times are
 * presentation ticks ({@link PresentationClock}): paused with the game, or the tutorial's scene time. Nothing here
 * changes or delays the state itself; it only shapes how the change is shown, for a few ticks.
 */
public final class StationVisuals {
    /** Ticks of a turn-over, a component seating, and a piece rising out of the water. */
    public static final float FLIP_TICKS = 6F, FIT_TICKS = 6F, LIFT_TICKS = 7F;

    public static final class Visual {
        @Nullable UUID piece;
        boolean flipped;
        double flipAt = -1e9;
        int attached;
        int fitIndex = -1;
        double fitAt = -1e9;
        /** The piece last shown in the trough, and where, kept for its lift-out after the trough empties. */
        @Nullable WorkpieceData lastPiece;
        float lastY;
        double liftAt = -1e9;
        @Nullable WorkpieceData liftPiece;
        public float liftFromY;
    }

    private static final Map<BlockEntity, Visual> VISUALS = new WeakHashMap<>();

    /** Drops what was kept for the stations of one level (a tutorial level being restored or closed). */
    public static void forget(net.minecraft.world.level.Level level) {
        VISUALS.keySet().removeIf(be -> be.getLevel() == level);
    }

    public static Visual of(BlockEntity be) {
        return VISUALS.computeIfAbsent(be, b -> new Visual());
    }

    /**
     * The anvil's piece as rendered now: returns the turn-over progress (0 just turned, 1 settled), starting a new turn when
     * the same piece's face changed since the last frame.
     */
    public static float flip(BlockEntity be, @Nullable WorkpieceData piece, boolean flipped, double now) {
        Visual v = of(be);
        UUID id = piece != null ? piece.id() : null;
        if (id != null && id.equals(v.piece) && flipped != v.flipped) v.flipAt = now;
        if (id == null || !id.equals(v.piece)) v.flipAt = -1e9;
        v.piece = id;
        v.flipped = flipped;
        return progress(now - v.flipAt, FLIP_TICKS);
    }

    /** Seating progress of the component fitted last, and which socket it is (-1 none), from the attached count rising. */
    public static float fit(BlockEntity be, @Nullable WorkpieceData piece, int attached, int newestIndex, double now) {
        Visual v = of(be);
        UUID id = piece != null ? piece.id() : null;
        if (id != null && id.equals(v.piece) && attached > v.attached) {
            v.fitAt = now;
            v.fitIndex = newestIndex;
        }
        if (id == null || !id.equals(v.piece)) v.fitIndex = -1;
        v.attached = attached;
        return progress(now - v.fitAt, FIT_TICKS);
    }

    public static int fitIndex(BlockEntity be) {
        return of(be).fitIndex;
    }

    /**
     * The trough: remembers the piece in the water while it is there; when the trough empties, the remembered piece rises
     * out for {@link #LIFT_TICKS}. Returns the rising piece (or null) and its progress through {@link Visual#liftFromY}.
     */
    @Nullable
    public static WorkpieceData lift(BlockEntity be, @Nullable WorkpieceData inWater, float y, double now) {
        Visual v = of(be);
        if (inWater != null) {
            v.lastPiece = inWater;
            v.lastY = y;
            v.liftPiece = null;
            return null;
        }
        if (v.lastPiece != null) {
            v.liftPiece = v.lastPiece;
            v.liftFromY = v.lastY;
            v.liftAt = now;
            v.lastPiece = null;
        }
        if (v.liftPiece != null && now - v.liftAt >= LIFT_TICKS) v.liftPiece = null;
        return v.liftPiece;
    }

    public static float liftProgress(BlockEntity be, double now) {
        return progress(now - of(be).liftAt, LIFT_TICKS);
    }

    /** Whether a trough is still showing a lift-out (its tongs are the station rig's, not the smith's, until it ends). */
    public static boolean lifting(BlockEntity be, double now) {
        Visual v = VISUALS.get(be);
        return v != null && v.liftPiece != null && now - v.liftAt < LIFT_TICKS;
    }

    private static float progress(double elapsed, float length) {
        if (elapsed < 0 || elapsed >= length) return 1F;
        return (float) (elapsed / length);
    }

    /** A world change or resource reload: every transition ends (records of live stations start again). */
    public static void reset() {
        VISUALS.clear();
    }

    private StationVisuals() {}
}
