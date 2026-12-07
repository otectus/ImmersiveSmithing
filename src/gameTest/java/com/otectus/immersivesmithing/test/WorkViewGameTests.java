package com.otectus.immersivesmithing.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.network.packet.WorkActionPacket;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.WorkViewScene;
import com.otectus.immersivesmithing.work.WorkViews;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static com.otectus.immersivesmithing.test.TestSupport.STATION;

/**
 * The stations' work views on the server ({@link WorkViews}): whom a request admits and what the others are told, the focused
 * lease a view holds and gives back, going over to a station beside it, the server ending a view, and the four scenes the
 * client frames them by ({@link WorkViewScene}), read as packaged with every kind of option laid over them. Requests go
 * through {@link SmithingActionService}, as a client's {@code WorkActionPacket} does; the answers the server would send are
 * recorded here instead.
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorkViewGameTests {
    /** The answers the server gave, as "open|closed x, y, z uuid". */
    private static final List<String> ANSWERS = new CopyOnWriteArrayList<>();
    private static final Set<BlockPos> PROTECTED = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    static {
        WorkViews.answerWith(new WorkViews.Answers() {
            @Override
            public void opened(ServerPlayer player, BlockPos pos) {
                ANSWERS.add("open " + pos.toShortString() + " " + player.getUUID());
                WorkViews.NETWORK.opened(player, pos);
            }

            @Override
            public void closed(ServerPlayer player, BlockPos pos) {
                ANSWERS.add("closed " + pos.toShortString() + " " + player.getUUID());
                WorkViews.NETWORK.closed(player, pos);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (!event.getLevel().isClientSide() && PROTECTED.contains(event.getPos())) event.setCanceled(true);
        });
    }

    /** A test smith in front of the station who remembers what the server tells them. */
    private static class Smith extends FakePlayer {
        final List<String> told = new ArrayList<>();

        Smith(GameTestHelper h) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "SmithTest"));
            BlockPos pos = h.absolutePos(STATION);
            setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        }

        @Override
        public boolean hasDisconnected() {
            return false;
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            if (message.getContents() instanceof TranslatableContents contents) told.add(contents.getKey().replace("message.immersive_smithing.", ""));
        }
    }

    private static List<String> answersOf(Player player) {
        String id = " " + player.getUUID();
        return ANSWERS.stream().filter(line -> line.endsWith(id)).map(line -> line.substring(0, line.length() - id.length())).toList();
    }

    private static String open(BlockPos pos) {
        return "open " + pos.toShortString();
    }

    private static String closed(BlockPos pos) {
        return "closed " + pos.toShortString();
    }

    /** What a client's request says to the server: {@code action} at {@code pos}, aimed at the station that stands there now. */
    private static void send(ServerPlayer player, BlockPos pos, WorkAction action) {
        send(player, pos, action, SmithingActionService.instanceOf(player.level().getBlockEntity(pos)));
    }

    private static void send(ServerPlayer player, BlockPos pos, WorkAction action, int instance) {
        SmithingActionService.handle(player, new WorkActionPacket(pos, instance, action, SEQUENCE.incrementAndGet(), -1, 0F, 0F, 0));
    }

    private static BlockPos place(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        return h.absolutePos(at);
    }

    @GameTest(template = "empty")
    public static void aWorkViewIsOneFocusedLease(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        Smith smith = new Smith(h);
        try {
            send(smith, forge, WorkAction.FOCUS);
            WorkLeases.Lease lease = WorkLeases.of(smith);
            h.assertTrue(lease != null && lease.focused() && lease.kind == WorkLeases.Station.FORGE && lease.station.pos().equals(forge),
                    "Asking for the forge's work view gives the smith a focused lease there");
            h.assertTrue(answersOf(smith).equals(List.of(open(forge))), "and the client is told it is open: " + answersOf(smith));
            send(smith, forge, WorkAction.FOCUS);
            h.assertTrue(WorkLeases.of(smith) == lease && answersOf(smith).size() == 1, "Saying so again only keeps the lease alive");
            send(smith, forge, WorkAction.RELEASE);
            h.assertTrue(WorkLeases.of(smith) == null, "Leaving the view gives the lease back");
            h.assertTrue(answersOf(smith).size() == 1, "and the client, which left, is told nothing: " + answersOf(smith));
            h.assertTrue(smith.told.isEmpty(), "Nothing to complain about: " + smith.told);
        } finally {
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aProtectedStationSaysSoAndNeverOpens(GameTestHelper h) {
        BlockPos anvil = place(h, STATION, ModBlocks.SMITHS_ANVIL.get());
        Smith smith = new Smith(h);
        PROTECTED.add(anvil);
        try {
            send(smith, anvil, WorkAction.FOCUS);
            h.assertTrue(smith.told.equals(List.of("station_protected")), "A claim or spawn protection: the smith is told why, once: " + smith.told);
            h.assertTrue(WorkLeases.of(smith) == null, "Nothing was taken");
            h.assertTrue(answersOf(smith).equals(List.of(closed(anvil))), "and the client stops waiting: " + answersOf(smith));
        } finally {
            PROTECTED.remove(anvil);
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBusyStationSaysSoAndNeverOpens(GameTestHelper h) {
        BlockPos anvil = place(h, STATION, ModBlocks.SMITHS_ANVIL.get());
        Smith first = new Smith(h), second = new Smith(h);
        try {
            send(first, anvil, WorkAction.FOCUS);
            WorkLeases.Lease held = WorkLeases.of(first);
            send(second, anvil, WorkAction.FOCUS);
            h.assertTrue(second.told.equals(List.of("station_in_use")), "The second smith is told why, once: " + second.told);
            h.assertTrue(WorkLeases.of(second) == null && answersOf(second).equals(List.of(closed(anvil))), "and gets no view");
            h.assertTrue(held != null && WorkLeases.of(first) == held, "The first smith's work is left alone");
            send(first, anvil, WorkAction.RELEASE);
            send(second, anvil, WorkAction.FOCUS);
            h.assertTrue(WorkLeases.of(second) != null && answersOf(second).equals(List.of(closed(anvil), open(anvil))),
                    "The anvil is free again once the first smith has left");
        } finally {
            WorkLeases.release(first, null);
            WorkLeases.release(second, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aWorkViewNeedsReachSightAndTheStationAimedAt(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        Smith smith = new Smith(h);
        try {
            send(smith, forge, WorkAction.FOCUS, SmithingActionService.instanceOf(h.getLevel().getBlockEntity(forge)) + 1);
            h.assertTrue(smith.told.equals(List.of("station_changed")) && WorkLeases.of(smith) == null, "A replaced station: " + smith.told);
            smith.told.clear();
            smith.setPos(forge.getX() + 0.5, forge.getY(), forge.getZ() - ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE) - 1);
            send(smith, forge, WorkAction.FOCUS);
            h.assertTrue(smith.told.equals(List.of("too_far")) && WorkLeases.of(smith) == null, "Out of reach: " + smith.told);
            smith.told.clear();
            // A wall between the smith's eyes and the station, right before it.
            h.setBlock(STATION.south(), Blocks.STONE);
            h.setBlock(STATION.south().above(), Blocks.STONE);
            smith.setPos(forge.getX() + 0.5, forge.getY(), forge.getZ() + 2.5);
            send(smith, forge, WorkAction.FOCUS);
            h.assertTrue(smith.told.equals(List.of("too_far")) && WorkLeases.of(smith) == null, "Out of sight: " + smith.told);
            BlockPos nothing = h.absolutePos(STATION.north(2));
            send(smith, nothing, WorkAction.FOCUS);
            h.assertTrue(answersOf(smith).equals(List.of(closed(forge), closed(forge), closed(forge), closed(nothing))),
                    "Every refusal answers, so no client waits: " + answersOf(smith));
        } finally {
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSpectatorNeverOpensAWorkView(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        Smith watcher = new Smith(h) {
            @Override
            public boolean isSpectator() {
                return true;
            }
        };
        send(watcher, forge, WorkAction.FOCUS);
        h.assertTrue(WorkLeases.of(watcher) == null, "A spectator holds no station");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void goingOverMovesTheLease(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        BlockPos anvil = place(h, STATION.east(), ModBlocks.SMITHS_ANVIL.get());
        BlockPos trough = place(h, STATION.west(), ModBlocks.SMITHS_TROUGH.get());
        Smith smith = new Smith(h), other = new Smith(h);
        try {
            send(smith, forge, WorkAction.FOCUS);
            send(smith, anvil, WorkAction.FOCUS);
            WorkLeases.Lease lease = WorkLeases.of(smith);
            h.assertTrue(lease != null && lease.focused() && lease.station.pos().equals(anvil), "From the forge over to the anvil beside it");
            h.assertTrue(answersOf(smith).equals(List.of(open(forge), open(anvil))), "The forge left is not closed under the client: " + answersOf(smith));
            h.assertTrue(WorkLeases.holder(h.getLevel(), forge) == null, "The forge is free for another smith at once");
            send(other, forge, WorkAction.FOCUS);
            h.assertTrue(WorkLeases.of(other) != null, "who takes it");
            // Over to a station that turns the smith away: the view ends, and the station left stays free.
            PROTECTED.add(trough);
            send(smith, trough, WorkAction.FOCUS);
            h.assertTrue(WorkLeases.of(smith) == null && answersOf(smith).get(2).equals(closed(trough)), "Refused there: " + answersOf(smith));
            h.assertTrue(WorkLeases.holder(h.getLevel(), anvil) == null, "and the anvil left is not held by a smith whose view ended");
        } finally {
            PROTECTED.remove(trough);
            WorkLeases.release(smith, null);
            WorkLeases.release(other, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theServerEndingAFocusedLeaseClosesItsView(GameTestHelper h) {
        BlockPos trough = place(h, STATION, ModBlocks.SMITHS_TROUGH.get());
        Smith smith = new Smith(h);
        try {
            send(smith, trough, WorkAction.FOCUS);
            WorkLeases.release(smith, Component.translatable("message.immersive_smithing.session_interrupted"));
            h.assertTrue(WorkLeases.of(smith) == null, "Interrupted: the lease ends");
            h.assertTrue(answersOf(smith).equals(List.of(open(trough), closed(trough))), "and so does the client's view: " + answersOf(smith));
            // A World-view hold is no view: ending it tells no client to close anything.
            h.assertTrue(WorkLeases.acquire(smith, trough, WorkLeases.Station.TROUGH, false) != null, "Working the trough in World view");
            WorkLeases.release(smith, null);
            h.assertTrue(answersOf(smith).size() == 2, "Ended quietly: " + answersOf(smith));
        } finally {
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ the scenes

    private static WorkViewScene scene(GameTestHelper h, WorkLeases.Station kind) {
        String path = "/assets/" + ImmersiveSmithing.MOD_ID + "/work_views/smiths_" + kind.name().toLowerCase(java.util.Locale.ROOT) + ".json";
        try (InputStream in = WorkViewGameTests.class.getResourceAsStream(path)) {
            h.assertTrue(in != null, path + " is packaged");
            return WorkViewScene.parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (java.io.IOException | IllegalArgumentException e) {
            throw new IllegalStateException(path + ": " + e.getMessage(), e);
        }
    }

    @GameTest(template = "empty")
    public static void everyWorkViewSceneReadsWithEveryOption(GameTestHelper h) {
        List<WorkViewScene.Options> variants = List.of(WorkViewScene.Options.DEFAULT, new WorkViewScene.Options(0.0, false, true),
                new WorkViewScene.Options(3.0, true, false), new WorkViewScene.Options(0.5, false, true),
                // Very slow flights stop at the longest one.
                new WorkViewScene.Options(0.01, false, false));
        for (WorkLeases.Station kind : WorkLeases.Station.values()) {
            WorkViewScene scene = scene(h, kind);
            Vec3 camera = scene.camera().position(), target = scene.camera().target();
            h.assertTrue(camera.z < 0 && camera.y > target.y, kind + " is seen from in front of the station and above the work");
            h.assertTrue(scene.neighborRange() == 3, kind + " reaches the stations up to three blocks beside it");
            h.assertTrue(scene.glances().keySet().equals(kind == WorkLeases.Station.ANVIL ? Set.of("fitting") : Set.of()),
                    kind + ": only the anvil has a close-up, for fitting");
            h.assertTrue((scene.itemZone() == null) == (kind == WorkLeases.Station.TROUGH), kind + ": an item zone where the renderer shows an item");
            for (WorkViewScene.Options options : variants) {
                boolean cut = options.reducedMotion() || options.transitionSpeed() <= 0;
                float transition = cut ? 0F : Math.min(WorkViewScene.MAX_FLIGHT, (float) (0.4 / options.transitionSpeed()));
                float over = cut ? 0F : Math.min(WorkViewScene.MAX_NEIGHBOR_FLIGHT, (float) (0.45 / options.transitionSpeed()));
                h.assertTrue(Math.abs(scene.transitionSeconds(options) - transition) < 1e-4, kind + " " + options + " flies in at the player's speed");
                h.assertTrue(Math.abs(scene.neighborSeconds(options) - over) < 1e-4, kind + " " + options + " flies over at the player's speed");
                double x = scene.shot(options).position().x;
                h.assertTrue(Math.abs(x - (options.mirror() ? 16 - camera.x : camera.x)) < 1e-6, kind + " favours the player's side");
                if (kind == WorkLeases.Station.ANVIL) {
                    WorkViewScene.Shot fitting = scene.glance("fitting", options);
                    h.assertTrue(fitting != null && fitting.position().distanceTo(fitting.target()) < camera.distanceTo(target),
                            "The anvil's fitting close-up comes closer");
                    h.assertTrue(Math.abs(scene.glanceSeconds("fitting", options) - (cut ? 0F : Math.min(WorkViewScene.MAX_FLIGHT,
                            (float) (0.45 / options.transitionSpeed())))) < 1e-4, "and flies there at the player's speed");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBrokenSceneIsRefusedByItsField(GameTestHelper h) {
        String[][] broken = {
                {"{}", "camera"},
                {"{\"camera\": {\"position\": [1, 2], \"target\": [8, 8, 8]}}", "camera.position"},
                {"{\"camera\": {\"position\": [8, 8, 8], \"target\": [8, 8, 8]}}", "stands on its target"},
                {"{\"camera\": {\"position\": [8, 30, -4], \"target\": [8, 8, 8]}, \"transition\": -1}", "transition"},
                {"{\"camera\": {\"position\": [8, 30, -4], \"target\": [8, 8, 8]}, \"glances\": {\"fitting\": {\"position\": [1, 2, 3]}}}", "glances.fitting.target"},
                {"{\"camera\": {\"position\": [8, 30, -4], \"target\": [8, 8, 8]}, \"neighbors\": {\"range\": 40}}", "range"},
                {"{\"camera\": {\"position\": [8, 30, \"x\"], \"target\": [8, 8, 8]}}", "camera.position"}};
        for (String[] test : broken) {
            try {
                WorkViewScene.parse(JsonParser.parseString(test[0]).getAsJsonObject());
                h.fail("Accepted: " + test[0]);
            } catch (IllegalArgumentException e) {
                h.assertTrue(e.getMessage().contains(test[1]), test[0] + " names " + test[1] + ": " + e.getMessage());
            }
        }
        JsonObject lenient = JsonParser.parseString("{\"$comment\": \"\", \"camera\": {\"position\": [8, 30, -4], \"target\": [8, 8, 8]},"
                + " \"clear_view\": {\"particles\": false}}").getAsJsonObject();
        WorkViewScene scene = WorkViewScene.parse(lenient);
        h.assertTrue(scene.transition() == 0.4F && scene.neighborRange() == 3 && scene.itemZone() == null && scene.glances().isEmpty(),
                "Fields it does not know (an old pack's) are passed over, and what is left out takes its default");
        h.succeed();
    }

    /** The item zones lie where the renderers draw the items: the finished piece, the piece on the rest, the pinned drawing. */
    @GameTest(template = "empty")
    public static void itemZonesLieOnTheItemsTheRenderersDraw(GameTestHelper h) {
        Map<WorkLeases.Station, Vec3> items = Map.of(WorkLeases.Station.ANVIL, StationLayout.ANVIL_WORK_CENTER.add(0, 0.03, 0),
                WorkLeases.Station.GRINDSTONE, StationLayout.GRINDSTONE_REST.add(0, 0.01, 0),
                WorkLeases.Station.FORGE, new Vec3(1.5 / 16, 14.05 / 16, 10.75 / 16));
        items.forEach((kind, at) -> {
            WorkViewScene.Zone zone = scene(h, kind).itemZone();
            h.assertTrue(zone != null && zone.contains(at.scale(16)), kind + ": the item at " + at.scale(16) + " lies in the zone " + zone);
        });
        h.succeed();
    }

    private WorkViewGameTests() {}
}
