package com.otectus.immersivesmithing.client.station;

import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The client's side of a smithing station's work view, which is a Diegesis station: what the local player works at, the
 * part they aim at, and the ways in and out.
 *
 * <p>Diegesis opens a station only from the player's own use of its block. A use that asks for hands-on work (the tool the
 * station wants, see {@code WorldViewInput.focusWanted}) or the focus key marks the station as expected for a moment and
 * lets the use reach Diegesis, whose open condition asks {@link #gate}; going over to a neighbouring station is allowed
 * while the player already works at one. World view never opens a view.</p>
 */
public final class StationFocus {
    /** How long a use that asked for a work view may take to reach Diegesis. */
    private static final long EXPECT_MS = 1000;

    @Nullable
    private static BlockPos expected;
    private static long expectedUntil;

    /** The open condition of the smithing stations on this client ({@link SmithingStations.ClientGate}). */
    static boolean gate(Player player, BlockPos pos) {
        if (ClientConfig.get(ClientConfig.CAMERA_MODE) == ClientConfig.CameraMode.WORLD) return false;
        if (pos.equals(expected) && Util.getMillis() < expectedUntil) return true;
        // Going over from the station worked at (this mod's or another's) to a smithing station beside it, never while
        // another screen (the pattern book) lies over the view: the pointer resting at an edge there is not meant for it.
        Minecraft mc = Minecraft.getInstance();
        return DiegesisClient.isFocused() && mc.screen != null && DiegesisClient.isStationScreen(mc.screen);
    }

    /** The next use of the station at {@code pos} opens its work view. */
    public static void expect(BlockPos pos) {
        expected = pos.immutable();
        expectedUntil = Util.getMillis() + EXPECT_MS;
    }

    static void clearExpected() {
        expected = null;
    }

    /**
     * Opens the work view of the station the player looks at, as using it would (the focus key). The use is made only
     * where Diegesis would take it as far as this client can tell (a smithing station within reach, no station worked at
     * already); true when the view is opening.
     */
    public static boolean request(BlockHitResult hit) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null || DiegesisClient.isFocused() || player.isSpectator()) return false;
        BlockPos pos = hit.getBlockPos();
        WorkLeases.Station kind = SmithingActionService.stationOf(mc.level.getBlockEntity(pos));
        if (kind == null || SmithingStations.type(kind) == null) return false;
        if (player.getEyePosition().distanceToSqr(pos.getCenter()) > SmithingStations.REACH * SmithingStations.REACH) {
            StationNotices.show(Component.translatable("message.immersive_smithing.too_far"), true);
            return false;
        }
        expect(pos);
        InteractionResult result = mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        return result.consumesAction() && DiegesisClient.isFocused();
    }

    /**
     * The behaviour of the smithing station the local player works at now, if any: the one Diegesis works at as well (its
     * reset on leaving a world or a dimension tells no behaviour).
     */
    @Nullable
    static SmithingStationBehavior focused() {
        SmithingStationBehavior behavior = SmithingStationBehavior.focused();
        if (behavior == null || !behavior.view().isFocused()) return null;
        return DiegesisClient.focusedStation().orElse(null) == behavior.view() ? behavior : null;
    }

    /** Whether the camera is at, or flying to or from, any Diegesis station (this mod's or another's). */
    public static boolean anyStation() {
        return DiegesisClient.isFocused();
    }

    /** Whether a screen is a Diegesis station's screen (the work view's, or another mod's station). */
    public static boolean isStationScreen(@Nullable net.minecraft.client.gui.screens.Screen screen) {
        return screen != null && DiegesisClient.isStationScreen(screen);
    }

    /** Whether the local player works at a smithing station's view now. */
    public static boolean active() {
        return focused() != null;
    }

    /**
     * Whether the work view has arrived: the camera has flown in (or over from a neighbour). Actions wait for it, as
     * Diegesis's own clicks do, so nothing is aimed through a camera still in flight.
     */
    public static boolean ready() {
        return active() && DiegesisClient.arrival() >= 1F && DiegesisClient.goingOver() >= 1F;
    }

    /** Whether the local player works at the station at {@code pos} now. */
    public static boolean focusedOn(BlockPos pos) {
        SmithingStationBehavior behavior = focused();
        return behavior != null && behavior.pos().equals(pos);
    }

    /**
     * How many rows of tools Diegesis shows over the hotbar at the station worked at: the station's tools in the rest of the
     * inventory and one empty square, nine to a row. Text drawn at the bottom of the work view stays above them.
     */
    public static int toolRows() {
        SmithingStationBehavior behavior = focused();
        Minecraft mc = Minecraft.getInstance();
        if (behavior == null || mc.player == null) return 1;
        var items = mc.player.getInventory().items;
        int shown = 1;
        for (int i = net.minecraft.world.entity.player.Inventory.getSelectionSize(); i < items.size(); i++) {
            if (SmithingStationBehavior.usable(behavior.kind(), items.get(i))) shown++;
        }
        return (shown + 8) / 9;
    }

    /** The station worked at, or null. */
    @Nullable
    public static BlockPos pos() {
        SmithingStationBehavior behavior = focused();
        return behavior != null ? behavior.pos() : null;
    }

    /** The kind of station worked at, or null. */
    @Nullable
    public static WorkLeases.Station kind() {
        SmithingStationBehavior behavior = focused();
        return behavior != null ? behavior.kind() : null;
    }

    /** The part the player aims at (pointer) or has selected (keyboard) in the work view at {@code pos}, or null. */
    @Nullable
    public static WorkTargets.Target target(BlockPos pos) {
        SmithingStationBehavior behavior = focused();
        return behavior != null && behavior.pos().equals(pos) ? behavior.current() : null;
    }

    /** Leaves the work view (as Escape does); the camera flies back. */
    public static void leave() {
        Minecraft mc = Minecraft.getInstance();
        if (!DiegesisClient.isFocused()) return;
        if (mc.screen != null && DiegesisClient.isStationScreen(mc.screen)) mc.screen.onClose();
        // A pattern book or Maker's Mark over the view: closing every screen leaves the station too.
        else mc.setScreen(null);
    }

    /** Test seam (the client pack test): the Diegesis view of the smithing station worked at. */
    @Nullable
    public static StationView view() {
        SmithingStationBehavior behavior = focused();
        return behavior != null ? behavior.view() : null;
    }

    /** Test seam: selects a part of the work view as the keyboard does (index into {@link WorkTargets#list}). */
    public static boolean select(int index) {
        SmithingStationBehavior behavior = focused();
        return behavior != null && behavior.select(index);
    }

    static void reset() {
        expected = null;
        SmithingStationBehavior.forget();
    }

    private StationFocus() {}
}
