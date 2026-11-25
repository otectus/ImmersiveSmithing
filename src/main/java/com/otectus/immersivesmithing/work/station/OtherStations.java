package com.otectus.immersivesmithing.work.station;

import com.otectus.immersivesmithing.work.WorkLeases;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Hears players start to work at any Diegesis station of another mod: a smith who does has left the smithing station they
 * held in World view, so it is free at once and nobody sees them standing ready there. (A work view ends by itself: the
 * library closes the station left before it opens the next.) It only listens; what happens at those stations is their own.
 */
final class OtherStations implements StationListener {
    @Override
    public void onOpen(StationContext station, Player player) {
        if (player instanceof ServerPlayer smith && SmithingStations.kindOf(station.type().id()) == null) WorkLeases.release(smith, null);
    }
}
