package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.util.Feedback;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Temporary control of a station: one writer per work surface. A lease is taken by the first valid action (World view) or
 * by opening the station's focused work view (the Diegesis station, {@code work.station.SmithingStationLogic}), refreshed
 * by every accepted action and, while the view is open, by the station itself, and released by the smith, by leaving the
 * view, by damage while focused, by death, logout, dimension change, the station going away, or
 * {@code work.leaseIdleSeconds} without an action. Ending a focused lease here also ends its view, with the reason shown to
 * the smith. It owns no items and no progress: releasing it never changes the work, which lives in the station's block
 * entity or the tongs. Permission (spawn protection, claims) is checked when a lease is taken, through the same
 * right-click event normal block use fires, so packets never get around a protection that the block would have respected.
 * A work view is asked for with {@link #admits} before Diegesis opens anything: the library asks that event as well, but
 * answers a refusal without a reason, so the smith would be turned away in silence.
 */
public final class WorkLeases {
    public enum Station {
        FORGE, ANVIL, TROUGH, GRINDSTONE;

        private static final Station[] VALUES = values();

        public static Station byId(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : null;
        }
    }

    public static final class Lease {
        public final UUID player;
        public final GlobalPos station;
        public final Station kind;
        boolean focused;
        long lastActive;
        int lastSequence = Integer.MIN_VALUE;
        /** The station clock of the last accepted blow or stroke, for recovery intervals. */
        public long lastBlow = Long.MIN_VALUE / 2;
        int tokens = MAX_TOKENS;
        long tokenTick;
        /** The level game time the hold began (presentation: observers' pose phase). */
        long since;

        Lease(UUID player, GlobalPos station, Station kind) {
            this.player = player;
            this.station = station;
            this.kind = kind;
        }

        public long since() {
            return since;
        }

        public boolean focused() {
            return focused;
        }

        /** Rejects duplicated and replayed packets: sequence numbers only grow. */
        public boolean acceptSequence(int sequence) {
            if (sequence <= lastSequence) return false;
            lastSequence = sequence;
            return true;
        }

        /** A per-smith action budget: bursts beyond it are dropped, never queued. */
        boolean takeToken(long tick) {
            if (tick > tokenTick) {
                tokens = (int) Math.min(MAX_TOKENS, tokens + (tick - tokenTick));
                tokenTick = tick;
            }
            if (tokens <= 0) return false;
            tokens--;
            return true;
        }
    }

    private static final int MAX_TOKENS = 20;
    /** How long a smith working in World view keeps a station after their last action. */
    private static final long WORLD_VIEW_HOLD_TICKS = 60;
    private static final Map<GlobalPos, Lease> BY_STATION = new HashMap<>();
    private static final Map<UUID, Lease> BY_PLAYER = new HashMap<>();
    private static long serverTick;

    /** A permission granted, for the tick it was asked in: opening a view asks for it twice (the admission, then the lease). */
    private record Permit(UUID player, GlobalPos station, long tick) {}

    @Nullable
    private static Permit permit;

    @Nullable
    public static Lease of(ServerPlayer player) {
        return BY_PLAYER.get(player.getUUID());
    }

    @Nullable
    public static UUID holder(Level level, BlockPos pos) {
        Lease lease = BY_STATION.get(GlobalPos.of(level.dimension(), pos));
        return lease == null ? null : lease.player;
    }

    public static boolean heldByOther(Level level, BlockPos pos, UUID player) {
        UUID holder = holder(level, pos);
        return holder != null && !holder.equals(player);
    }

    /**
     * Whether the smith may take the work view of this station now: the station is there, in reach and in sight of their
     * real eyes, no other smith holds it and nothing protects it. The reason for a refusal has been told to the smith.
     * Nothing is taken; the view's opening takes the lease in the same tick ({@link #acquire}).
     */
    public static boolean admits(ServerPlayer player, BlockPos pos, Station kind) {
        if (!player.isAlive() || SmithingActionService.stationOf(player.level().getBlockEntity(pos)) != kind) return false;
        if (!inReach(player, pos) || !canSee(player, pos)) {
            Feedback.fail(player, "too_far");
            return false;
        }
        GlobalPos key = GlobalPos.of(player.level().dimension(), pos.immutable());
        Lease lease = BY_STATION.get(key);
        return lease != null && lease.player.equals(player.getUUID()) || free(player, lease) && allowed(player, key);
    }

    /**
     * The smith's lease at this station, taking it if the station is free. Null when another smith holds it or the action
     * is not permitted here; the reason has been told to the smith.
     */
    @Nullable
    public static Lease acquire(ServerPlayer player, BlockPos pos, Station kind, boolean focus) {
        GlobalPos key = GlobalPos.of(player.level().dimension(), pos.immutable());
        Lease lease = BY_STATION.get(key);
        if (lease == null || !lease.player.equals(player.getUUID())) {
            if (!free(player, lease) || !allowed(player, key)) return null;
            // Another smith's lapsed World-view hold makes way.
            if (lease != null) release(lease, player.server.getPlayerList().getPlayer(lease.player), null);
            Lease previous = BY_PLAYER.get(player.getUUID());
            if (previous != null) release(previous, player, null);
            lease = new Lease(player.getUUID(), key, kind);
            lease.since = player.level().getGameTime();
            BY_STATION.put(key, lease);
            BY_PLAYER.put(player.getUUID(), lease);
            com.otectus.immersivesmithing.work.presentation.SmithPresence.update(player);
        }
        lease.lastActive = serverTick;
        if (focus) lease.focused = true;
        return lease;
    }

    /**
     * Whether a station's current lease leaves it free for this smith; otherwise they are told. A World-view hold lapses a
     * few seconds after its last action, so a shared workshop is not blocked; an open work view never does.
     */
    private static boolean free(ServerPlayer player, @Nullable Lease lease) {
        if (lease == null || !lease.focused && serverTick - lease.lastActive > WORLD_VIEW_HOLD_TICKS) return true;
        Feedback.fail(player, "station_in_use");
        return false;
    }

    /** Whether the smith may use the block at all ({@link #permitted}); otherwise they are told. */
    private static boolean allowed(ServerPlayer player, GlobalPos station) {
        Permit now = new Permit(player.getUUID(), station, serverTick);
        if (now.equals(permit)) return true;
        if (!permitted(player, station.pos())) {
            Feedback.fail(player, "station_protected");
            return false;
        }
        permit = now;
        return true;
    }

    public static boolean takeToken(Lease lease) {
        return lease.takeToken(serverTick);
    }

    /** The smith lets go of the station (moving away, an explicit release); a focused view there ends with it. */
    public static void release(ServerPlayer player, @Nullable Component reason) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null) release(lease, player, reason);
    }

    /**
     * The smith's work view at {@code pos} ended in Diegesis (left, went over to a neighbour, walked off, logged out): the
     * lease there goes too, without ending a view that is already closing.
     */
    public static void endFocus(ServerPlayer player, BlockPos pos) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease == null || !lease.station.equals(GlobalPos.of(player.level().dimension(), pos))) return;
        BY_STATION.remove(lease.station, lease);
        BY_PLAYER.remove(lease.player, lease);
        com.otectus.immersivesmithing.work.presentation.SmithPresence.update(player);
    }

    private static void release(Lease lease, @Nullable ServerPlayer player, @Nullable Component reason) {
        BY_STATION.remove(lease.station, lease);
        BY_PLAYER.remove(lease.player, lease);
        if (player != null) com.otectus.immersivesmithing.work.presentation.SmithPresence.update(player);
        else com.otectus.immersivesmithing.work.presentation.SmithPresence.forget(lease.player);
        if (lease.focused && player != null && !(player instanceof FakePlayer) && player.connection != null) {
            SmithingStations.leave(player, lease.station.pos());
            if (reason != null && !reason.getString().isEmpty()) Feedback.warn(player, reason);
        }
    }

    public static void onStationGone(Level level, BlockPos pos) {
        Lease lease = BY_STATION.get(GlobalPos.of(level.dimension(), pos));
        if (lease == null) return;
        ServerPlayer player = level.getServer() != null ? level.getServer().getPlayerList().getPlayer(lease.player) : null;
        release(lease, player, Component.translatable("message.immersive_smithing.station_missing"));
    }

    public static void onLogout(ServerPlayer player) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null) release(lease, null, null);
    }

    public static void onDeath(ServerPlayer player) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null) release(lease, player, Component.translatable("message.immersive_smithing.session_interrupted"));
    }

    public static void onServerStopping() {
        BY_STATION.clear();
        BY_PLAYER.clear();
        permit = null;
        com.otectus.immersivesmithing.work.presentation.SmithPresence.onServerStopping();
    }

    /** Checks every lease a few times a second; anything no longer valid is released with the reason. */
    public static void tick(MinecraftServer server) {
        serverTick++;
        if (BY_PLAYER.isEmpty() || serverTick % 5 != 0) return;
        long idle = 20L * ServerConfig.get(ServerConfig.WORK_LEASE_IDLE_SECONDS);
        for (Lease lease : new ArrayList<>(BY_PLAYER.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(lease.player);
            if (player == null) {
                release(lease, null, null);
                continue;
            }
            String why = null;
            if (!player.isAlive()) why = "session_interrupted";
            else if (!player.level().dimension().equals(lease.station.dimension())) why = "session_interrupted";
            else if (!stationPresent(player.serverLevel(), lease)) why = "station_missing";
            else if (!inReach(player, lease.station.pos())) why = "moved_away";
            else if (lease.focused && player.hurtTime > 0) why = "session_interrupted";
            else if (serverTick - lease.lastActive > idle) why = ""; // an open work view refreshes its lease every tick
            if (why != null) release(lease, player, why.isEmpty() ? null : Component.translatable("message.immersive_smithing." + why));
        }
    }

    /** Keeps a smith's lease alive while they work without an action for a while (the grindstone's held edge). */
    public static void keepAlive(ServerPlayer player) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null) lease.lastActive = serverTick;
    }

    /** Keeps the lease at {@code pos} alive while the smith's work view there is open, merely looking included. */
    public static void keepAlive(ServerPlayer player, BlockPos pos) {
        Lease lease = BY_PLAYER.get(player.getUUID());
        if (lease != null && lease.station.equals(GlobalPos.of(player.level().dimension(), pos))) lease.lastActive = serverTick;
    }

    private static boolean stationPresent(ServerLevel level, Lease lease) {
        BlockPos pos = lease.station.pos();
        if (!level.isLoaded(pos)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        return switch (lease.kind) {
            case FORGE -> be instanceof SmithsForgeBlockEntity;
            case ANVIL -> be instanceof SmithsAnvilBlockEntity;
            case TROUGH -> be instanceof SmithsTroughBlockEntity;
            case GRINDSTONE -> be instanceof SmithsGrindstoneBlockEntity;
        };
    }

    /** Distance from the real player's eyes, never from a camera. */
    public static boolean inReach(ServerPlayer player, BlockPos pos) {
        double max = ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE);
        return player.getEyePosition().distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= max * max;
    }

    /**
     * Whether the real player can see the station: a ray from their eyes to the middle of its top must reach the station's
     * own block before anything else. A detached camera's view is irrelevant.
     */
    public static boolean canSee(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3[] targets = {new Vec3(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5), new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)};
        for (Vec3 target : targets) {
            BlockHitResult hit = player.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) return true;
        }
        return false;
    }

    /** Spawn protection, world border, adventure-mode rules and claim mods, through the normal block-use hook. */
    private static boolean permitted(ServerPlayer player, BlockPos pos) {
        if (player.isSpectator() || !player.mayInteract(player.level(), pos)) return false;
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var event = ForgeHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        return !event.isCanceled() && event.getUseBlock() != Event.Result.DENY;
    }

    /** Leases for diagnostics. */
    public static List<Lease> all() {
        return List.copyOf(BY_PLAYER.values());
    }

    private WorkLeases() {}
}
