package com.otectus.immersivesmithing.client.station;

import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Runs beside every other mod's Diegesis station, where the HUD and with it the World-view readout are gone: a smith who goes
 * over to a crafting table or a stove beside the forge still sees what goes on at the smithing station they left (the billet's
 * heat, a piece cooling on the anvil or lying in the water), and hears it on arriving with a narrator. It reads and shows; the
 * station it runs beside keeps its looks, its input and its rules.
 */
final class AwayFromWork implements StationBehavior {
    /** How far from the smith the work they left is still shown, in blocks: the neighbours of a workshop, not of a village. */
    private static final double SHOWN_WITHIN = 8;
    /** Beside Smithing's own stations: nothing. */
    private static final StationBehavior NONE = new StationBehavior() {};

    /** The other mod's station the local player works at now, from its opening to its closing. */
    @Nullable
    private static StationView here;

    static StationBehavior beside(StationView view) {
        return SmithingStations.kindOf(view.type().id()) == null ? new AwayFromWork() : NONE;
    }

    /** Leaving the world: Diegesis drops its stations without closing them. */
    static void forget() {
        here = null;
    }

    @Override
    public void onOpen(StationView view) {
        here = view;
        Minecraft mc = Minecraft.getInstance();
        BlockPos work = work(mc);
        if (work != null && mc.getNarrator().isActive()) mc.getNarrator().sayNow(WorkHud.narrationAway(mc.level, work, kind(mc, work)));
    }

    @Override
    public void onClose(StationView view) {
        if (here == view) here = null;
    }

    /** The smithing station whose work is shown now, or null: none was left, or nothing goes on there. */
    @Nullable
    static BlockPos work(Minecraft mc) {
        if (here == null || !here.isFocused() || mc.level == null || mc.player == null || !ClientConfig.get(ClientConfig.AWAY_STATUS)) return null;
        BlockPos pos = StationFocus.lastWorked();
        if (pos == null || mc.player.distanceToSqr(pos.getCenter()) > SHOWN_WITHIN * SHOWN_WITHIN) return null;
        return kind(mc, pos) != null && WorkHud.goesOn(mc.level.getBlockEntity(pos)) ? pos : null;
    }

    static void render(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos work = work(mc);
        if (work != null) WorkHud.renderAway(g, mc.font, mc.level, work, kind(mc, work), width, height);
    }

    @Nullable
    private static WorkLeases.Station kind(Minecraft mc, BlockPos pos) {
        BlockEntity be = mc.level == null ? null : mc.level.getBlockEntity(pos);
        return SmithingActionService.stationOf(be);
    }
}
