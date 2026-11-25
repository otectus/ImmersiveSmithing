package com.otectus.immersivesmithing.work.station;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The adapter between Immersive Smithing and Diegesis on the common side: the forge, anvil, trough and grindstone as
 * Diegesis stations. Diegesis owns the focused work view (the camera's flight to the station and back, the station screen,
 * going over to a neighbouring station, clearing the view, the HUD and the hotbar while working); Immersive Smithing owns
 * everything that changes a station or an item. The stations therefore declare no slots, tanks, controls or outputs: every
 * item move, blow and stroke is a Smithing action ({@code WorkActionPacket} into {@code SmithingActionService}), validated
 * against the work lease that opening a station takes ({@link SmithingStationLogic}).
 *
 * <p>Diegesis opens a station only from the client's own use of its block. On the client the {@link ClientGate} decides
 * (the client layer sets it: a use that asks for hands-on work, the focus key, or going over from a station already worked
 * at). On the server the condition is Smithing's own admission ({@link WorkLeases#admits}: reach, sight, one smith a
 * station, protection), asked before the library opens anything, so a refused smith is told why and other mods listening to
 * the station never hear of them; {@link SmithingStationLogic} then takes the lease.</p>
 *
 * <p>All Diegesis types stay behind this package and {@code client/station}; block entities and saved data never refer
 * to the library.</p>
 */
public final class SmithingStations {
    /** Reach from the eyes to the block centre, as Diegesis measures it: the server config's default station distance. */
    public static final double REACH = 6.0;

    /** Decides on the client whether a use of the station at {@code pos} by the local player opens its work view. */
    @FunctionalInterface
    public interface ClientGate {
        boolean opens(Player player, BlockPos pos);
    }

    private static final Map<WorkLeases.Station, StationType> TYPES = new EnumMap<>(WorkLeases.Station.class);
    private static volatile ClientGate clientGate = (player, pos) -> false;

    /** Registers the four stations with Diegesis and listens to everyone else's; from the mod constructor, the same on both sides. */
    public static void register() {
        TYPES.put(WorkLeases.Station.FORGE, station(WorkLeases.Station.FORGE, "smiths_forge", ModBlocks.SMITHS_FORGE));
        TYPES.put(WorkLeases.Station.ANVIL, station(WorkLeases.Station.ANVIL, "smiths_anvil", ModBlocks.SMITHS_ANVIL));
        TYPES.put(WorkLeases.Station.TROUGH, station(WorkLeases.Station.TROUGH, "smiths_trough", ModBlocks.SMITHS_TROUGH));
        TYPES.put(WorkLeases.Station.GRINDSTONE, station(WorkLeases.Station.GRINDSTONE, "smiths_grindstone", ModBlocks.SMITHS_GRINDSTONE));
        Diegesis.addListener(new OtherStations());
    }

    private static StationType station(WorkLeases.Station kind, String path, Supplier<? extends Block> block) {
        return Diegesis.station(ImmersiveSmithing.id(path))
                .block(block)
                .schema(StationSchema.EMPTY)
                // The station models are authored facing north and turned by their FACING property, as Diegesis scenes are.
                .orientation(StationType.Orientation.BLOCK)
                .reach(REACH)
                .openWhen((player, pos, state) -> opens(kind, player, pos))
                .logic(context -> new SmithingStationLogic(kind))
                .register();
    }

    /** Set once by the client layer during client setup. */
    public static void setClientGate(ClientGate gate) {
        clientGate = gate;
    }

    private static boolean opens(WorkLeases.Station kind, Player player, BlockPos pos) {
        if (player.isSpectator()) return false;
        if (player.level().isClientSide()) return clientGate.opens(player, pos);
        return player instanceof ServerPlayer smith && WorkLeases.admits(smith, pos, kind);
    }

    /** The Diegesis station type of a kind of station; null before {@link #register}. */
    @Nullable
    public static StationType type(WorkLeases.Station kind) {
        return TYPES.get(kind);
    }

    /** Which smithing station a Diegesis station id is, or null for another mod's station. */
    @Nullable
    public static WorkLeases.Station kindOf(ResourceLocation stationId) {
        for (Map.Entry<WorkLeases.Station, StationType> entry : TYPES.entrySet()) {
            if (entry.getValue().id().equals(stationId)) return entry.getKey();
        }
        return null;
    }

    /** Ends the player's work view at {@code pos}, if they work there (server side). The work itself stays. */
    public static void leave(ServerPlayer player, BlockPos pos) {
        Diegesis.activeStation(player.serverLevel(), pos)
                .filter(station -> station.users().contains(player))
                .ifPresent(station -> Diegesis.close(player));
    }

    private SmithingStations() {}
}
