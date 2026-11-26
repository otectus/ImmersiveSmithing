package com.otectus.immersivesmithing.packtest;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.client.station.StationScenes;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.client.work.WorkKeys;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.network.packet.OpenMakersMarkPacket;
import com.otectus.immersivesmithing.quality.MakersMark;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.station.MenuBinding;
import com.pockyl.diegesis.impl.client.ClientStations;
import com.pockyl.diegesis.impl.client.DiegesisClientRuntime;
import com.pockyl.diegesis.impl.client.focus.FocusController;
import com.pockyl.diegesis.impl.client.focus.FocusScreen;
import com.pockyl.diegesis.impl.client.render.ClearBlocks;
import com.pockyl.diegesis.impl.client.scene.SceneLibrary;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The work views' edges on this client, after the hands-on run and through the same inputs: a round with the keyboard alone,
 * item tooltips and recipe keys, other mods' stations beside the forge and back, Escape, a view asked for again while its
 * camera flies back, a click another mod takes first, a protected station, a station without its scene, screens over a view
 * (and the view ending under one), a hold under a screen, and blocks and stations fading out of the camera's way. Each step
 * waits for what it needs and fails its own check after a while instead of waiting forever.
 */
final class WorkViewPackTest {
    /** Other mods' stations, as any mod could add them: on vanilla blocks no progression mod locks, their scenes in this agent's assets. */
    private static final ResourceLocation ELSEWHERE = new ResourceLocation(PackTestAgent.MOD_ID, "elsewhere");
    /** One that works through its block's own menu. */
    private static final ResourceLocation BY_MENU = new ResourceLocation(PackTestAgent.MOD_ID, "by_menu");
    private static final int PATIENCE = 120;

    /** Stands in for a mod that takes the click on this client before Diegesis hears of it, and for a claim on the server. */
    @Nullable
    private static volatile BlockPos takenOnClient, protectedOnServer;

    private record Step(String name, BiPredicate<Minecraft, Integer> done) {}

    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private final Map<String, Object> checks;
    private final Consumer<String> shot;
    private final BlockPos forge, anvil, grindstone, beside, shelf;
    private final Vec3 stand;
    private int age;
    private volatile int serverUnits, serverIngots;
    private volatile long serverPump;
    private volatile boolean serverLease, serverContact;
    private String label = "", neighbour = "none";
    private long pump;

    /** From the agent's constructor, on both sides. */
    static void registerStations() {
        Diegesis.station(ELSEWHERE).blocks(Blocks.CHISELED_QUARTZ_BLOCK).register();
        if (FMLEnvironment.dist.isClient()) Diegesis.station(BY_MENU).blocks(Blocks.DROPPER).menu(MenuBinding.of(MenuType.GENERIC_3x3).build()).register();
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            BlockPos refused = event.getLevel().isClientSide() ? takenOnClient : protectedOnServer;
            if (event.getPos().equals(refused)) event.setCanceled(true);
        });
    }

    WorkViewPackTest(BlockPos forge, BlockPos anvil, BlockPos grindstone, Vec3 stand, Map<String, Object> checks, Consumer<String> shot) {
        this.forge = forge;
        this.anvil = anvil;
        this.grindstone = grindstone;
        this.beside = forge.west(2);
        this.shelf = anvil.offset(-12, 0, 0);
        this.stand = stand;
        this.checks = checks;
        this.shot = shot;
        script();
    }

    /** One client tick; true once every step has run. */
    boolean tick(Minecraft mc) {
        Step step = steps.peek();
        if (step == null) return true;
        boolean done = step.done.test(mc, age++);
        if (!done && age > PATIENCE) {
            checks.put("work_view_step_" + step.name, false);
            ImmersiveSmithing.LOGGER.error("PACKTEST work view step {} did not happen; screen {}, focused {}, notice '{}', last neighbour {}", step.name,
                    mc.screen, DiegesisClient.focusedStation().map(v -> v.type().id() + " at " + v.pos()).orElse("none"), StationNotices.latest(),
                    neighbour);
            done = true;
        }
        if (done) {
            steps.poll();
            age = 0;
        }
        return steps.isEmpty();
    }

    private void script() {
        step("stage", (mc, t) -> {
            if (t == 0) stage(mc);
            return t > 20;
        });

        // ---- with the keyboard alone: in with the Work at station key, a part chosen with the arrow keys and used with the
        // action key (a movement key goes over and Escape leaves further down)
        idle();
        step("keyboard_look", (mc, t) -> {
            if (t == 0) lookAtForge(mc);
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(forge);
        });
        run("keyboard_in", mc -> KeyMapping.click(WorkKeys.FOCUS.getKey()));
        step("keyboard_view", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready() || !StationFocus.isStationScreen(mc.screen)) return false;
            checks.put("keyboard_opens_work_view", true);
            return true;
        });
        run("keyboard_selects", mc -> {
            label = label();
            tap(mc, ScreenInput.key(WorkKeys.NEXT, GLFW.GLFW_KEY_RIGHT));
            String next = label();
            tap(mc, ScreenInput.key(WorkKeys.PREVIOUS, GLFW.GLFW_KEY_LEFT));
            checks.put("keyboard_selects_parts", !next.isEmpty() && !next.equals(label) && label().equals(label));
        });
        step("keyboard_acts", (mc, t) -> {
            if (t == 0) readForge(mc);
            if (t == 4) {
                pump = serverPump;
                for (int i = 0; i < 8 && !aimedAt(WorkTargets.Kind.BELLOWS); i++) tap(mc, ScreenInput.key(WorkKeys.NEXT, GLFW.GLFW_KEY_RIGHT));
                tap(mc, ScreenInput.key(WorkKeys.ACT, GLFW.GLFW_KEY_ENTER));
            }
            if (t == 12) readForge(mc);
            if (t < 16) return false;
            checks.put("keyboard_acts_on_part", serverPump > pump);
            return true;
        });

        // ---- the pinned drawing read with the pointer, and its recipe
        pointAt("forge_plan", mc -> local(forge, 1.5 / 16, 14.1 / 16, 10.75 / 16));
        run("forge_plan_tooltip", mc -> {
            checks.put("forge_plan_tooltip", StationFocus.pointedItem().is(Items.IRON_SWORD));
            shot.accept("packtest_forge_plan_tooltip");
        });
        if (ModList.get().isLoaded("jei")) {
            run("jei_key", mc -> tap(mc, GLFW.GLFW_KEY_R));
            step("jei_page_over_work_view", (mc, t) -> {
                if (mc.screen == null || StationFocus.isStationScreen(mc.screen) || t < 5) return false;
                checks.put("jei_page_over_work_view", mc.screen.getClass().getName().startsWith("mezz.jei.") && DiegesisClient.isFocused());
                shot.accept("packtest_jei_over_work_view");
                mc.screen.onClose();
                return true;
            });
            step("jei_page_returns_to_work_view", (mc, t) -> {
                if (t < 5) return false;
                checks.put("jei_page_returns_to_work_view", StationFocus.focusedOn(forge) && StationFocus.isStationScreen(mc.screen));
                return true;
            });
        }
        run("pointer_off", mc -> FocusScreen.forcedMouse = null);

        // ---- another mod's station beside the forge, and back
        goOver(forge, beside);
        step("another_mods_station", (mc, t) -> {
            if (!workingAt(ELSEWHERE)) return false;
            checks.put("another_mods_station_reached", true);
            readLease(mc);
            return t > 10;
        });
        run("away_status", mc -> {
            checks.put("away_status_shown", forge.equals(StationFocus.awayFrom()));
            String spoken = WorkHud.narrationAway(mc.level, forge, WorkLeases.Station.FORGE).getString();
            String left = I18n.get("hud.immersive_smithing.away", I18n.get("block.immersive_smithing.smiths_forge")) + ". ";
            checks.put("away_status_spoken", spoken.startsWith(left) && spoken.length() > left.length());
            checks.put("lease_given_back_elsewhere", !serverLease);
            shot.accept("packtest_away_status");
        });
        goOver(beside, forge);
        step("back_from_another_mods_station", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready()) return false;
            checks.put("back_from_another_mods_station", StationFocus.awayFrom() == null);
            return true;
        });

        // ---- the same at a station that works through its block's own menu
        step("menu_station", (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> level.setBlockAndUpdate(beside, Blocks.DROPPER.defaultBlockState()));
            return t > 10;
        });
        goOver(forge, beside);
        step("menu_station_reached", (mc, t) -> {
            if (!workingAt(BY_MENU) || !(mc.player.containerMenu instanceof DispenserMenu)) return false;
            checks.put("menu_station_reached", StationFocus.isStationScreen(mc.screen));
            readLease(mc);
            return t > 10;
        });
        run("menu_station_away_status", mc -> {
            checks.put("menu_station_away_status_shown", forge.equals(StationFocus.awayFrom()));
            checks.put("lease_given_back_at_menu_station", !serverLease);
        });
        goOver(beside, forge);
        step("back_from_menu_station", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready()) return false;
            if (t < 10) readLease(mc);
            if (t < 16) return false;
            checks.put("back_from_menu_station", serverLease && mc.player.containerMenu == mc.player.inventoryMenu);
            return true;
        });

        // ---- leaving with Escape, and asking again while the camera still flies back
        run("escape", mc -> tap(mc, GLFW.GLFW_KEY_ESCAPE));
        step("escape_leaves", (mc, t) -> {
            if (DiegesisClient.isFocused()) return false;
            checks.put("escape_leaves_work_view", mc.screen == null);
            return true;
        });
        view(forge);
        run("leave", mc -> StationFocus.leave());
        step("again_while_flying_back", (mc, t) -> {
            if (t < 2) return false;
            boolean flying = DiegesisClient.isFocused() && mc.screen == null;
            checks.put("work_view_again_while_flying_back", flying && StationFocus.request(top(forge)));
            return true;
        });
        step("again_arrives", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready()) return false;
            checks.put("work_view_again_arrives", true);
            return true;
        });
        idle();

        // ---- a click another mod takes first: no view, no use of what is in hand, and nothing left over for the next use
        run("taken_click_hand", mc -> mc.player.getInventory().selected = 2);
        step("taken_click_look", (mc, t) -> {
            if (t == 0) lookAtForge(mc);
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(forge);
        });
        step("taken_click", (mc, t) -> {
            if (t == 0) {
                readForge(mc);
                return false;
            }
            if (t < 4) return false;
            if (t == 4) {
                label = serverUnits + "/" + serverIngots;
                takenOnClient = forge;
                boolean opened = StationFocus.request((BlockHitResult) mc.hitResult);
                takenOnClient = null;
                checks.put("taken_click_opens_nothing", !opened && !DiegesisClient.isFocused());
                return false;
            }
            if (t == 9) readForge(mc);
            return t > 12;
        });
        run("taken_click_no_use", mc -> {
            checks.put("taken_click_is_no_use", label.equals(serverUnits + "/" + serverIngots));
            // The next, ordinary use with ingots in hand is the forge's own: no view from the request before it.
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        step("ordinary_use", (mc, t) -> {
            if (t == 8) readForge(mc);
            if (t < 12) return false;
            checks.put("ordinary_use_opens_no_view", !DiegesisClient.isFocused());
            checks.put("ordinary_use_reaches_the_forge", !label.equals(serverUnits + "/" + serverIngots));
            return true;
        });

        // ---- a protected station: the view is refused, and the smith reads why
        step("protected_look", (mc, t) -> {
            if (t == 0) {
                mc.player.getInventory().selected = 1;
                StationNotices.clear();
                protectedOnServer = anvil;
                onServer(mc, (level, player) -> SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(anvil).add(0, 0.45, 0)));
            }
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(anvil);
        });
        run("protected_use", mc -> KeyMapping.click(mc.options.keyUse.getKey()));
        step("protected_station", (mc, t) -> {
            if (t < 30 || DiegesisClient.isFocused()) return false;
            checks.put("protected_station_says_so", StationNotices.latest().equals(I18n.get("message.immersive_smithing.station_protected")));
            checks.put("protected_station_stays_shut", mc.screen == null);
            protectedOnServer = null;
            return true;
        });

        // ---- no scene to show a station by: its work view stays shut and says so, and World view is left to work in
        run("missing_scene", mc -> {
            var scenes = StationScenes.INSTANCE.load(Map.of());
            boolean opened = StationFocus.request(top(anvil));
            checks.put("missing_scene_opens_no_view", !opened && !DiegesisClient.isFocused()
                    && StationNotices.latest().equals(I18n.get("message.immersive_smithing.no_work_view")));
            StationScenes.INSTANCE.load(scenes);
        });

        // ---- screens over a view: back to it, and nothing left when it ended under one
        view(anvil);
        run("makers_mark", this::openMakersMark);
        step("makers_mark_over", (mc, t) -> {
            if (t < 5) return false;
            boolean over = mc.screen instanceof MakersMarkScreen && StationFocus.focusedOn(anvil);
            if (mc.screen != null) mc.screen.onClose();
            checks.put("makers_mark_over_work_view", over);
            checks.put("makers_mark_returns_to_work_view", StationFocus.isStationScreen(mc.screen) && StationFocus.focusedOn(anvil));
            return true;
        });
        run("makers_mark_again", this::openMakersMark);
        step("view_ends_under_a_screen", (mc, t) -> {
            if (t == 2) onServer(mc, (level, player) -> WorkLeases.release(player, null));
            if (t < 25) return false;
            checks.put("screen_outlives_its_view", mc.screen instanceof MakersMarkScreen && !StationFocus.active());
            if (mc.screen != null) mc.screen.onClose();
            return true;
        });
        step("nothing_left", (mc, t) -> {
            if (t < 5) return false;
            checks.put("no_station_screen_left_behind", mc.screen == null && !DiegesisClient.isFocused());
            return true;
        });

        // ---- the piece at the wheel: its tooltip, and a held edge that comes off under another screen
        step("rest_a_piece", (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> {
                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                new QualityData(60, 60, false).apply(sword);
                ((SmithsGrindstoneBlockEntity) level.getBlockEntity(grindstone)).setPiece(sword);
                ((SmithsGrindstoneBlockEntity) level.getBlockEntity(grindstone)).sync();
                player.giveExperienceLevels(30);
                player.getInventory().selected = 5;
            });
            mc.player.getInventory().selected = 5;
            return t > 10;
        });
        view(grindstone);
        pointAt("grindstone_piece", mc -> local(grindstone, 0.5, 3.5 / 16, 4.5 / 16));
        run("grindstone_piece_tooltip", mc -> {
            checks.put("grindstone_piece_tooltip", StationFocus.pointedItem().is(Items.IRON_SWORD));
            shot.accept("packtest_grindstone_piece_tooltip");
            FocusScreen.forcedMouse = null;
            if (StationFocus.select(0)) ScreenInput.press(mc.screen, ScreenInput.key(WorkKeys.ACT, GLFW.GLFW_KEY_ENTER)); // held to the wheel
        });
        step("edge_held", (mc, t) -> {
            if (t % 5 == 0) readContact(mc);
            if (!serverContact || t < 8) return false;
            checks.put("edge_held_to_the_wheel", true);
            openMakersMark(mc);
            return true;
        });
        step("edge_comes_off_under_a_screen", (mc, t) -> {
            if (t == 12) readContact(mc);
            if (t < 16) return false;
            checks.put("hold_ends_under_a_screen", mc.screen instanceof MakersMarkScreen && !serverContact);
            if (mc.screen != null) mc.screen.onClose();
            return true;
        });
        idle();
        step("take_the_piece_back", (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> {
                SmithsGrindstoneBlockEntity stone = (SmithsGrindstoneBlockEntity) level.getBlockEntity(grindstone);
                stone.takePiece();
                stone.sync();
            });
            return t > 5;
        });

        // ---- stations and blocks in the camera's way fade out with the flight in
        step("stage_fade", (mc, t) -> {
            if (t == 0) onServer(mc, this::stageFade);
            return t > 25;
        });
        step("fade_view", (mc, t) -> {
            if (t == 0) return !StationFocus.request(top(shelf)) && t > 40;
            if (t == 4) shot.accept("packtest_fading_in_flight");
            if (!StationFocus.focusedOn(shelf) || !StationFocus.ready()) return false;
            return t > 24;
        });
        run("faded", mc -> {
            boolean hidden = ClearBlocks.hides(shelf.offset(0, 2, 1)) && ClearBlocks.hides(shelf.offset(0, 1, 1));
            checks.put("blocks_in_the_way_left_out", hidden);
            shot.accept("packtest_faded_out_of_the_way");
            StationFocus.leave();
        });
        step("faded_back", (mc, t) -> {
            if (t == 4) shot.accept("packtest_fading_back");
            if (DiegesisClient.isFocused() || t < 20) return false;
            checks.put("blocks_in_the_way_back", !ClearBlocks.hides(shelf.offset(0, 2, 1)) && !ClearBlocks.hides(shelf.offset(0, 1, 1)));
            return true;
        });
        step("clean_up", (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> {
                level.setBlockAndUpdate(beside, Blocks.AIR.defaultBlockState());
                SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(anvil));
            });
            FocusScreen.forcedMouse = null;
            return t > 10;
        });
    }

    // ------------------------------------------------------------------ steps

    private void step(String name, BiPredicate<Minecraft, Integer> done) {
        steps.add(new Step(name, done));
    }

    private void run(String name, Consumer<Minecraft> action) {
        step(name, (mc, t) -> {
            action.accept(mc);
            return true;
        });
    }

    /** No view, no screen, the smith at the hands-on row. */
    private void idle() {
        step("idle", (mc, t) -> {
            if (DiegesisClient.isFocused()) StationFocus.leave();
            else if (mc.screen != null) mc.setScreen(null);
            else return t > 2;
            return false;
        });
    }

    /** The work view of {@code pos}, arrived, asked for with the focus key's request from the row's standing spot. */
    private void view(BlockPos pos) {
        idle();
        step("view_" + pos.toShortString(), (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(pos)));
            if (t == 8) StationFocus.request(top(pos));
            return StationFocus.focusedOn(pos) && StationFocus.ready() && StationFocus.isStationScreen(mc.screen);
        });
    }

    /** The movement key towards {@code to}, as the camera at {@code from} sees it. */
    private void goOver(BlockPos from, BlockPos to) {
        run("go_over_" + to.toShortString(), mc -> {
            Vec3 look = new Vec3(mc.gameRenderer.getMainCamera().getLookVector());
            Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
            Vec3 away = Vec3.atCenterOf(to).subtract(Vec3.atCenterOf(from));
            double along = away.dot(forward), across = away.dot(new Vec3(-forward.z, 0, forward.x));
            var options = mc.options;
            int key;
            if (Math.abs(across) >= Math.abs(along)) {
                key = across > 0 ? ScreenInput.key(options.keyRight, GLFW.GLFW_KEY_D) : ScreenInput.key(options.keyLeft, GLFW.GLFW_KEY_A);
            } else {
                key = along > 0 ? ScreenInput.key(options.keyUp, GLFW.GLFW_KEY_W) : ScreenInput.key(options.keyDown, GLFW.GLFW_KEY_S);
            }
            neighbour = neighbour(mc, to);
            tap(mc, key);
        });
    }

    /** What decides whether a station may be gone over to, for the log of a step that did not happen. */
    private static String neighbour(Minecraft mc, BlockPos to) {
        BlockState state = mc.level.getBlockState(to);
        return Diegesis.stationFor(state).map(type -> type.id() + ": may open " + DiegesisClientRuntime.mayOpen(mc.player, type, to, state)
                + ", sneaking " + mc.player.isSecondaryUseActive() + ", eyes " + mc.player.getEyePosition().distanceTo(to.getCenter())
                + " away, on the server " + ClientStations.get().serverHas(type) + ", scene " + (SceneLibrary.INSTANCE.scene(type.scene()) != null)
                + ", interactive " + FocusController.get().isInteractive()).orElse("no station: " + state);
    }

    /** The pointer over a point of the world, held there for a few frames so that the library hovers what lies under it. */
    private void pointAt(String name, Function<Minecraft, Vec3> at) {
        step("point_at_" + name, (mc, t) -> {
            DiegesisClient.toScreen(at.apply(mc)).ifPresent(p -> FocusScreen.forcedMouse = new double[]{p.x, p.y});
            return t > 6;
        });
    }

    private static void tap(Minecraft mc, int key) {
        if (mc.screen != null) ScreenInput.tap(mc.screen, key);
    }

    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.45, 0), Direction.UP, pos, false);
    }

    /** A point of a station facing south, in its own (north-facing) frame. */
    private static Vec3 local(BlockPos pos, double x, double y, double z) {
        return StationLayout.toWorld(pos, Direction.SOUTH, x, y, z);
    }

    @Nullable
    private static WorkTargets.Target target() {
        return StationFocus.pos() == null ? null : StationFocus.target(StationFocus.pos());
    }

    private static String label() {
        WorkTargets.Target target = target();
        return target == null ? "" : target.label().getString();
    }

    private static boolean aimedAt(WorkTargets.Kind kind) {
        WorkTargets.Target target = target();
        return target != null && target.kind() == kind;
    }

    /** At a station of another mod, the camera arrived there. */
    private static boolean workingAt(ResourceLocation station) {
        return DiegesisClient.focusedStation().map(v -> v.type().id().equals(station) && v.isFocused()).orElse(false) && DiegesisClient.goingOver() >= 1F;
    }

    private void lookAtForge(Minecraft mc) {
        onServer(mc, (level, player) -> SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(forge).add(0, 0.42, -0.2)));
    }

    private void openMakersMark(Minecraft mc) {
        ItemStack piece = new ItemStack(Items.IRON_SWORD);
        new QualityData(82, 88, false).apply(piece);
        MakersMark.stamp(piece, mc.player);
        ClientPacketHandler.openMakersMark(new OpenMakersMarkPacket(0, piece));
    }

    // ------------------------------------------------------------------ the server

    private interface ServerWork {
        void run(ServerLevel level, ServerPlayer player);
    }

    private static void onServer(Minecraft mc, ServerWork work) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server != null) server.execute(() -> work.run(server.overworld(), server.getPlayerList().getPlayers().get(0)));
    }

    private void readLease(Minecraft mc) {
        onServer(mc, (level, player) -> serverLease = WorkLeases.of(player) != null);
    }

    private void readForge(Minecraft mc) {
        onServer(mc, (level, player) -> {
            SmithsForgeBlockEntity be = (SmithsForgeBlockEntity) level.getBlockEntity(forge);
            serverUnits = be.totalUnits();
            serverPump = be.lastPump();
            serverIngots = player.getInventory().countItem(Items.IRON_INGOT);
        });
    }

    private void readContact(Minecraft mc) {
        onServer(mc, (level, player) -> serverContact = ((SmithsGrindstoneBlockEntity) level.getBlockEntity(grindstone)).contact() != null);
    }

    /** Another mod's station west of the forge, and tongs, a hammer and ingots in hand's reach. */
    private void stage(Minecraft mc) {
        mc.player.getInventory().selected = 0;
        onServer(mc, (level, player) -> {
            level.setBlockAndUpdate(beside, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            player.getInventory().setItem(1, new ItemStack(ModItems.hammer(SmithingTier.NETHERITE)));
            player.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 5));
            player.getInventory().selected = 0;
            SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(forge));
        });
    }

    /** An anvil with a piece, and in its camera's way a forge with a fire (where the camera stands) and a grindstone with a piece. */
    private void stageFade(ServerLevel level, ServerPlayer player) {
        put(level, shelf, ModBlocks.SMITHS_ANVIL.get());
        ((SmithsAnvilBlockEntity) level.getBlockEntity(shelf)).setOutput(new ItemStack(Items.IRON_SWORD));
        put(level, shelf.offset(0, 2, 1), ModBlocks.SMITHS_FORGE.get());
        SmithsForgeBlockEntity lit = (SmithsForgeBlockEntity) level.getBlockEntity(shelf.offset(0, 2, 1));
        lit.insertMetal(new ItemStack(Items.IRON_INGOT, 8), 8, false, null);
        lit.insertFuel(new ItemStack(Items.COAL, 8), 8, false, null);
        lit.ignite();
        put(level, shelf.offset(0, 1, 1), ModBlocks.SMITHS_GRINDSTONE.get());
        SmithsGrindstoneBlockEntity stone = (SmithsGrindstoneBlockEntity) level.getBlockEntity(shelf.offset(0, 1, 1));
        stone.setPiece(new ItemStack(Items.IRON_AXE));
        stone.sync();
        // From the side, so that the smith's own eyes see the anvil past them.
        SmithDriver.lookFrom(player, level, new Vec3(shelf.getX() - 1.6, shelf.getY(), shelf.getZ() + 0.2), Vec3.atCenterOf(shelf).add(0, 0.4, 0));
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
    }
}
