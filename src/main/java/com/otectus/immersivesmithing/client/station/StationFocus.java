package com.otectus.immersivesmithing.client.station;

import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the rest of the client asks of the work view ({@link WorkView}): whether and where the local player works, the part
 * they aim at, and the ways in and out. A use of a station that asks for hands-on work (the tool the station wants, see
 * {@code WorldViewInput.focusWanted}) and the Work at station key ask for the view; World view never opens one.
 */
public final class StationFocus {

    /**
     * Asks for the work view of the station hit (a use that asks for hands-on work, or the Work at station key); true when it
     * was asked for, and it opens when the server answers. False when no view can be had from here (no scene, out of reach,
     * no room, no camera): a use then goes on as in World view.
     */
    public static boolean request(BlockHitResult hit) {
        return WorkView.request(hit.getBlockPos());
    }

    /** The server's answer about the work view at {@code pos} (the {@code FocusPacket}). */
    public static void answer(boolean open, BlockPos pos) {
        WorkView.answer(open, pos);
    }

    /** Whether the local player works at a station's view now (the camera may still be on its way). */
    public static boolean active() {
        return WorkView.station() != null;
    }

    /** Whether the camera is at, or flying to or from, a work view. */
    public static boolean anyStation() {
        return WorkView.overridesView();
    }

    /** Whether a screen is the work view's. */
    public static boolean isStationScreen(@Nullable Screen screen) {
        return screen instanceof WorkScreen;
    }

    /**
     * Whether the work view works: the server holds the station for the smith and the camera has flown in (or over). Actions
     * wait for it, so nothing is aimed through a camera still in flight.
     */
    public static boolean ready() {
        return WorkView.ready();
    }

    /** Whether the local player works at the station at {@code pos} now. */
    public static boolean focusedOn(BlockPos pos) {
        WorkView.Station station = WorkView.station();
        return station != null && station.pos.equals(pos);
    }

    /** How many rows of tools show over the hotbar at the station worked at; text at the bottom of the view stays above them. */
    public static int toolRows() {
        WorkView.Station station = WorkView.station();
        Minecraft mc = Minecraft.getInstance();
        return station == null || mc.player == null ? 0 : WorkScreen.toolRows(mc.player.getInventory(), station.kind);
    }

    /** The station worked at, or null. */
    @Nullable
    public static BlockPos pos() {
        WorkView.Station station = WorkView.station();
        return station != null ? station.pos : null;
    }

    /** The kind of station worked at, or null. */
    @Nullable
    public static WorkLeases.Station kind() {
        WorkView.Station station = WorkView.station();
        return station != null ? station.kind : null;
    }

    /** The part the player aims at (pointer) or has selected (keyboard) in the work view at {@code pos}, or null. */
    @Nullable
    public static WorkTargets.Target target(BlockPos pos) {
        WorkView.Station station = WorkView.station();
        return station != null && station.pos.equals(pos) ? station.controls.current() : null;
    }

    /**
     * The item the pointer is over in the work view, as over a slot: one the station shows (its item zone), a tool on the
     * hotbar or over it; empty elsewhere. For recipe viewers.
     */
    public static ItemStack pointedItem() {
        if (!(Minecraft.getInstance().screen instanceof WorkScreen screen) || !active()) return ItemStack.EMPTY;
        double[] p = WorkScreen.pointer();
        return screen.itemAt(p[0], p[1]);
    }

    /** Leaves the work view (as Escape does); the camera flies back. A screen open over it stays. */
    public static void leave() {
        WorkView.leave();
    }

    /** Test seam: selects a part of the work view as the keyboard does (index into {@link WorkTargets#list}). */
    public static boolean select(int index) {
        StationControls controls = WorkView.controls();
        return controls != null && controls.select(index);
    }

    /** The close-up the camera is at (or flies to) at the station worked at, such as the anvil's {@code fitting}; null for its shot. */
    @Nullable
    public static String glance() {
        WorkView.Station station = WorkView.station();
        return station != null ? station.glance : null;
    }

    /** Test seam: how far the camera has come on its way in or over to the station worked at (1 there). */
    public static float arrival() {
        return WorkView.arrival();
    }

    /** Test seam: where a point of the world was on the screen in the last frame, in GUI pixels, or null behind the camera. */
    @Nullable
    public static double[] toScreen(Vec3 world) {
        return ViewRay.toScreen(world);
    }

    /** Test seam: whether the view leaves this entity undrawn, as it stands between the camera and the work. */
    public static boolean hidesInTheWay(net.minecraft.world.entity.Entity entity) {
        return WorkView.inTheWay(entity, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
    }

    /** Test seam: the station beside the one worked at that a movement key towards {@code side} goes over to, or null. */
    @Nullable
    public static BlockPos neighbor(String side) {
        return WorkView.neighbor(WorkView.Side.valueOf(side));
    }

    private StationFocus() {}
}
