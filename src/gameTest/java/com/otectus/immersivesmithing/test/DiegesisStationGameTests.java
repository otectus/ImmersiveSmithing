package com.otectus.immersivesmithing.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.otectus.immersivesmithing.work.station.StationSceneOptions;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.scene.Box;
import com.pockyl.diegesis.api.scene.CameraGlance;
import com.pockyl.diegesis.api.scene.InventoryDrawer;
import com.pockyl.diegesis.api.scene.NodeDefinition;
import com.pockyl.diegesis.api.scene.SceneDefinition;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.station.Authority;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.pockyl.diegesis.api.station.StationType;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.otectus.immersivesmithing.test.TestSupport.STATION;

/**
 * The smithing stations as Diegesis stations: how they are registered, whom the server's open condition admits, the work
 * lease their logic takes and gives back, and the four work-view scenes parsed by the library's own codec with every kind of
 * client option laid over them. The station logic is driven through a context of the library's API, as Diegesis calls it when
 * a player opens and leaves a station; {@link DiegesisSessionGameTests} runs whole sessions of the library.
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiegesisStationGameTests {

    private static Map<WorkLeases.Station, Block> blocks() {
        return Map.of(WorkLeases.Station.FORGE, ModBlocks.SMITHS_FORGE.get(), WorkLeases.Station.ANVIL, ModBlocks.SMITHS_ANVIL.get(),
                WorkLeases.Station.TROUGH, ModBlocks.SMITHS_TROUGH.get(), WorkLeases.Station.GRINDSTONE, ModBlocks.SMITHS_GRINDSTONE.get());
    }

    /** A station in use as its logic sees it, made of the library's public context. */
    private record Context(StationType type, ServerLevel level, BlockPos pos, List<? extends Player> people) implements StationContext {
        @Override
        public BlockState blockState() {
            return level.getBlockState(pos);
        }

        @Override
        public Direction facing() {
            return Direction.NORTH;
        }

        @Override
        public StationState state() {
            return new StationState(type.schema());
        }

        @Override
        public Collection<? extends Player> users() {
            return people;
        }

        @Override
        public void effect(ResourceLocation effect, String node, CompoundTag data) {
        }
    }

    @GameTest(template = "empty")
    public static void everyStationIsAServerDiegesisStation(GameTestHelper h) {
        double reach = ServerConfig.MAX_STATION_DISTANCE.getDefault();
        for (Map.Entry<WorkLeases.Station, Block> entry : blocks().entrySet()) {
            WorkLeases.Station kind = entry.getKey();
            StationType type = SmithingStations.type(kind);
            h.assertTrue(type != null, kind + " is registered as a Diegesis station");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = entry.getValue().defaultBlockState();
                h.assertTrue(state.hasProperty(HorizontalDirectionalBlock.FACING), kind + " has a facing for its scene to turn with");
                state = state.setValue(HorizontalDirectionalBlock.FACING, facing);
                h.assertTrue(Diegesis.stationFor(state).orElse(null) == type, kind + " facing " + facing + " opens its own station");
            }
            h.assertTrue(type.authority() == Authority.SERVER && type.menuBinding() == null, kind + " is checked by the server");
            h.assertTrue(!type.schema().hasItems() && type.schema().controls().isEmpty() && type.schema().tanks().isEmpty(),
                    kind + " offers no library slots, outputs, tanks or controls: every item moves through Smithing's actions");
            h.assertTrue(type.orientation() == StationType.Orientation.BLOCK, kind + " turns its scene with the block, as its model");
            h.assertTrue(type.reach() == reach, kind + " reach " + type.reach() + " is the station distance " + reach);
            h.assertTrue(type.shared() && !type.hidesBlock() && !type.idleLogic(),
                    kind + " leaves exclusivity to the lease and its block to its renderer");
            h.assertTrue(type.scene().equals(type.id()) && SmithingStations.kindOf(type.id()) == kind, kind + " maps back to its kind");
        }
        h.assertTrue(SmithingStations.kindOf(new ResourceLocation("diegesis", "other")) == null, "Another mod's station is no smithing station");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theServerAdmitsOnlyASmithWhoMayWorkThere(GameTestHelper h) {
        h.setBlock(STATION, ModBlocks.SMITHS_FORGE.get());
        BlockPos pos = h.absolutePos(STATION);
        BlockState state = h.getLevel().getBlockState(pos);
        StationType type = SmithingStations.type(WorkLeases.Station.FORGE);
        FakePlayer smith = TestSupport.player(h);
        smith.setShiftKeyDown(true);
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT));
        h.assertTrue(type.openCondition().test(smith, pos, state), "Whether a use opens the view is the client's to decide");
        h.assertTrue(WorkLeases.of(smith) == null, "Being admitted takes nothing yet");
        h.assertFalse(SmithingStations.type(WorkLeases.Station.ANVIL).openCondition().test(smith, pos, state), "A forge is no anvil");
        FakePlayer spectator = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Watcher")) {
            @Override
            public boolean isSpectator() {
                return true;
            }
        };
        spectator.setPos(smith.position());
        h.assertFalse(type.openCondition().test(spectator, pos, state), "A spectator never opens a work view");
        FakePlayer second = TestSupport.player(h);
        try {
            // A World-view hold keeps others out for a few seconds after its last action; the view of its own smith opens.
            h.assertTrue(WorkLeases.acquire(smith, pos, WorkLeases.Station.FORGE, false) != null, "The smith pumps the bellows in World view");
            h.assertFalse(type.openCondition().test(second, pos, state), "Another smith is at the forge");
            h.assertTrue(type.openCondition().test(smith, pos, state), "The smith who holds it opens its view");
        } finally {
            WorkLeases.release(smith, null);
        }
        h.assertTrue(type.openCondition().test(second, pos, state), "Free again");
        // Out of sight: a wall between the smith's eyes and the station, right before it.
        h.setBlock(STATION.south(), net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(STATION.south().above(), net.minecraft.world.level.block.Blocks.STONE);
        smith.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
        h.assertFalse(type.openCondition().test(smith, pos, state), "No view through a wall");
        smith.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE) - 1);
        h.assertFalse(type.openCondition().test(smith, pos, state), "No view from out of reach");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void openingAWorkViewTakesTheFocusedLease(GameTestHelper h) {
        h.setBlock(STATION, ModBlocks.SMITHS_FORGE.get());
        BlockPos pos = h.absolutePos(STATION);
        FakePlayer smith = TestSupport.player(h);
        StationType type = SmithingStations.type(WorkLeases.Station.FORGE);
        Context context = new Context(type, h.getLevel(), pos, List.of(smith));
        StationLogic logic = type.logic().create(context);
        try {
            logic.onOpen(context, smith);
            WorkLeases.Lease lease = WorkLeases.of(smith);
            h.assertTrue(lease != null && lease.focused() && lease.kind == WorkLeases.Station.FORGE && lease.station.pos().equals(pos),
                    "Opening the forge's work view gives the smith a focused lease there");
            h.assertFalse(logic.mayPlace(context, smith, SlotRef.of("any", 0), new ItemStack(Items.IRON_INGOT)), "Library slots take nothing");
            h.assertFalse(logic.mayTake(context, smith, SlotRef.of("any", 0)), "Library slots give nothing");
            logic.tick(context);
            h.assertTrue(WorkLeases.of(smith) == lease, "The open view keeps its lease");
            logic.onClose(context, smith);
            h.assertTrue(WorkLeases.of(smith) == null, "Leaving the view gives the lease back");
        } finally {
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aStationHeldByAnotherSmithRefusesTheView(GameTestHelper h) {
        h.setBlock(STATION, ModBlocks.SMITHS_ANVIL.get());
        BlockPos pos = h.absolutePos(STATION);
        FakePlayer first = TestSupport.player(h);
        FakePlayer second = TestSupport.player(h);
        StationType type = SmithingStations.type(WorkLeases.Station.ANVIL);
        Context context = new Context(type, h.getLevel(), pos, List.of(first, second));
        StationLogic logic = type.logic().create(context);
        logic.onOpen(context, first);
        logic.onOpen(context, second);
        WorkLeases.Lease held = WorkLeases.of(first);
        h.assertTrue(held != null && held.station.pos().equals(pos), "The first smith holds the anvil");
        h.assertTrue(WorkLeases.of(second) == null, "The second smith gets no lease while the first works there");
        // The refused view is ended on the next server task; without a Diegesis session that is a no-op, never an error.
        h.runAfterDelay(2, () -> {
            h.assertTrue(WorkLeases.of(first) == held, "Refusing the second smith leaves the first one's lease alone");
            WorkLeases.release(first, null);
            WorkLeases.release(second, null);
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void closingAViewEndsOnlyItsOwnLease(GameTestHelper h) {
        h.setBlock(STATION, ModBlocks.SMITHS_FORGE.get());
        h.setBlock(STATION.east(), ModBlocks.SMITHS_ANVIL.get());
        BlockPos forge = h.absolutePos(STATION);
        BlockPos anvil = h.absolutePos(STATION.east());
        FakePlayer smith = TestSupport.player(h);
        StationType forgeType = SmithingStations.type(WorkLeases.Station.FORGE);
        StationType anvilType = SmithingStations.type(WorkLeases.Station.ANVIL);
        Context atForge = new Context(forgeType, h.getLevel(), forge, List.of(smith));
        Context atAnvil = new Context(anvilType, h.getLevel(), anvil, List.of(smith));
        StationLogic forgeLogic = forgeType.logic().create(atForge);
        StationLogic anvilLogic = anvilType.logic().create(atAnvil);
        try {
            forgeLogic.onOpen(atForge, smith);
            anvilLogic.onClose(atAnvil, smith);
            WorkLeases.Lease lease = WorkLeases.of(smith);
            h.assertTrue(lease != null && lease.station.pos().equals(forge), "Leaving another station keeps the forge's lease");
            // Going over to a neighbour: Diegesis closes the station left, then opens the next one.
            forgeLogic.onClose(atForge, smith);
            anvilLogic.onOpen(atAnvil, smith);
            lease = WorkLeases.of(smith);
            h.assertTrue(lease != null && lease.focused() && lease.station.pos().equals(anvil), "The lease follows the smith to the neighbour");
            // The server ending a focused lease ends its view; with no Diegesis session there is nothing to close.
            WorkLeases.release(smith, Component.translatable("message.immersive_smithing.session_interrupted"));
            h.assertTrue(WorkLeases.of(smith) == null, "Released");
        } finally {
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyWorkViewSceneParsesWithEveryOption(GameTestHelper h) {
        List<StationSceneOptions.Options> variants = List.of(
                new StationSceneOptions.Options(55, 1.0, false, false),
                new StationSceneOptions.Options(90, 0.0, false, true),
                new StationSceneOptions.Options(30, 3.0, true, false),
                new StationSceneOptions.Options(70, 0.5, false, true),
                // Very slow flights stop at the longest Diegesis accepts.
                new StationSceneOptions.Options(55, 0.01, false, false));
        for (WorkLeases.Station kind : WorkLeases.Station.values()) {
            ResourceLocation id = SmithingStations.type(kind).id();
            JsonObject authored = read(h, "/assets/" + id.getNamespace() + "/diegesis/stations/" + id.getPath() + ".json");
            float authoredX = authored.getAsJsonObject("camera").getAsJsonArray("position").get(0).getAsFloat();
            for (StationSceneOptions.Options options : variants) {
                var result = SceneDefinition.CODEC.parse(JsonOps.INSTANCE, StationSceneOptions.apply(authored.deepCopy(), options));
                h.assertTrue(result.error().isEmpty(), id + " " + options + " parses: " + result.error().map(e -> e.message()).orElse(""));
                SceneDefinition scene = result.result().orElseThrow();
                boolean cut = options.reducedMotion() || options.transitionSpeed() <= 0;
                float transition = cut ? StationSceneOptions.CUT : Math.min(10F, (float) (0.4 / options.transitionSpeed()));
                h.assertTrue(scene.camera().fov() == options.fov(), id + " uses the player's field of view");
                h.assertTrue(Math.abs(scene.camera().transition() - transition) < 1e-4, id + " flies at the player's speed: " + scene.camera().transition());
                float x = scene.camera().position().x();
                h.assertTrue(Math.abs(x - (options.mirror() ? 16F - authoredX : authoredX)) < 1e-4, id + " favours the player's side");
                h.assertTrue(scene.hud().slide() == !options.reducedMotion(), id + " slides the HUD unless motion is reduced");
                h.assertTrue(!scene.idleVisible() && scene.nodes().stream().allMatch(DiegesisStationGameTests::isHoverZone),
                        id + " draws nothing and offers nothing of its own: the renderers draw the work, Smithing's actions do it");
                h.assertTrue(scene.nodes().stream().map(NodeDefinition::id).toList().equals(kind == WorkLeases.Station.TROUGH ? List.of() : List.of("item")),
                        id + " has one hover zone, for the item its renderer shows");
                h.assertTrue(scene.ui().hidePlayer(), id + " hides the smith's own body, so one hammer is on screen");
                h.assertTrue(!scene.clearView().particles() && scene.clearView().blocks(), id + " clears blocks but keeps sparks and steam");
                h.assertTrue(scene.clearView().fade() == (cut ? 0F : 1F), id + " fades those blocks over the flight, and without one takes them at once");
                h.assertTrue(scene.hud().keepVignette(), id + " keeps what covers the whole screen (frost, a pumpkin) as in the world");
                InventoryDrawer drawer = scene.inventoryDrawer().orElse(null);
                h.assertTrue(drawer != null && drawer.keepsHotbar() && drawer.side() == InventoryDrawer.Side.BOTTOM,
                        id + " keeps the hotbar, and the left and right edges for neighbouring stations");
                h.assertTrue(scene.camera().neighbors().enabled(), id + " reaches the stations beside it");
                h.assertTrue(!cut || scene.camera().neighbors().time() == StationSceneOptions.NEIGHBOR_CUT,
                        id + " flies over to a neighbour as fast as Diegesis allows when the player asked for cuts");
                if (kind == WorkLeases.Station.ANVIL) {
                    CameraGlance fitting = scene.camera().glances().stream().filter(g -> g.id().equals("fitting")).findFirst().orElse(null);
                    h.assertTrue(fitting != null && fitting.edge().isEmpty() && !fitting.backOnTake(),
                            "The anvil's fitting close-up is a glance only code starts and ends");
                }
            }
        }
        h.succeed();
    }

    /** A node that can only be pointed at: nothing drawn, nothing taken, turned, poured or lit. */
    private static boolean isHoverZone(NodeDefinition node) {
        return node.collider().isPresent() && node.visual().isEmpty() && !node.isInteractive() && node.tank().isEmpty() && node.emitter().isEmpty()
                && node.light().isEmpty() && node.dropZone().isEmpty() && !node.takesItems() && !node.strokes() && !node.trigger()
                && node.feedback().marks().isEmpty() && node.children().isEmpty();
    }

    /** The hover zones lie where the renderers draw the items: the finished piece, the piece on the rest, the pinned drawing. */
    @GameTest(template = "empty")
    public static void hoverZonesLieOnTheItemsTheRenderersDraw(GameTestHelper h) {
        Map<WorkLeases.Station, Vec3> items = Map.of(WorkLeases.Station.ANVIL, StationLayout.ANVIL_WORK_CENTER.add(0, 0.03, 0),
                WorkLeases.Station.GRINDSTONE, StationLayout.GRINDSTONE_REST.add(0, 0.01, 0),
                WorkLeases.Station.FORGE, new Vec3(1.5 / 16, 14.05 / 16, 10.75 / 16));
        items.forEach((kind, at) -> {
            ResourceLocation id = SmithingStations.type(kind).id();
            JsonObject json = read(h, "/assets/" + id.getNamespace() + "/diegesis/stations/" + id.getPath() + ".json");
            SceneDefinition scene = SceneDefinition.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow();
            Box zone = scene.nodes().get(0).collider().orElseThrow();
            Vec3 p = at.scale(16);
            h.assertTrue(p.x > zone.from().x() && p.x < zone.to().x() && p.y > zone.from().y() && p.y < zone.to().y()
                    && p.z > zone.from().z() && p.z < zone.to().z(), id + ": the item at " + p + " lies in the zone " + zone);
        });
        h.succeed();
    }

    private static JsonObject read(GameTestHelper h, String path) {
        try (InputStream in = DiegesisStationGameTests.class.getResourceAsStream(path)) {
            h.assertTrue(in != null, path + " is packaged");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    private DiegesisStationGameTests() {}
}
