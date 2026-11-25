package com.otectus.immersivesmithing.work.station;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What Diegesis asks the server about a smithing station in use. Opening a station takes the smith's work lease there (the
 * open condition admitted them a moment before, {@link SmithingStations}), closing it (Escape, the inventory key, going over
 * to a neighbour, walking off, logging out) gives it back, and the lease is kept alive while the smith works. Everything else
 * is refused: the library has no slots, controls or custom actions here, so it offers no second path to the work, whose
 * actions arrive on Smithing's own channel and are checked against the same lease. Ending a lease on the server for any other
 * reason (damage, the station gone, an idle hold) ends the view too ({@link WorkLeases}). Effects a client shares through the
 * library are only a look the library passes on to the players around; nothing here hears them.
 */
final class SmithingStationLogic implements StationLogic {
    private final WorkLeases.Station kind;

    SmithingStationLogic(WorkLeases.Station kind) {
        this.kind = kind;
    }

    @Override
    public void onOpen(StationContext station, Player player) {
        if (!(player instanceof ServerPlayer smith)) return;
        BlockPos pos = station.pos().immutable();
        if (WorkLeases.admits(smith, pos, kind) && WorkLeases.acquire(smith, pos, kind, true) != null) return;
        // Something changed between the admission and here. Diegesis is still opening the station: the smith leaves it once
        // that is done.
        smith.server.tell(new TickTask(smith.server.getTickCount(), () -> {
            try {
                SmithingStations.leave(smith, pos);
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.error("Could not end the refused work view at {}", pos, e);
            }
        }));
    }

    @Override
    public void onClose(StationContext station, Player player) {
        if (player instanceof ServerPlayer sp) WorkLeases.endFocus(sp, station.pos());
    }

    @Override
    public void tick(StationContext station) {
        for (Player player : station.users()) {
            if (player instanceof ServerPlayer sp) WorkLeases.keepAlive(sp, station.pos());
        }
    }

    @Override
    public boolean mayPlace(StationContext station, Player player, SlotRef slot, ItemStack stack) {
        return false;
    }

    @Override
    public boolean mayTake(StationContext station, Player player, SlotRef slot) {
        return false;
    }

    @Override
    public void onCustomAction(StationContext station, Player player, String action, CompoundTag data) {
        // Not used: Smithing's own channel carries every action, validated against the lease.
    }
}
