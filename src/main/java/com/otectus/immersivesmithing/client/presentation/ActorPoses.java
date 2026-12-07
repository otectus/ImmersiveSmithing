package com.otectus.immersivesmithing.client.presentation;

import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkEvents;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * What every smith's body is doing, local or remote, decided from authoritative information only: accepted station
 * events (one-shot actions) and synchronised state (the station a smith holds, a grindstone's contact, a trough's quench,
 * loaded tongs in hand). Refused actions never animate an observer's view of a smith. The chosen clip goes to the
 * {@link SmithPoseDriver}; nothing here touches gameplay.
 *
 * <p>Sustained poses are reconstructed from state on every tick, so a player who starts watching mid-grind sees the grind,
 * never an old blow. A one-shot that arrives for an observer starts close to its contact frame ({@link #OBSERVER_LEAD})
 * and its impact effects wait for that frame, so sound, sparks and the hammer land together. Leaving, dying, changing
 * dimension or tool, or moving away from the station ends the pose; safety exits end it at once.</p>
 */
public final class ActorPoses {
    /** Ticks of a one-shot an observer still sees before its contact (the rest of the anticipation is skipped). */
    public static final int OBSERVER_LEAD = 2;
    /** A pose ends when the smith is farther than this from the station it shows them working at. */
    private static final double WORK_RADIUS = 4.5;
    /** Poses are presented for players within this distance of the camera. */
    private static final double PRESENT_RADIUS = 64;

    private static SmithPoseDriver driver = SmithPoseDriver.NONE;
    private static final Map<UUID, Actor> ACTORS = new HashMap<>();
    @Nullable
    private static ClientLevel lastLevel;

    private record Hold(ResourceLocation dimension, BlockPos pos, int instance, WorkLeases.Station kind, long since) {}

    private record Shot(SmithClip clip, HumanoidArm arm, long start, float offset, @Nullable Vec3 target, BlockPos station) {}

    private static final class Actor {
        int entityId = -1;
        @Nullable Hold hold;
        @Nullable Shot shot;
        @Nullable SmithClip playing;
        @Nullable HumanoidArm playingArm;
        boolean playingReduced;
        long playingStart = Long.MIN_VALUE;
    }

    public static void setDriver(SmithPoseDriver backend) {
        driver = backend != null ? backend : SmithPoseDriver.NONE;
    }

    public static SmithPoseDriver driver() {
        return driver;
    }

    /** Whether Smithing's body layer currently owns this entity's arms (the vanilla-swing fallback must stay out). */
    public static boolean owns(LivingEntity entity) {
        return driver.available() && driver.owns(entity);
    }

    /** Whether body animations are on at all (the option, and a working backend). */
    public static boolean enabled() {
        return driver.available() && ClientConfig.get(ClientConfig.WORK_ANIMATIONS) != ClientConfig.WorkAnimations.DISABLED;
    }

    /**
     * An accepted (or refused) station event. Starts the matching one-shot on the acting smith and returns how many ticks
     * its impact effects should wait for the clip's contact frame (0: present them now).
     */
    public static int onEvent(WorkEventPacket event, ClientLevel level, @Nullable BlockEntity be) {
        if (!enabled() || event.actor() == null) return 0;
        Player player = level.getPlayerByUUID(event.actor());
        if (!(player instanceof AbstractClientPlayer smith) || !smith.isAlive()) return 0;
        Minecraft mc = Minecraft.getInstance();
        boolean local = smith == mc.player;
        WorkLeases.Station kind = SmithingActionService.stationOf(be);
        SmithClip clip = clipFor(event, kind, local);
        if (clip == null) return 0;
        InteractionHand hand = WorkEvents.hand(event.hand());
        HumanoidArm arm = clip.twoHanded || hand == null ? smith.getMainArm() : WorkEvents.arm(smith, hand);
        Vec3 target = contactPoint(level, event, be);
        float offset = local || clip.contact == 0 ? 0F : Math.max(0, clip.contact - OBSERVER_LEAD);
        Actor actor = ACTORS.computeIfAbsent(smith.getUUID(), id -> new Actor());
        actor.shot = new Shot(clip, arm, level.getGameTime(), offset, target, event.pos().immutable());
        apply(smith, actor, level);
        // A local smith's own impact is timed by its prediction (work view) or was already felt (first person).
        return local ? 0 : (int) Math.max(0, clip.contact - offset);
    }

    /** Where a smith holds a station (or holds none), from the server. */
    public static void onHold(SmithPosePacket packet) {
        if (!packet.valid()) return;
        Actor actor = ACTORS.computeIfAbsent(packet.actor(), id -> new Actor());
        actor.hold = packet.station() < 0 ? null : new Hold(packet.dimension(), packet.pos().immutable(), packet.instance(),
                WorkLeases.Station.values()[packet.station()], packet.since());
    }

    /** One client tick: every smith's pose follows their current state. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            // A new world or dimension: every entity is new, and so is every layer.
            ACTORS.clear();
            lastLevel = level;
        }
        if (level == null || mc.player == null) return;
        boolean enabled = enabled();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        for (AbstractClientPlayer player : level.players()) {
            Actor actor = ACTORS.get(player.getUUID());
            if (actor == null) {
                if (!enabled || !mayWork(player)) continue;
                actor = new Actor();
                ACTORS.put(player.getUUID(), actor);
            }
            if (actor.entityId != player.getId()) {
                // Respawned or re-tracked: a new entity with a fresh layer.
                actor.entityId = player.getId();
                actor.playing = null;
                actor.playingArm = null;
            }
            if (!enabled || player.position().distanceToSqr(camera) > PRESENT_RADIUS * PRESENT_RADIUS) {
                stop(player, actor, SmithClip.FADE_OUT);
                continue;
            }
            apply(player, actor, level);
        }
        // Players no longer in the level: their entities (and layers) are gone; keep only a known hold.
        Iterator<Map.Entry<UUID, Actor>> it = ACTORS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Actor> entry = it.next();
            if (level.getPlayerByUUID(entry.getKey()) == null) {
                Actor actor = entry.getValue();
                actor.shot = null;
                actor.playing = null;
                actor.entityId = -1;
                if (actor.hold == null) it.remove();
            }
        }
    }

    /** Leaving the world, a resource reload or a backend failure: every Smithing layer ends at once. */
    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (AbstractClientPlayer player : mc.level.players()) {
                Actor actor = ACTORS.get(player.getUUID());
                if (actor != null && actor.playing != null) driver.stop(player, SmithClip.FADE_NOW);
            }
        }
        ACTORS.clear();
        lastLevel = null;
    }

    /** The local player died, changed dimension or was replaced: their pose ends at once (safety exit). */
    public static void clearNow(@Nullable AbstractClientPlayer player) {
        if (player == null) return;
        Actor actor = ACTORS.get(player.getUUID());
        if (actor == null) return;
        actor.shot = null;
        stop(player, actor, SmithClip.FADE_NOW);
    }

    /**
     * Whether a station rig is drawing this smith's tongs right now, so the empty tongs in that hand must not be drawn as
     * well: the trough's rig holds the piece for its quencher while it is in the water and while it rises out.
     */
    public static boolean stationHoldsTool(LivingEntity entity, ItemStack stack, HumanoidArm arm) {
        if (!(stack.getItem() instanceof SmithingTongsItem) || WorkpieceCodec.isHolding(stack) || !(entity instanceof Player player)) return false;
        Actor actor = ACTORS.get(player.getUUID());
        Hold hold = actor != null ? actor.hold : null;
        if (hold == null || hold.kind != WorkLeases.Station.TROUGH || !hold.dimension.equals(entity.level().dimension().location())) return false;
        if (!entity.level().isLoaded(hold.pos) || !(entity.level().getBlockEntity(hold.pos) instanceof SmithsTroughBlockEntity trough)) return false;
        boolean holding = (player.getUUID().equals(trough.quencher()) && trough.quenchPiece() != null)
                || StationVisuals.lifting(trough, PresentationClock.ticks(entity.level(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
        return holding && WorkEvents.arm(player, WorkEvents.tongsHand(player)) == arm;
    }

    /** Diagnostics for the client pack test: the clip a player shows now, or null. */
    @Nullable
    public static SmithClip playing(Player player) {
        Actor actor = ACTORS.get(player.getUUID());
        return actor != null ? actor.playing : null;
    }

    // ------------------------------------------------------------------ state to pose

    private static void apply(AbstractClientPlayer player, Actor actor, ClientLevel level) {
        if (!mayWork(player)) {
            actor.shot = null;
            stop(player, actor, SmithClip.FADE_NOW);
            return;
        }
        long now = level.getGameTime();
        Shot shot = actor.shot;
        // A one-shot hands over a tick before its last frame, so the next pose blends from the clip, not from the bare body.
        if (shot != null && (now - shot.start + shot.offset >= shot.clip.length - 1 || !near(player, shot.station))) {
            actor.shot = shot = null;
        }
        SmithClip clip;
        HumanoidArm arm;
        float offset;
        Vec3 target;
        long start;
        if (shot != null) {
            clip = shot.clip;
            arm = shot.arm;
            offset = shot.offset;
            target = shot.target;
            start = shot.start;
        } else {
            Sustained s = sustained(player, actor, level);
            // The wheel has no event of its own when an edge meets it or leaves it: the transition is the event.
            boolean grinding = s != null && s.clip == SmithClip.GRIND_LOOP;
            boolean wasGrinding = actor.playing == SmithClip.GRIND_LOOP || actor.playing == SmithClip.GRIND_ENTER;
            if (grinding && !wasGrinding) {
                actor.shot = new Shot(SmithClip.GRIND_ENTER, s.arm, now, 0F, s.target, player.blockPosition());
                apply(player, actor, level);
                return;
            }
            if (!grinding && actor.playing == SmithClip.GRIND_LOOP) {
                actor.shot = new Shot(SmithClip.GRIND_EXIT, actor.playingArm != null ? actor.playingArm : player.getMainArm(), now, 0F,
                        null, player.blockPosition());
                apply(player, actor, level);
                return;
            }
            if (s == null) {
                stop(player, actor, SmithClip.FADE_OUT);
                return;
            }
            clip = s.clip;
            arm = s.arm;
            target = s.target;
            start = now;
            offset = clip.loop ? Math.floorMod(s.phase, clip.length) : 0;
        }
        boolean reduced = ClientConfig.reducedWorkAnimations();
        boolean same = clip == actor.playing && arm == actor.playingArm && reduced == actor.playingReduced
                && (clip.loop || start == actor.playingStart);
        if (same) return;
        driver.play(player, clip, arm, offset, SmithClip.FADE_IN, reduced, target);
        actor.playing = clip;
        actor.playingArm = arm;
        actor.playingReduced = reduced;
        actor.playingStart = start;
    }

    private record Sustained(SmithClip clip, HumanoidArm arm, @Nullable Vec3 target, long phase) {}

    /** The continuous pose from synchronised state, in priority order: grinding, quenching, carrying, standing ready. */
    @Nullable
    private static Sustained sustained(AbstractClientPlayer player, Actor actor, ClientLevel level) {
        Hold hold = actor.hold;
        boolean holdHere = hold != null && hold.dimension.equals(level.dimension().location()) && near(player, hold.pos);
        if (holdHere && level.isLoaded(hold.pos)) {
            BlockEntity be = level.getBlockEntity(hold.pos);
            if (SmithingActionService.instanceOf(be) == hold.instance || hold.instance == 0) {
                if (be instanceof SmithsGrindstoneBlockEntity stone && player.getUUID().equals(stone.contact())) {
                    return new Sustained(SmithClip.GRIND_LOOP, player.getMainArm(), focus(level, hold.pos, StationLayout.WHEEL_CONTACT),
                            stone.contactTicks());
                }
                if (be instanceof SmithsTroughBlockEntity trough && player.getUUID().equals(trough.quencher()) && trough.quenchPiece() != null) {
                    return new Sustained(SmithClip.QUENCH_HOLD, WorkEvents.arm(player, WorkEvents.tongsHand(player)),
                            focus(level, hold.pos, StationLayout.TROUGH_CENTER), trough.quenchPiece().process().quenchTicks);
                }
            }
        }
        InteractionHand loaded = loadedTongs(player);
        if (loaded != null) return new Sustained(SmithClip.CARRY, WorkEvents.arm(player, loaded), null, 0);
        if (holdHere) {
            InteractionHand hand = switch (hold.kind) {
                case ANVIL -> WorkEvents.hammerHand(player);
                case FORGE, TROUGH -> WorkEvents.tongsHand(player);
                case GRINDSTONE -> InteractionHand.MAIN_HAND;
            };
            Vec3 at = switch (hold.kind) {
                case FORGE -> StationLayout.FORGE_FOCUS;
                case ANVIL -> StationLayout.ANVIL_FOCUS;
                case TROUGH -> StationLayout.TROUGH_FOCUS;
                case GRINDSTONE -> StationLayout.GRINDSTONE_FOCUS;
            };
            return new Sustained(SmithClip.ready(hold.kind), WorkEvents.arm(player, hand), focus(level, hold.pos, at),
                    level.getGameTime() - hold.since);
        }
        return null;
    }

    @Nullable
    private static InteractionHand loadedTongs(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SmithingTongsItem && WorkpieceCodec.isHolding(stack)) return hand;
        }
        return null;
    }

    /** Alive, visible and on foot: no work pose while sleeping, riding, swimming, gliding or spectating. */
    private static boolean mayWork(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isPassenger() && !player.isSwimming()
                && !player.isFallFlying() && !player.isInvisible();
    }

    private static boolean near(Player player, BlockPos pos) {
        return player.position().distanceToSqr(Vec3.atCenterOf(pos)) <= WORK_RADIUS * WORK_RADIUS;
    }

    private static void stop(AbstractClientPlayer player, Actor actor, int fade) {
        if (actor.playing == null) return;
        driver.stop(player, fade);
        actor.playing = null;
        actor.playingArm = null;
        actor.playingStart = Long.MIN_VALUE;
    }

    private static Vec3 focus(ClientLevel level, BlockPos pos, Vec3 local) {
        return StationLayout.toWorld(pos, WorkTargets.facing(level, pos), local);
    }

    @Nullable
    private static Vec3 contactPoint(ClientLevel level, WorkEventPacket event, @Nullable BlockEntity be) {
        if (be == null) return null;
        Direction facing = WorkTargets.facing(level, event.pos());
        if (event.eventType() == WorkEvents.STRIKE || event.eventType() == WorkEvents.REFUSED) {
            return StationLayout.toWorld(event.pos(), facing, StationLayout.ANVIL_WORK_CENTER);
        }
        return StationLayout.toWorld(event.pos(), facing, event.x(), event.y(), event.z());
    }

    /**
     * The clip of an event, by what it means at that kind of station. Refusals animate only the smith's own (local) view;
     * events whose motion another event already shows ({@code SHAPED} after its blow, an anvil {@code COMPLETE} after the
     * last fitting, the wheel's {@code GRIND} sparks) add no second motion.
     */
    @Nullable
    static SmithClip clipFor(WorkEventPacket event, @Nullable WorkLeases.Station kind, boolean local) {
        return switch (event.eventType()) {
            case WorkEvents.STRIKE -> (event.data() & WorkEvents.HEAVY_BIT) != 0 ? SmithClip.STRIKE_HEAVY : SmithClip.STRIKE_LIGHT;
            case WorkEvents.REFUSED -> local ? SmithClip.REFUSE : null;
            case WorkEvents.PUMP -> SmithClip.BELLOWS_PUMP;
            case WorkEvents.TURN -> SmithClip.TURN_BILLET;
            case WorkEvents.DRAW -> SmithClip.DRAW;
            case WorkEvents.PLACE -> kind == WorkLeases.Station.ANVIL ? SmithClip.PLACE : SmithClip.PLACE_LOW;
            case WorkEvents.TAKE -> kind == WorkLeases.Station.ANVIL ? SmithClip.TAKE : SmithClip.TAKE_LOW;
            case WorkEvents.FLIP -> SmithClip.FLIP;
            case WorkEvents.FIT -> SmithClip.FIT;
            case WorkEvents.COMPLETE -> kind == WorkLeases.Station.TROUGH ? SmithClip.QUENCH_LIFT : null;
            case WorkEvents.LOWER -> SmithClip.QUENCH_LOWER;
            case WorkEvents.LIFT -> SmithClip.QUENCH_LIFT;
            case WorkEvents.STAMP -> SmithClip.STAMP;
            case WorkEvents.RECYCLE -> SmithClip.RECYCLE;
            case WorkEvents.COMMIT -> SmithClip.COMMIT;
            case WorkEvents.CANCEL -> SmithClip.CANCEL;
            case WorkEvents.COLLECT -> SmithClip.COLLECT;
            case WorkEvents.REFINED -> SmithClip.GRIND_EXIT;
            default -> null; // GRIND (sustained from the wheel's contact), SHAPED (coalesced with its blow)
        };
    }

    private ActorPoses() {}
}
