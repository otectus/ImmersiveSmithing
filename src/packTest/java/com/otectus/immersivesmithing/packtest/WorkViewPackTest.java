package com.otectus.immersivesmithing.packtest;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.client.station.ViewRay;
import com.otectus.immersivesmithing.client.station.WorkScreen;
import com.otectus.immersivesmithing.client.station.WorkViewScenes;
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
import com.otectus.immersivesmithing.work.WorkViewScene;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The work views' edges on this client, after the hands-on run and through the same inputs: a round with the keyboard alone
 * (and the Work at station key using nothing in hand), item tooltips and recipe keys, going over with the pointer resting at
 * an edge and walking off with a movement key, Escape, a view asked for again while its camera flies back, a click another mod
 * takes first, a protected station, a station without its scene, screens over a view (and the view ending under one), a hold
 * under a screen, and a cramped station: the camera comes closer, a mob in the way is not drawn, and with no room at all the
 * view stays shut. Each step waits for what it needs and fails its own check after a while instead of waiting forever.
 */
final class WorkViewPackTest {
    private static final int PATIENCE = 120;

    /** Stands in for a mod that takes the click on this client before Smithing hears of it, and for a claim on the server. */
    @Nullable
    private static volatile BlockPos takenOnClient, protectedOnServer;

    private record Step(String name, BiPredicate<Minecraft, Integer> done) {}

    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private final Map<String, Object> checks;
    private final Consumer<String> shot;
    private final BlockPos forge, anvil, grindstone, shelf;
    private final Vec3 stand;
    private int age;
    private volatile int serverUnits, serverIngots;
    private volatile long serverPump;
    private volatile boolean serverContact;
    private String label = "";
    private long pump;
    /** The armor stand standing in the cramped station's camera's way (its entity id), or -1. */
    private volatile int bystander = -1;
    /** Whether the cramped station's view was asked for once no room was left (a use there then goes on as in World view). */
    private boolean askedWithoutRoom = true;

    /** From the agent's constructor, on both sides. */
    static void registerListeners() {
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (!event.getLevel().isClientSide() && event.getPos().equals(protectedOnServer)) event.setCanceled(true);
        });
        if (FMLEnvironment.dist.isClient()) {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.InteractionKeyMappingTriggered event) -> {
                Minecraft mc = Minecraft.getInstance();
                if (takenOnClient != null && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(takenOnClient)) {
                    event.setCanceled(true);
                }
            });
        }
    }

    WorkViewPackTest(BlockPos forge, BlockPos anvil, BlockPos grindstone, Vec3 stand, Map<String, Object> checks, Consumer<String> shot) {
        this.forge = forge;
        this.anvil = anvil;
        this.grindstone = grindstone;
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
            ImmersiveSmithing.LOGGER.error("PACKTEST work view step {} did not happen; screen {}, station {}, ready {}, arrival {}, notice '{}'",
                    step.name, mc.screen, StationFocus.pos(), StationFocus.ready(), StationFocus.arrival(), StationNotices.latest());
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

        // ---- with the keyboard alone: in with the Work at station key (ingots in hand stay there), a part chosen with the
        // arrow keys and used with the action key
        idle();
        step("keyboard_look", (mc, t) -> {
            if (t == 0) {
                mc.player.getInventory().selected = 2;
                lookAtForge(mc);
            }
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(forge);
        });
        step("keyboard_in", (mc, t) -> {
            if (t == 0) readForge(mc);
            if (t == 4) {
                label = serverUnits + "/" + serverIngots;
                // A pack may bind other mods to this key too (Ultima: Simple Voice Chat's group key is G as well, and its screen
                // opens): they are recorded, and the press is this key's alone, on a key nothing else uses.
                InputConstants.Key bound = WorkKeys.FOCUS.getKey();
                checks.put("focus_key_shared_with", Arrays.stream(mc.options.keyMappings)
                        .filter(k -> k != WorkKeys.FOCUS && k.getKey().equals(bound)).map(KeyMapping::getName).sorted().toList());
                WorkKeys.FOCUS.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F24));
                KeyMapping.resetMapping();
                KeyMapping.click(WorkKeys.FOCUS.getKey());
                WorkKeys.FOCUS.setKey(bound);
                KeyMapping.resetMapping();
            }
            return t > 4;
        });
        step("keyboard_view", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready() || !StationFocus.isStationScreen(mc.screen)) return false;
            checks.put("keyboard_opens_work_view", true);
            return true;
        });
        step("keyboard_key_uses_nothing", (mc, t) -> {
            if (t == 0) readForge(mc);
            if (t < 6) return false;
            checks.put("work_view_key_uses_nothing", label.equals(serverUnits + "/" + serverIngots));
            mc.player.getInventory().selected = 0;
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
            diagnose("forge_plan_tooltip", mc, forge, local(forge, 1.5 / 16, 14.1 / 16, 10.75 / 16));
            checks.put("forge_plan_tooltip", StationFocus.pointedItem().is(Items.IRON_SWORD));
            shot.accept("packtest_forge_plan_tooltip");
        });
        if (ModList.get().isLoaded("jei")) {
            run("jei_key", mc -> tap(mc, GLFW.GLFW_KEY_R));
            step("jei_page_over_work_view", (mc, t) -> {
                if (mc.screen == null || StationFocus.isStationScreen(mc.screen) || t < 5) return false;
                checks.put("jei_page_over_work_view", mc.screen.getClass().getName().startsWith("mezz.jei.") && StationFocus.active());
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
        // ---- the pointer aims at the part under it: the billet tray, over the bellows the keyboard chose
        pointAt("forge_tray", mc -> local(forge, 8.0 / 16, 11.9 / 16, 5.0 / 16));
        run("pointer_aims", mc -> checks.put("pointer_aims_at_part", aimedAt(WorkTargets.Kind.BILLET) || aimedAt(WorkTargets.Kind.COMMIT)));
        run("pointer_off", mc -> WorkScreen.forcedPointer = null);

        // ---- a movement key towards a side where no station stands walks off; the pointer resting at the edge where the anvil
        // stands goes over to it
        step("walk_off", (mc, t) -> {
            if (t == 0) {
                String empty = null;
                for (String side : new String[]{"LEFT", "RIGHT"}) if (StationFocus.neighbor(side) == null) empty = side;
                if (empty == null) {
                    checks.put("movement_key_walks_off", false);
                    return true;
                }
                tap(mc, "LEFT".equals(empty) ? ScreenInput.key(mc.options.keyLeft, GLFW.GLFW_KEY_A) : ScreenInput.key(mc.options.keyRight, GLFW.GLFW_KEY_D));
            }
            if (t < 4) return false;
            checks.put("movement_key_walks_off", !StationFocus.active() && mc.screen == null);
            return true;
        });
        view(forge);
        step("edge_rest", (mc, t) -> {
            // Arrived first: at the anvil, the anvil is beside nothing.
            if (StationFocus.focusedOn(anvil) && StationFocus.ready()) {
                checks.put("pointer_edge_goes_over", true);
                shot.accept("packtest_pointer_edge_arrived");
                WorkScreen.forcedPointer = null;
                return true;
            }
            // Gone over, the camera still on its way: the step's own patience bounds the wait.
            if (StationFocus.focusedOn(anvil)) return false;
            String side = sideOf(anvil);
            if (side == null) {
                if (t == 19) ImmersiveSmithing.LOGGER.info("PACKTEST edge_rest: the anvil {} is beside none of {}: LEFT {}, RIGHT {}, TOP {}, BOTTOM {}",
                        anvil, StationFocus.pos(), StationFocus.neighbor("LEFT"), StationFocus.neighbor("RIGHT"), StationFocus.neighbor("TOP"),
                        StationFocus.neighbor("BOTTOM"));
                if (t < 20) return false;
                checks.put("pointer_edge_goes_over", false);
                WorkScreen.forcedPointer = null;
                return true;
            }
            if (WorkScreen.forcedPointer == null) {
                double x = "LEFT".equals(side) ? 2 : mc.getWindow().getGuiScaledWidth() - 2;
                WorkScreen.forcedPointer = new double[]{x, mc.getWindow().getGuiScaledHeight() / 2.0};
            }
            return false;
        });

        // ---- leaving with Escape, and asking again while the camera still flies back
        view(forge);
        run("escape", mc -> tap(mc, GLFW.GLFW_KEY_ESCAPE));
        step("escape_leaves", (mc, t) -> {
            if (StationFocus.active()) return false;
            checks.put("escape_leaves_work_view", mc.screen == null);
            return true;
        });
        view(forge);
        run("leave", mc -> StationFocus.leave());
        step("again_while_flying_back", (mc, t) -> {
            if (t < 2) return false;
            boolean flying = StationFocus.anyStation() && !StationFocus.active() && mc.screen == null;
            checks.put("work_view_again_while_flying_back", flying && StationFocus.request(top(forge)));
            return true;
        });
        step("again_arrives", (mc, t) -> {
            if (!StationFocus.focusedOn(forge) || !StationFocus.ready()) return false;
            checks.put("work_view_again_arrives", true);
            return true;
        });
        idle();

        // ---- a click another mod takes first: no view and no use; then an ordinary use with ingots is the forge's own
        step("taken_click_look", (mc, t) -> {
            if (t == 0) {
                mc.player.getInventory().selected = 1;
                StationNotices.clear();
                onServer(mc, (level, player) -> SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(anvil).add(0, 0.45, 0)));
            }
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(anvil);
        });
        step("taken_click", (mc, t) -> {
            if (t == 0) {
                takenOnClient = anvil;
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            if (t < 12) return false;
            takenOnClient = null;
            checks.put("taken_click_opens_nothing", !StationFocus.anyStation() && mc.screen == null);
            return true;
        });
        step("ordinary_use_look", (mc, t) -> {
            if (t == 0) {
                mc.player.getInventory().selected = 2;
                lookAtForge(mc);
            }
            return t > 12 && mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(forge);
        });
        step("ordinary_use", (mc, t) -> {
            if (t == 0) readForge(mc);
            if (t == 4) {
                label = serverUnits + "/" + serverIngots;
                KeyMapping.click(mc.options.keyUse.getKey());
            }
            if (t == 10) readForge(mc);
            if (t < 14) return false;
            checks.put("ordinary_use_opens_no_view", !StationFocus.anyStation());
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
            if (t < 30 || StationFocus.anyStation()) return false;
            checks.put("protected_station_says_so", StationNotices.latest().equals(I18n.get("message.immersive_smithing.station_protected")));
            checks.put("protected_station_stays_shut", mc.screen == null);
            protectedOnServer = null;
            return true;
        });

        // ---- no scene to show a station by: its work view stays shut and says so, and World view is left to work in
        run("missing_scene", mc -> {
            var scenes = WorkViewScenes.INSTANCE.load(Map.of());
            boolean opened = StationFocus.request(top(anvil));
            checks.put("missing_scene_opens_no_view", !opened && !StationFocus.anyStation()
                    && StationNotices.latest().equals(I18n.get("message.immersive_smithing.no_work_view")));
            WorkViewScenes.INSTANCE.load(scenes);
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
            checks.put("no_station_screen_left_behind", mc.screen == null && !StationFocus.active());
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
            diagnose("grindstone_piece_tooltip", mc, grindstone, local(grindstone, 0.5, 3.5 / 16, 4.5 / 16));
            checks.put("grindstone_piece_tooltip", StationFocus.pointedItem().is(Items.IRON_SWORD));
            shot.accept("packtest_grindstone_piece_tooltip");
            WorkScreen.forcedPointer = null;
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

        // ---- a cramped station: a block where its camera would stand brings the camera closer, a mob in the way is not drawn,
        // and with a block on the work itself there is no room for a view at all
        step("stage_cramped", (mc, t) -> {
            if (t == 0) onServer(mc, this::stageCramped);
            return t > 25;
        });
        step("cramped_view", (mc, t) -> {
            if (t == 0) StationFocus.request(top(shelf));
            if (!StationFocus.focusedOn(shelf) || !StationFocus.ready()) return false;
            return t > 6;
        });
        run("cramped", mc -> {
            WorkViewScene scene = WorkViewScenes.INSTANCE.scene(WorkLeases.Station.ANVIL);
            Vec3 target = scene == null ? Vec3.ZERO : StationLayout.toWorld(shelf, Direction.SOUTH, scene.camera().target().scale(1 / 16.0));
            double authored = scene == null ? 0 : scene.camera().position().distanceTo(scene.camera().target()) / 16;
            double now = mc.gameRenderer.getMainCamera().getPosition().distanceTo(target);
            checks.put("cramped_camera_comes_closer", scene != null && now < authored - 0.05);
            var entity = mc.level.getEntity(bystander);
            checks.put("mob_in_the_way_not_drawn", entity != null && StationFocus.hidesInTheWay(entity));
            shot.accept("packtest_cramped_work_view");
            StationFocus.leave();
        });
        // The camera flies back first: staging starts once it is home.
        step("cramped_view_left", (mc, t) -> !StationFocus.anyStation());
        step("no_room", (mc, t) -> {
            if (t == 0) {
                StationNotices.clear();
                onServer(mc, (level, player) -> level.setBlockAndUpdate(shelf.above(), Blocks.STONE.defaultBlockState()));
            }
            if (t == 10) askedWithoutRoom = StationFocus.request(top(shelf));
            if (t < 16) return false;
            checks.put("no_room_no_view", !askedWithoutRoom && !StationFocus.anyStation()
                    && StationNotices.latest().equals(I18n.get("message.immersive_smithing.no_room_for_view")));
            return true;
        });
        step("clean_up", (mc, t) -> {
            if (t == 0) onServer(mc, (level, player) -> {
                level.setBlockAndUpdate(shelf.above(), Blocks.AIR.defaultBlockState());
                var entity = level.getEntity(bystander);
                if (entity != null) entity.discard();
                SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(anvil));
            });
            WorkScreen.forcedPointer = null;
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
            if (StationFocus.active()) StationFocus.leave();
            else if (mc.screen != null) mc.setScreen(null);
            else return t > 2 && !StationFocus.anyStation();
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

    /** The side ("LEFT" or "RIGHT") of the screen where the station at {@code pos} stands beside the one worked at, or null. */
    @Nullable
    private static String sideOf(BlockPos pos) {
        for (String side : new String[]{"LEFT", "RIGHT"}) if (pos.equals(StationFocus.neighbor(side))) return side;
        return null;
    }

    /** The pointer over a point of the world, held there for a few frames so that the view finds what lies under it. */
    private void pointAt(String name, Function<Minecraft, Vec3> at) {
        step("point_at_" + name, (mc, t) -> {
            double[] p = StationFocus.toScreen(at.apply(mc));
            if (p != null) WorkScreen.forcedPointer = p;
            return t > 6;
        });
    }

    /** The evidence of a pointer check: where the pointer is, and what the view's ray from it meets in the station's frame. */
    private static void diagnose(String what, Minecraft mc, BlockPos pos, Vec3 world) {
        double[] p = WorkScreen.forcedPointer;
        Vec3 origin = ViewRay.origin();
        Vec3 dir = p == null ? null : ViewRay.through(p[0], p[1]);
        WorkViewScene scene = StationFocus.kind() == null ? null : WorkViewScenes.INSTANCE.scene(StationFocus.kind());
        ImmersiveSmithing.LOGGER.info("PACKTEST {}: point {} on screen {}, pointer {}, gui {}x{}, camera {}, ray origin {} direction {}, "
                        + "in pixels from {} to {}, zone {}, ready {}, item '{}', screen {}", what,
                StationLayout.toLocal(pos, Direction.SOUTH, world).scale(16), Arrays.toString(StationFocus.toScreen(world)), Arrays.toString(p),
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.gameRenderer.getMainCamera().getPosition(),
                origin, dir, StationLayout.toLocal(pos, Direction.SOUTH, origin).scale(16),
                dir == null ? null : StationLayout.toLocal(pos, Direction.SOUTH, origin.add(dir.scale(8))).scale(16),
                scene == null ? null : scene.itemZone(), StationFocus.ready(), StationFocus.pointedItem(), mc.screen);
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

    /** Tongs, a hammer and ingots in hand's reach. */
    private void stage(Minecraft mc) {
        mc.player.getInventory().selected = 0;
        onServer(mc, (level, player) -> {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(ModItems.tongs(SmithingTier.NETHERITE)));
            player.getInventory().setItem(1, new ItemStack(ModItems.hammer(SmithingTier.NETHERITE)));
            player.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 5));
            player.getInventory().selected = 0;
            SmithDriver.lookFrom(player, level, stand, Vec3.atCenterOf(forge));
        });
    }

    /**
     * An anvil with a finished piece, a block of stone where its work view's camera would stand, and an armor stand between
     * the camera and the work.
     */
    private void stageCramped(ServerLevel level, ServerPlayer player) {
        put(level, shelf, ModBlocks.SMITHS_ANVIL.get());
        ((SmithsAnvilBlockEntity) level.getBlockEntity(shelf)).setOutput(new ItemStack(Items.IRON_SWORD));
        WorkViewScene scene = WorkViewScenes.INSTANCE.scene(WorkLeases.Station.ANVIL);
        if (scene != null) {
            Vec3 camera = StationLayout.toWorld(shelf, Direction.SOUTH, scene.camera().position().scale(1 / 16.0));
            Vec3 target = StationLayout.toWorld(shelf, Direction.SOUTH, scene.camera().target().scale(1 / 16.0));
            level.setBlockAndUpdate(BlockPos.containing(camera), Blocks.STONE.defaultBlockState());
            ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
            Vec3 between = target.lerp(camera, 0.45);
            stand.moveTo(between.x, between.y - 0.6, between.z, 0F, 0F);
            stand.setInvisible(false);
            stand.setNoGravity(true);
            level.addFreshEntity(stand);
            bystander = stand.getId();
        }
        // From the side, so that the smith's own eyes see the anvil past the stone.
        SmithDriver.lookFrom(player, level, new Vec3(shelf.getX() - 1.6, shelf.getY(), shelf.getZ() + 0.2), Vec3.atCenterOf(shelf).add(0, 0.4, 0));
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
    }
}
