package com.otectus.immersivesmithing.work;

/**
 * Every intent a client may report for station work. The same actions come from the focused work view and from World view;
 * the server re-validates each against the station, the piece, the tool and the smith. None of them carries an item, a
 * score, a temperature or a result. {@link #FOCUS} and {@link #RELEASE} open and leave the work view ({@link WorkViews}).
 * The ids are the ordinals: a change here is a protocol change.
 */
public enum WorkAction {
    /** One stroke of the forge's bellows. */
    PUMP,
    /** Move the billet along the tray; target = position, or -1 for the next one. */
    TURN,
    /** Commit the pinned plan: reserve metal, escrow components, cast the billet. */
    COMMIT,
    /** Draw the billet out with tongs. */
    DRAW,
    /** Cancel an undrawn job: release the metal, refund the components. */
    CANCEL_JOB,
    /** Lay the piece in the tongs on the forge's reheat rest. */
    REST_PLACE,
    /** Take the piece from the reheat rest with tongs. */
    REST_TAKE,
    /** Open the forge's pattern book. */
    BOOK,
    /** One hammer blow; target = operation index (or -1 to resolve from u, v). */
    STRIKE,
    /** Turn the piece over on the anvil. */
    FLIP,
    /** Fit a reserved component; target = socket index (or -1 for the next one). */
    FIT,
    /** Collect the finished piece from the anvil. */
    COLLECT,
    /** Take the piece off the anvil with tongs. */
    TAKE_PIECE,
    /** Put the piece in the tongs on the anvil. */
    PLACE_PIECE,
    /** Lower the piece in the tongs into the trough. */
    LOWER,
    /** Lift the piece out of the trough. */
    LIFT,
    /** Hold the edge to the turning wheel (sent again while held). */
    GRIND_HOLD,
    /** Lift the edge away from the wheel. */
    GRIND_STOP,
    /** Choose the refinement aspect; target 0 durability, 1 efficacy. */
    GRIND_ASPECT,
    /** Take the piece off the grindstone. */
    GRIND_TAKE,
    /**
     * Ask to work at the station in its work view, or go over to it from the one worked at: if the smith is admitted the lease
     * is taken and the view opens; sent again while it stays open, it keeps the lease alive.
     */
    FOCUS,
    /** Leave the work view; the work itself stays where it is. */
    RELEASE;

    private static final WorkAction[] VALUES = values();

    public static WorkAction byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : null;
    }

    /** Flags carried with an action. */
    public static final int HEAVY = 1;
    public static final int HAND_MAIN = 1 << 1;
    public static final int HAND_OFF = 1 << 2;

    public static int handFlag(@org.jetbrains.annotations.Nullable net.minecraft.world.InteractionHand hand) {
        if (hand == net.minecraft.world.InteractionHand.MAIN_HAND) return HAND_MAIN;
        if (hand == net.minecraft.world.InteractionHand.OFF_HAND) return HAND_OFF;
        return 0;
    }

    @org.jetbrains.annotations.Nullable
    public static net.minecraft.world.InteractionHand preferredHand(int flags) {
        if ((flags & HAND_MAIN) != 0) return net.minecraft.world.InteractionHand.MAIN_HAND;
        if ((flags & HAND_OFF) != 0) return net.minecraft.world.InteractionHand.OFF_HAND;
        return null;
    }
}
