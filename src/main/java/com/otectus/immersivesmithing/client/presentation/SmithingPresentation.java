package com.otectus.immersivesmithing.client.presentation;

import com.otectus.immersivesmithing.client.work.SceneTools;
import com.otectus.immersivesmithing.client.work.WorkEffects;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkEvents;
import com.otectus.immersivesmithing.work.presentation.EventLedger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * The client's single entry point for station presentation. Every {@link WorkEventPacket} passes through here once:
 *
 * <ol>
 *   <li><b>validation</b>: bounded fields, the current dimension, and the exact station instance (an event for a station
 *       since replaced at the same place is dropped, never applied to the new one);</li>
 *   <li><b>deduplication</b> on the event's identity ({@link EventLedger}), never on the acting client's sequence;</li>
 *   <li>a short <b>pending queue</b> when the station's block entity is not there yet (chunk data still on its way):
 *       retried each tick, dropped after {@link #PENDING_TICKS} ticks, never loading a chunk;</li>
 *   <li><b>dispatch</b>: the acting client's prediction is reconciled ({@link SceneTools}), the smith's body plays the
 *       clip ({@link ActorPoses}), and the one effect dispatcher ({@link WorkEffects}) presents sound and particles,
 *       timed to the clip's contact for observers.</li>
 * </ol>
 * Events older than {@link #STALE_TICKS} (a late delivery, a re-tracked chunk) present nothing: their lasting result is
 * already in the station's state.
 */
public final class SmithingPresentation {
    public static final int PENDING_TICKS = 20;
    public static final int PENDING_LIMIT = 32;
    public static final int STALE_TICKS = 60;

    private static final EventLedger LEDGER = new EventLedger(512);
    private record Pending(WorkEventPacket event, long until) {}
    private static final ArrayDeque<Pending> PENDING = new ArrayDeque<>();
    private static long ticks;

    public static void onWorkEvent(WorkEventPacket event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || !event.valid()) return;
        if (!event.dimension().equals(level.dimension().location())) return;
        if (LEDGER.contains(event)) return;
        switch (readiness(level, event)) {
            case READY -> dispatch(level, event);
            case WAIT -> {
                if (PENDING.size() >= PENDING_LIMIT) PENDING.removeFirst();
                PENDING.addLast(new Pending(event, ticks + PENDING_TICKS));
            }
            case DROP -> LEDGER.accept(event);
        }
    }

    public static void onSmithPose(SmithPosePacket packet) {
        ActorPoses.onHold(packet);
    }

    /** Each client tick (end phase): pending events, poses, effects. */
    public static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            PENDING.clear();
        } else if (!PENDING.isEmpty()) {
            Iterator<Pending> it = PENDING.iterator();
            while (it.hasNext()) {
                Pending pending = it.next();
                WorkEventPacket event = pending.event;
                if (!event.dimension().equals(level.dimension().location()) || pending.until < ticks || LEDGER.contains(event)) {
                    it.remove();
                    continue;
                }
                Readiness readiness = readiness(level, event);
                if (readiness == Readiness.WAIT) continue;
                it.remove();
                if (readiness == Readiness.READY) dispatch(level, event);
                else LEDGER.accept(event);
            }
        }
        ActorPoses.tick();
    }

    /** Leaving a world (serials start again), a resource reload: all presentation state goes. */
    public static void reset() {
        LEDGER.clear();
        PENDING.clear();
        ActorPoses.reset();
    }

    /** Diagnostics and tests: how many events wait, and how many identities are remembered. */
    public static int pending() {
        return PENDING.size();
    }

    public static int remembered() {
        return LEDGER.size();
    }

    private enum Readiness { READY, WAIT, DROP }

    private static Readiness readiness(ClientLevel level, WorkEventPacket event) {
        if (!level.isLoaded(event.pos())) return Readiness.WAIT;
        BlockEntity be = level.getBlockEntity(event.pos());
        if (SmithingActionService.stationOf(be) == null) return Readiness.WAIT;
        // The same place, another station: an old event must never animate or affect the replacement.
        return SmithingActionService.instanceOf(be) == event.instance() ? Readiness.READY : Readiness.DROP;
    }

    private static void dispatch(ClientLevel level, WorkEventPacket event) {
        if (!LEDGER.accept(event)) return;
        Minecraft mc = Minecraft.getInstance();
        boolean mine = mc.player != null && event.actorId() == mc.player.getId();
        if (mine && (event.eventType() == WorkEvents.STRIKE || event.eventType() == WorkEvents.REFUSED)) SceneTools.resolve(event.sequence());
        if (level.getGameTime() - event.gameTime() > STALE_TICKS) return;
        @Nullable BlockEntity be = level.getBlockEntity(event.pos());
        int contactDelay = ActorPoses.onEvent(event, level, be);
        WorkEffects.present(event, level, contactDelay);
    }

    private SmithingPresentation() {}
}
