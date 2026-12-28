package com.otectus.immersivesmithing.client.station;

import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.work.WorkClient;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.WorkViewScene;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Smithing's own close-up work view on this client: the camera's flight to a station's framed shot and back, the flights over
 * to a station beside it and to the anvil's fitting close-up, and the view's life. It is asked of the server
 * ({@link WorkAction#FOCUS}) and opens when the server answers ({@code FocusPacket}); while it is open the client says so
 * every two seconds, which keeps the work lease alive; the smith leaves it ({@link WorkAction#RELEASE}) or the server ends
 * it. The camera is presentation only: the player's body stays where it is, with ordinary collision and vulnerability, and
 * the server measures reach and sight from the real eyes. The shots are the stations' scenes ({@link WorkViewScenes}); where
 * a shot's camera would stand in a block or not see the work, it comes closer along its line of sight, and with no room even
 * close to the work the view does not open and the station is worked in World view.
 *
 * <p>The view ends at once on Escape, the inventory key, the Work at station key, a movement key with no station beside on
 * that side, damage, death, a jump in position (knockback, a teleport), a change of dimension, the station going away, a
 * screen of anything else, or the server ending the lease; the camera then flies back to the eyes (a cut with reduced motion
 * or a transition speed of 0). The pattern book, the Maker's Mark and a recipe viewer's page open over it and return to it
 * ({@link WorkViewClient#opensOverWorkView}).</p>
 */
final class WorkView {
    static final String OWNER_ID = "immersive_smithing";
    /** How long a request waits for the server's answer. */
    private static final long ANSWER_MS = 3000;
    /** How often an open view tells the server it still is (ticks): well under the shortest idle time of a lease (5 s). */
    private static final int HEARTBEAT_TICKS = 40;
    /** The stations beside the one worked at are looked for again this often (ticks). */
    private static final int NEIGHBOR_SCAN_TICKS = 20;
    /** How far the smith may move from where the view began before it ends (blocks). */
    private static final double ANCHOR = 0.6;
    /** How high the camera's path arcs, as a share of the flight's length. */
    private static final double ARC = 0.12;
    /** The camera keeps this far from any block (blocks). */
    private static final double ROOM = 0.15;
    /** The shot's camera comes closer in these steps, and no nearer than this share of its distance. */
    private static final double STEP = 0.05, NEAREST = 0.3;
    /** The widest field of view a narrow window gets (degrees). */
    private static final double MAX_FOV = 110;

    /** A camera: where it stands and where it looks. */
    record Pose(Vec3 position, float yaw, float pitch) {}

    /** A side of the screen, where a station beside the one worked at stands. */
    enum Side { LEFT, RIGHT, TOP, BOTTOM }

    private enum Flight { NONE, ENTER, OVER, GLANCE, LEAVE }

    /** One station in the work view. */
    static final class Station {
        final BlockPos pos;
        final WorkLeases.Station kind;
        final Direction facing;
        final WorkViewScene scene;
        final StationControls controls;
        /** The scene's shot as a camera here, and the point it looks at. */
        final Pose base;
        final Vec3 target;
        final Map<Side, BlockPos> neighbors = new EnumMap<>(Side.class);
        /** The server answered: the smith holds the station. */
        boolean confirmed;
        /** When the station was asked for by going over to it (the answer is awaited this long at most). */
        long askedAt;
        /** The glance the camera is at (or flies to), or null for the shot. */
        @Nullable
        String glance;

        private Station(BlockPos pos, WorkLeases.Station kind, Direction facing, WorkViewScene scene, Pose base, Vec3 target) {
            this.pos = pos.immutable();
            this.kind = kind;
            this.facing = facing;
            this.scene = scene;
            this.controls = new StationControls(pos, kind);
            this.base = base;
            this.target = target;
        }
    }

    /** A planned camera: the pose and the point in the world it looks at. */
    private record Placed(Pose pose, Vec3 target) {}

    @Nullable
    private static Station station;
    @Nullable
    private static BlockPos pending;
    private static long pendingSince;
    private static Flight flight = Flight.NONE;
    @Nullable
    private static Pose from;
    /** Where the camera rests (or flies to) while a station is worked; null while it flies back to the eyes. */
    @Nullable
    private static Pose to;
    private static long flightStart;
    private static float flightSeconds;
    private static double arc;
    /** The share of the work view's field of view at the start and the end of the flight (0: the player's own). */
    private static float fovFrom, fovTo;
    @Nullable
    private static Vec3 anchor;
    @Nullable
    private static ResourceKey<Level> dimension;
    private static float lookYaw, lookPitch;
    private static boolean looked;
    private static int viewTicks;
    /** Frames of the level drawn since the view opened, and how many of them asked the camera hook for the view's camera. */
    private static int frames, hookFrames;
    /**
     * A view opened and the camera hook never ran (another camera mod has the camera): until the world is left, no view is
     * asked for, and the station is worked as in World view.
     */
    private static boolean cameraUnavailable;
    /** Grows with every station the view arrives at (the screen's pointer edges start over). */
    private static int generation;

    // ------------------------------------------------------------------ state

    @Nullable
    static Station station() {
        return station;
    }

    @Nullable
    static StationControls controls() {
        Station s = station;
        return s != null ? s.controls : null;
    }

    /** Whether the camera is at, or flying to or from, a station: the view owns the camera, the hands and the HUD. */
    static boolean overridesView() {
        return station != null || flight == Flight.LEAVE && progress() < 1F;
    }

    /** Whether the view works: the server holds the station for the smith and the camera has flown in (or over). */
    static boolean ready() {
        Station s = station;
        return s != null && s.confirmed && !((flight == Flight.ENTER || flight == Flight.OVER) && progress() < 1F);
    }

    /** How far the camera has come on its way in or over to the station worked at, 0 to 1; 1 when it is not flying there. */
    static float arrival() {
        return flight == Flight.ENTER || flight == Flight.OVER ? progress() : station != null ? 1F : 0F;
    }

    static int generation() {
        return generation;
    }

    /** The station beside the one worked at on {@code side}, or null. */
    @Nullable
    static BlockPos neighbor(Side side) {
        Station s = station;
        return s != null ? s.neighbors.get(side) : null;
    }

    static void hookAlive() {
        hookFrames++;
    }

    /** A frame of the level was drawn (after the camera was set up for it). */
    static void frameDrawn() {
        if (station != null) frames++;
    }

    // ------------------------------------------------------------------ in and out

    /**
     * Asks for the work view of the station at {@code pos}; true when it was asked for (or is open there), and it opens when
     * the server answers. False, with a message where it helps, when no view can be had from here (no scene, out of reach, no
     * room, no camera): a use of the station then goes on as in World view.
     */
    static boolean request(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || player.isSpectator()) return false;
        if (ClientConfig.get(ClientConfig.CAMERA_MODE) == ClientConfig.CameraMode.WORLD) return false;
        Station s = station;
        if (s != null) return s.pos.equals(pos);
        WorkLeases.Station kind = SmithingActionService.stationOf(level.getBlockEntity(pos));
        if (kind == null) return false;
        if (cameraUnavailable) {
            StationNotices.show(Component.translatable("message.immersive_smithing.camera_unavailable"), true);
            return false;
        }
        if (WorkViewScenes.INSTANCE.scene(kind) == null) {
            StationNotices.show(Component.translatable("message.immersive_smithing.no_work_view"), true);
            return false;
        }
        double reach = ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE);
        if (player.getEyePosition().distanceToSqr(pos.getCenter()) > reach * reach) {
            StationNotices.show(Component.translatable("message.immersive_smithing.too_far"), true);
            return false;
        }
        if (plan(level, player, pos, kind) == null) {
            StationNotices.show(Component.translatable("message.immersive_smithing.no_room_for_view"), true);
            return false;
        }
        if (pos.equals(pending) && Util.getMillis() - pendingSince < ANSWER_MS) return true;
        pending = pos.immutable();
        pendingSince = Util.getMillis();
        WorkClient.send(pos, WorkAction.FOCUS);
        return true;
    }

    /** The server's answer about the view at {@code pos}. */
    static void answer(boolean open, BlockPos pos) {
        Station s = station;
        if (open) {
            if (s != null && s.pos.equals(pos)) {
                // Gone over to it: the smith holds this station now.
                if (!s.confirmed) {
                    s.confirmed = true;
                    s.controls.onOpen();
                }
                return;
            }
            boolean asked = pos.equals(pending);
            pending = null;
            if (asked && s == null && start(pos)) return;
            // Not asked for (any more), or it cannot open now: given back.
            WorkClient.send(pos, WorkAction.RELEASE);
            return;
        }
        if (pos.equals(pending)) pending = null;
        if (s != null && s.pos.equals(pos)) exit(null, false);
    }

    private static boolean start(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || ClientConfig.get(ClientConfig.CAMERA_MODE) == ClientConfig.CameraMode.WORLD) return false;
        // The smith opened something else in the meantime: that stays (unless another workstation focus owns the screen).
        if (mc.screen != null && !(mc.screen instanceof WorkScreen) && !FocusCoordinatorBridge.hasOtherOwner(OWNER_ID)) return false;
        WorkLeases.Station kind = SmithingActionService.stationOf(level.getBlockEntity(pos));
        Station s = kind == null ? null : plan(level, player, pos, kind);
        if (s == null) return false;
        FocusCoordinatorBridge.acquire(OWNER_ID, WorkView::forceAbortFocus);
        if (mc.screen != null && !(mc.screen instanceof WorkScreen)) {
            FocusCoordinatorBridge.release(OWNER_ID);
            return false;
        }
        Pose start = currentPose(player);
        float fov = fovShare();
        if (!looked) {
            lookYaw = player.getYRot();
            lookPitch = player.getXRot();
            looked = true;
        }
        anchor = player.position();
        dimension = level.dimension();
        frames = 0;
        hookFrames = 0;
        viewTicks = 0;
        s.confirmed = true;
        station = s;
        fly(Flight.ENTER, start, s.base, s.scene.transitionSeconds(options()), ARC, fov, 1F);
        // The real head turns to the work, so the other players see where the smith looks.
        player.lookAt(EntityAnchorArgument.Anchor.EYES, s.target);
        generation++;
        if (!(mc.screen instanceof WorkScreen)) mc.setScreen(new WorkScreen());
        s.controls.onOpen();
        scanNeighbors(s, level, player);
        return true;
    }

    /** The smith leaves (Escape, the inventory key, the Work at station key, a movement key with nothing beside). */
    static void leave() {
        exit(null, true);
    }

    /** Ends the view now; the server is told unless it ended it. The camera flies back to the eyes. */
    static void exit(@Nullable Component reason, boolean notifyServer) {
        Station s = station;
        if (s == null) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Pose start = player != null ? currentPose(player) : null;
        float fov = fovShare();
        station = null;
        s.controls.onClose();
        if (notifyServer) WorkClient.send(s.pos, WorkAction.RELEASE);
        if (player != null && looked) {
            // The view returns to where the smith looked before.
            player.setYRot(lookYaw);
            player.setXRot(lookPitch);
            player.yRotO = lookYaw;
            player.xRotO = lookPitch;
            player.setYHeadRot(lookYaw);
        }
        looked = false;
        float seconds = s.scene.transitionSeconds(options());
        if (start != null && seconds > 0) fly(Flight.LEAVE, start, null, seconds, ARC, fov, 0F);
        else {
            flight = Flight.NONE;
            FocusCoordinatorBridge.release(OWNER_ID);
        }
        if (mc.screen instanceof WorkScreen) mc.setScreen(null);
        if (reason != null && !reason.getString().isEmpty()) StationNotices.show(reason, true);
    }

    /** Immediately aborts any active work view or exit glide when preempted by another workstation focus owner. */
    static void forceAbortFocus() {
        Station s = station;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        pending = null;
        station = null;
        flight = Flight.NONE;
        from = null;
        to = null;
        anchor = null;
        if (s != null) {
            s.controls.onClose();
            WorkClient.send(s.pos, WorkAction.RELEASE);
        }
        if (player != null && looked) {
            player.setYRot(lookYaw);
            player.setXRot(lookPitch);
            player.yRotO = lookYaw;
            player.xRotO = lookPitch;
            player.setYHeadRot(lookYaw);
        }
        looked = false;
        if (mc.screen instanceof WorkScreen) mc.setScreen(null);
    }

    /**
     * Goes over to the station beside the one worked at on {@code side} without leaving: the camera flies on at once, the
     * server is asked for it (the station left is free as soon as it answers), and acting waits for the answer. False when no
     * station stands there.
     */
    static boolean goOver(Side side) {
        Station s = station;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (s == null || player == null || level == null || !ready()) return false;
        BlockPos next = s.neighbors.get(side);
        if (next == null) return false;
        WorkLeases.Station kind = SmithingActionService.stationOf(level.getBlockEntity(next));
        Station n = kind == null ? null : plan(level, player, next, kind);
        if (n == null) return false;
        Pose start = currentPose(player);
        s.controls.onClose();
        station = n;
        n.askedAt = Util.getMillis();
        WorkClient.send(next, WorkAction.FOCUS);
        fly(Flight.OVER, start, n.base, n.scene.neighborSeconds(options()), ARC, 1F, 1F);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, n.target);
        generation++;
        scanNeighbors(n, level, player);
        return true;
    }

    // ------------------------------------------------------------------ each tick

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (pending != null && Util.getMillis() - pendingSince > ANSWER_MS) pending = null;
        if (flight == Flight.LEAVE && progress() >= 1F) {
            flight = Flight.NONE;
            if (station == null) FocusCoordinatorBridge.release(OWNER_ID);
        }
        Station s = station;
        if (s == null) return;
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            reset();
            return;
        }
        viewTicks++;
        String why = null;
        if (!player.isAlive() || !mc.level.dimension().equals(dimension)) why = "session_interrupted";
        else if (player.hurtTime > 0 && player.hurtTime >= player.hurtDuration - 1) why = "session_interrupted";
        else if (anchor != null && player.position().distanceToSqr(anchor) > ANCHOR * ANCHOR) why = "moved_away";
        else if (SmithingActionService.stationOf(mc.level.getBlockEntity(s.pos)) != s.kind) why = "station_missing";
        else if (frames >= 3 && hookFrames == 0) {
            // Frames, not ticks: a slow first frame is no sign of another camera mod.
            why = "camera_unavailable";
            cameraUnavailable = true;
        }
        if (why != null) {
            exit(Component.translatable("message.immersive_smithing." + why), true);
            return;
        }
        Screen screen = mc.screen;
        boolean onTop = screen instanceof WorkScreen;
        if (!onTop && (screen == null || !WorkViewClient.opensOverWorkView(screen))) {
            exit(null, true);
            return;
        }
        if (!s.confirmed && Util.getMillis() - s.askedAt > ANSWER_MS) {
            // Gone over and never answered (the station's chunk was not loaded on the server): the view ends.
            exit(null, true);
            return;
        }
        if (s.confirmed && viewTicks % HEARTBEAT_TICKS == 0) WorkClient.send(s.pos, WorkAction.FOCUS);
        s.controls.tick(onTop);
        if (flight == Flight.NONE || progress() >= 1F) updateGlance(s, mc.level, player);
        if (viewTicks % NEIGHBOR_SCAN_TICKS == 0) scanNeighbors(s, mc.level, player);
    }

    /** The anvil's fitting close-up while there is fitting to do, and back to the shot after it. */
    private static void updateGlance(Station s, Level level, Entity player) {
        String wanted = s.controls.wantedGlance();
        if (Objects.equals(wanted, s.glance)) return;
        WorkViewScene.Options options = options();
        Pose target = s.base;
        if (wanted != null) {
            WorkViewScene.Shot shot = s.scene.glance(wanted, options);
            Placed placed = shot == null ? null : place(level, player, s.pos, s.facing, shot);
            // A scene without the glance, or no room for it: the camera stays at the shot.
            if (placed == null) return;
            target = placed.pose();
        }
        float seconds = s.scene.glanceSeconds(wanted != null ? wanted : s.glance, options);
        fly(Flight.GLANCE, Objects.requireNonNullElse(cameraPose(1F), s.base), target, seconds, 0, 1F, 1F);
        s.glance = wanted;
    }

    /**
     * The smithing stations standing next to the one worked at, by the side of the screen they are on as its shot sees them,
     * the nearest on each: those within the scene's range and the server's reach whose work view can open.
     */
    private static void scanNeighbors(Station s, Level level, Entity player) {
        s.neighbors.clear();
        Vec3 look = s.target.subtract(s.base.position());
        Vec3 forward = new Vec3(look.x, 0, look.z);
        if (forward.lengthSqr() < 1e-6) return;
        forward = forward.normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 here = s.pos.getCenter();
        double reach = ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE);
        int range = s.scene.neighborRange();
        Map<Side, Double> nearest = new EnumMap<>(Side.class);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos pos = s.pos.offset(dx, dy, dz);
                    WorkLeases.Station kind = SmithingActionService.stationOf(level.getBlockEntity(pos));
                    if (kind == null || WorkViewScenes.INSTANCE.scene(kind) == null) continue;
                    if (player.getEyePosition().distanceToSqr(pos.getCenter()) > reach * reach) continue;
                    Vec3 away = pos.getCenter().subtract(here);
                    double across = away.dot(right), along = away.dot(forward);
                    Side side;
                    if (dx == 0 && dz == 0) side = dy > 0 ? Side.TOP : Side.BOTTOM;
                    else if (Math.abs(across) >= Math.abs(along)) side = across > 0 ? Side.RIGHT : Side.LEFT;
                    else side = along > 0 ? Side.TOP : Side.BOTTOM;
                    double distance = away.lengthSqr();
                    if (nearest.containsKey(side) && nearest.get(side) <= distance) continue;
                    nearest.put(side, distance);
                    s.neighbors.put(side, pos);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the camera

    /** The camera for this frame, or null for the player's own. */
    @Nullable
    static Pose cameraPose(float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        Station s = station;
        if (player == null || s == null && flight != Flight.LEAVE) return null;
        float p = progress();
        if (flight == Flight.LEAVE && p >= 1F) {
            flight = Flight.NONE;
            if (s == null) FocusCoordinatorBridge.release(OWNER_ID);
            return null;
        }
        Pose end = flight == Flight.LEAVE || to == null ? eyes(player, partialTick) : to;
        if (flight == Flight.NONE || p >= 1F || from == null) return end;
        float e = ease(p);
        Vec3 position = from.position().lerp(end.position(), e);
        if (arc > 0) position = position.add(0, arc * from.position().distanceTo(end.position()) * Math.sin(Math.PI * p), 0);
        return new Pose(position, Mth.rotLerp(e, from.yaw(), end.yaw()), Mth.lerp(e, from.pitch(), end.pitch()));
    }

    /** The field of view for this frame, from the player's own ({@code vanilla}; the saved option is never written). */
    static double fov(double vanilla) {
        return Mth.lerp(fovShare(), vanilla, viewFov());
    }

    /**
     * The work view's field of view: the client option, widened on a window narrower than 16:9 so as much of the station is
     * seen across it.
     */
    private static double viewFov() {
        double fov = ClientConfig.get(ClientConfig.CAMERA_FOV);
        var window = Minecraft.getInstance().getWindow();
        double aspect = window.getWidth() / (double) Math.max(1, window.getHeight());
        if (aspect >= 16.0 / 9.0) return fov;
        double across = 2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) * 16.0 / 9.0);
        return Math.min(MAX_FOV, Math.toDegrees(2 * Math.atan(Math.tan(across / 2) / Math.max(0.2, aspect))));
    }

    private static float fovShare() {
        if (station == null && flight != Flight.LEAVE) return 0F;
        if (flight == Flight.NONE) return station != null ? 1F : 0F;
        return Mth.lerp(ease(progress()), fovFrom, fovTo);
    }

    private static Pose currentPose(LocalPlayer player) {
        Pose pose = cameraPose(1F);
        return pose != null ? pose : eyes(player, 1F);
    }

    private static Pose eyes(LocalPlayer player, float partialTick) {
        return new Pose(player.getEyePosition(partialTick), player.getViewYRot(partialTick), player.getViewXRot(partialTick));
    }

    private static void fly(Flight kind, Pose start, @Nullable Pose end, float seconds, double arcShare, float fovStart, float fovEnd) {
        from = start;
        to = end;
        arc = arcShare;
        fovFrom = fovStart;
        fovTo = fovEnd;
        flightStart = Util.getNanos();
        flightSeconds = seconds;
        flight = seconds > 0 ? kind : Flight.NONE;
    }

    private static float progress() {
        if (flight == Flight.NONE || flightSeconds <= 0) return 1F;
        return Mth.clamp((float) ((Util.getNanos() - flightStart) / (flightSeconds * 1e9)), 0F, 1F);
    }

    private static float ease(float t) {
        return t * t * (3F - 2F * t);
    }

    // ------------------------------------------------------------------ shots

    /** The station at {@code pos} as the work view would show it now, or null when it has no scene or no room for its shot. */
    @Nullable
    private static Station plan(Level level, Entity player, BlockPos pos, WorkLeases.Station kind) {
        WorkViewScene scene = WorkViewScenes.INSTANCE.scene(kind);
        if (scene == null) return null;
        Direction facing = WorkTargets.facing(level, pos);
        Placed placed = place(level, player, pos, facing, scene.shot(options()));
        return placed == null ? null : new Station(pos, kind, facing, scene, placed.pose(), placed.target());
    }

    /**
     * A shot in the world: its camera where the scene puts it, or, where that is in a block or the work is hidden from it,
     * closer along its line of sight to the first place with room around it and a clear view; null with no such place.
     */
    @Nullable
    private static Placed place(Level level, Entity player, BlockPos pos, Direction facing, WorkViewScene.Shot shot) {
        Vec3 authoredCamera = StationLayout.toWorld(pos, facing, shot.position().scale(1 / 16.0));
        Vec3 target = StationLayout.toWorld(pos, facing, shot.target().scale(1 / 16.0));
        if (ClientConfig.get(ClientConfig.CAMERA_FRAMING) == ClientConfig.CameraFraming.LOWER) {
            Vec3 delta = authoredCamera.subtract(target);
            double loweredY = Math.max(3.5 / 16.0, delta.y * 0.65);
            Vec3 loweredCamera = target.add(delta.x * 0.92, loweredY, delta.z * 0.92);
            Placed lowered = alongRay(level, player, pos, loweredCamera, target);
            if (lowered != null) return lowered;
        }
        return alongRay(level, player, pos, authoredCamera, target);
    }

    @Nullable
    private static Placed alongRay(Level level, Entity player, BlockPos pos, Vec3 camera, Vec3 target) {
        for (double t = 1.0; t >= NEAREST - 1e-6; t -= STEP) {
            Vec3 at = target.add(camera.subtract(target).scale(t));
            if (clear(level, player, at, target, pos)) return new Placed(new Pose(at, yaw(at, target), pitch(at, target)), target);
        }
        return null;
    }

    private static boolean clear(Level level, Entity player, Vec3 camera, Vec3 target, BlockPos station) {
        if (!level.noCollision(new AABB(camera, camera).inflate(ROOM))) return false;
        BlockHitResult sight = level.clip(new ClipContext(camera, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return sight.getType() == HitResult.Type.MISS || sight.getBlockPos().equals(station);
    }

    private static float yaw(Vec3 from, Vec3 to) {
        return Mth.wrapDegrees((float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90F);
    }

    private static float pitch(Vec3 from, Vec3 to) {
        double dx = to.x - from.x, dz = to.z - from.z;
        return Mth.wrapDegrees((float) -(Mth.atan2(to.y - from.y, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG));
    }

    /** The player's work-view options as they change the scenes. */
    static WorkViewScene.Options options() {
        return new WorkViewScene.Options(ClientConfig.get(ClientConfig.CAMERA_TRANSITION_SPEED), ClientConfig.get(ClientConfig.REDUCED_MOTION),
                ClientConfig.get(ClientConfig.CAMERA_SIDE) == ClientConfig.Side.LEFT);
    }

    // ------------------------------------------------------------------ what lies under the pointer

    /** The item the station shows in its scene's item zone, when the pointer at ({@code x}, {@code y}) is over it; else empty. */
    static ItemStack zoneItem(double x, double y) {
        Station s = station;
        Minecraft mc = Minecraft.getInstance();
        WorkViewScene.Zone zone = s == null ? null : s.scene.itemZone();
        if (zone == null || mc.level == null) return ItemStack.EMPTY;
        ItemStack item = s.controls.itemShown(mc.level);
        Vec3 dir = item.isEmpty() ? null : ViewRay.through(x, y);
        if (dir == null) return ItemStack.EMPTY;
        Vec3 origin = ViewRay.origin();
        Vec3 a = StationLayout.toLocal(s.pos, s.facing, origin).scale(16);
        Vec3 b = StationLayout.toLocal(s.pos, s.facing, origin.add(dir.scale(8))).scale(16);
        AABB box = new AABB(zone.from(), zone.to());
        return box.contains(a) || box.clip(a, b).isPresent() ? item : ItemStack.EMPTY;
    }

    /**
     * Whether an entity stands between the camera and the work, where it is not drawn while the view is open: across the line
     * of sight, or around the camera itself (a camera brought closer can end up inside a tall one).
     */
    static boolean inTheWay(Entity entity, Vec3 camera) {
        Station s = station;
        if (s == null) return false;
        AABB box = entity.getBoundingBox().inflate(0.1);
        return box.contains(camera) || box.clip(camera, s.target).isPresent();
    }

    /** Leaving the world or disconnecting drops everything without a word. */
    static void reset() {
        station = null;
        pending = null;
        flight = Flight.NONE;
        from = null;
        to = null;
        anchor = null;
        looked = false;
        cameraUnavailable = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.screen instanceof WorkScreen) mc.setScreen(null);
        FocusCoordinatorBridge.release(OWNER_ID);
    }

    private WorkView() {}
}
