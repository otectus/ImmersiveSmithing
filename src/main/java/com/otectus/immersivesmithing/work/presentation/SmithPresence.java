package com.otectus.immersivesmithing.work.presentation;

import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The server's record of which station each smith holds, as observers last heard it ({@link SmithPosePacket}). Updated
 * from {@link WorkLeases} whenever a hold starts, moves or ends; a hold that did not change sends nothing. A player who
 * starts tracking a smith gets that smith's current state at once. Presentation only: the lease itself stays the sole
 * authority over who may work a station.
 */
public final class SmithPresence {
    public record State(ResourceLocation dimension, BlockPos pos, int instance, int station, long since) {}

    private static final Map<UUID, State> SENT = new HashMap<>();

    /** Sends the smith's hold to observers if it changed since they last heard it. */
    public static void update(ServerPlayer player) {
        if (player instanceof FakePlayer || player.connection == null) return;
        State now = current(player);
        State before = now == null ? SENT.remove(player.getUUID()) : SENT.put(player.getUUID(), now);
        if (Objects.equals(now, before)) return;
        if (now == null && before == null) return;
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet(player, now));
    }

    /** A player began tracking an entity: if it is a smith at a station, tell them where. */
    public static void onStartTracking(ServerPlayer tracker, Entity target) {
        if (!(target instanceof ServerPlayer smith) || tracker instanceof FakePlayer) return;
        State state = SENT.get(smith.getUUID());
        if (state != null) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> tracker), packet(smith, state));
    }

    public static void onLogout(ServerPlayer player) {
        SENT.remove(player.getUUID());
    }

    /** A smith who is gone (logged out): their entity leaves every observer with them, so nothing is sent. */
    public static void forget(UUID player) {
        SENT.remove(player);
    }

    public static void onServerStopping() {
        SENT.clear();
    }

    @Nullable
    public static State sent(UUID player) {
        return SENT.get(player);
    }

    @Nullable
    private static State current(ServerPlayer player) {
        WorkLeases.Lease lease = WorkLeases.of(player);
        if (lease == null) return null;
        ServerLevel level = player.server.getLevel(lease.station.dimension());
        int instance = level != null && level.isLoaded(lease.station.pos())
                ? SmithingActionService.instanceOf(level.getBlockEntity(lease.station.pos())) : 0;
        return new State(lease.station.dimension().location(), lease.station.pos(), instance, lease.kind.ordinal(), lease.since());
    }

    private static SmithPosePacket packet(ServerPlayer player, @Nullable State state) {
        if (state == null) {
            return new SmithPosePacket(player.getId(), player.getUUID(), player.level().dimension().location(), BlockPos.ZERO, 0, -1,
                    player.level().getGameTime());
        }
        return new SmithPosePacket(player.getId(), player.getUUID(), state.dimension(), state.pos(), state.instance(), state.station(),
                state.since());
    }

    private SmithPresence() {}
}
