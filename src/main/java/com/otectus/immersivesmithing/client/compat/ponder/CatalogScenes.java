package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.ForgeJob;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.ThermalRules;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The tutorial catalog: one storyboard per catalog lesson ({@link Lessons}), played on real stations in the tutorial's own
 * level. States are set through the stations' own methods and save format; blows, turns, quenches and fittings go through
 * the same rules as the game ({@link SceneKit#strike}, {@link TutorialExamples}). Texts are short and point at the part they
 * are about; numbers that a pack can change are introduced as the bundled example.
 */
final class CatalogScenes {
    private static final InteractionHand TONGS = InteractionHand.OFF_HAND;
    private static final InteractionHand HAMMER = InteractionHand.MAIN_HAND;
    private static final int PUMP_GAP = ThermalRules.PUMP_COOLDOWN_TICKS + 2;

    static TutorialScene scene(Lessons lesson) {
        return switch (lesson) {
            case FIRST_WORKSHOP -> of(lesson, SceneKit.Layout.WORKSHOP, "Your first workshop", CatalogScenes::firstWorkshop);
            case FIRST_SWORD -> of(lesson, SceneKit.Layout.WORKSHOP, "A whole iron sword", CatalogScenes::firstSword);
            case FORGE_TARGETS -> of(lesson, SceneKit.Layout.FORGE, "The parts of the forge", CatalogScenes::forgeTargets);
            case FUEL_AND_IGNITION -> of(lesson, SceneKit.Layout.FORGE, "Fuel and fire", CatalogScenes::fuelAndIgnition);
            case MATERIALS_AND_UNITS -> of(lesson, SceneKit.Layout.FORGE, "Metal and units", CatalogScenes::materialsAndUnits);
            case PLAN_COMMIT_CANCEL -> of(lesson, SceneKit.Layout.FORGE, "Plan, commit, cancel", CatalogScenes::planCommitCancel);
            case EVEN_HEAT -> of(lesson, SceneKit.Layout.FORGE, "Even heat", CatalogScenes::evenHeat);
            case OVERHEAT_AND_SCALE -> of(lesson, SceneKit.Layout.FORGE, "Too cold, uneven, too hot", CatalogScenes::overheatAndScale);
            case DRAW_AND_TRANSPORT -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Draw and carry", CatalogScenes::drawAndTransport);
            case ANVIL_BASICS -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Working the anvil", CatalogScenes::anvilBasics);
            case TURN_AND_REHEAT -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Turn it over, reheat it", CatalogScenes::turnAndReheat);
            case MARKS_AND_RECOVERY -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Marks and clean blows", CatalogScenes::marksAndRecovery);
            case QUENCH -> of(lesson, SceneKit.Layout.ANVIL_TROUGH, "The quench", CatalogScenes::quench);
            case QUENCH_INTERRUPTIONS -> of(lesson, SceneKit.Layout.ANVIL_TROUGH, "Interrupted quenches", CatalogScenes::quenchInterruptions);
            case FITTING -> of(lesson, SceneKit.Layout.ANVIL_TROUGH, "Fitting components", CatalogScenes::fitting);
            case GRINDSTONE -> of(lesson, SceneKit.Layout.GRINDSTONE, "The grindstone", CatalogScenes::grindstone);
            case QUALITY_AND_MARK -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Quality and the maker's mark", CatalogScenes::qualityAndMark);
            case RECYCLE_AND_CAST -> of(lesson, SceneKit.Layout.FORGE, "Recycle and cast", CatalogScenes::recycleAndCast);
            case TOOL_TIERS -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Tool tiers", CatalogScenes::toolTiers);
            case WORK_VIEWS_AND_CONTROLS -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Work views and keys", CatalogScenes::workViews);
            case SHARED_WORKSHOP -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Two smiths, one workshop", CatalogScenes::sharedWorkshop);
            case INTERRUPTED_WORK -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Interrupted work", CatalogScenes::interruptedWork);
            case AUTOMATION_BOUNDARIES -> of(lesson, SceneKit.Layout.AUTOMATION, "What automation can do", CatalogScenes::automation);
            case RECIPE_ROUTES -> of(lesson, SceneKit.Layout.FORGE, "Where a recipe goes", CatalogScenes::recipeRoutes);
            case NETHERITE -> of(lesson, SceneKit.Layout.FORGE, "Netherite", CatalogScenes::netherite);
            case EPIC_KNIGHTS_UPGRADES -> of(lesson, SceneKit.Layout.FORGE_ANVIL, "Epic Knights upgrades", CatalogScenes::epicKnights);
            default -> throw new IllegalArgumentException("not a catalog lesson: " + lesson);
        };
    }

    private static TutorialScene of(Lessons lesson, SceneKit.Layout layout, String title, java.util.function.Consumer<SceneKit> program) {
        return new TutorialScene(layout, SceneKit.board(lesson, layout, title, program));
    }

    // ------------------------------------------------------------------ helpers

    private static TutorialExamples.Example sword() {
        return TutorialExamples.ironSword();
    }

    private static Vec3 tray(SceneKit k) {
        return k.part(k.forge, StationLayout.TRAY_CENTER);
    }

    private static Vec3 bellows(SceneKit k) {
        return k.part(k.forge, StationLayout.BELLOWS_HANDLE);
    }

    private static Vec3 rest(SceneKit k) {
        return k.part(k.forge, StationLayout.REST_CENTER);
    }

    private static Vec3 basin(SceneKit k) {
        return k.part(k.forge, new Vec3(0.5, 11 / 16.0, 11 / 16.0));
    }

    private static Vec3 firebox(SceneKit k) {
        return k.part(k.forge, new Vec3(0.5, 2.5 / 16.0, 1 / 16.0));
    }

    private static Vec3 book(SceneKit k) {
        return k.part(k.forge, StationLayout.BOOK_CENTER);
    }

    static Vec3 anvilFace(SceneKit k) {
        return k.part(k.anvil, StationLayout.ANVIL_WORK_CENTER);
    }

    static Vec3 water(SceneKit k) {
        return k.part(k.trough, StationLayout.TROUGH_CENTER);
    }

    /** A lit forge with the example's metal molten and coal burning. */
    private static void readyForge(SceneKit k, int units) {
        k.molten(units);
        k.fire(new ItemStack(Items.COAL, 8), true);
    }

    /** Pumps the bellows {@code strokes} times, one stroke per bellows cycle. */
    private static void pump(SceneKit k, SceneKit.Actor smith, int strokes) {
        for (int i = 0; i < strokes; i++) {
            smith.play(SmithClip.BELLOWS_PUMP, TONGS);
            k.idle(SmithClip.BELLOWS_PUMP.contact);
            k.pump();
            k.idle(PUMP_GAP - SmithClip.BELLOWS_PUMP.contact);
        }
    }

    // ------------------------------------------------------------------ first workshop

    private static void firstWorkshop(SceneKit k) {
        k.showStations();
        k.say(70, k.top(k.forge), "The forge melts metal and heats the billet");
        k.say(70, k.top(k.anvil), "The anvil shapes the hot piece, and fits its components");
        k.say(70, k.top(k.trough), "The trough quenches the shaped piece");
        k.say(70, k.top(k.grindstone), "The grindstone refines finished pieces");
        SceneKit.Actor smith = k.actor(new Vec3(4.5, 1, 0.6), SceneKit.hammer(), SceneKit.tongs());
        k.say(80, new Vec3(4.5, 2.6, 0.6), "Tongs carry hot metal; a hammer does the shaping. Keep both at hand");
        k.note(90, "Leave a step of room in front of each station: you work from there. This layout is a suggestion, not a rule");
        smith.goTo(k.forge, 30);
        k.outline(k.forge, PonderPalette.GREEN, 50);
        k.tell(50, k.top(k.forge), "Melt and heat");
        k.idle(40);
        smith.goTo(k.anvil, 25);
        k.outline(k.anvil, PonderPalette.GREEN, 50);
        k.tell(50, k.top(k.anvil), "Shape");
        k.idle(40);
        smith.goTo(k.trough, 25);
        k.outline(k.trough, PonderPalette.GREEN, 50);
        k.tell(50, k.top(k.trough), "Quench");
        k.idle(40);
        smith.goTo(k.anvil, 25);
        k.tell(50, k.top(k.anvil), "Fit and collect");
        k.idle(40);
        smith.goTo(k.grindstone, 40);
        k.outline(k.grindstone, PonderPalette.GREEN, 50);
        k.tell(50, k.top(k.grindstone), "Refine, whenever you like");
        k.idle(60);
    }

    private static void firstSword(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        k.example();
        SceneKit.Actor smith = k.actor(k.stand(k.forge), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        // Chapter 1: metal and fire.
        k.deposits(new ItemStack(Items.IRON_INGOT, 2), 9);
        k.say(70, basin(k), "Put two iron ingots in the basin at the back of the forge");
        k.fire(new ItemStack(Items.COAL, 8), true);
        k.say(70, firebox(k), "Fuel goes in the firebox; light it with an igniter");
        k.molten(sword.units());
        k.say(70, basin(k), "When the basin glows, the metal is molten");
        // Chapter 2: plan and commit.
        smith.act(SmithClip.PLACE, TONGS);
        k.at(k.forge, SmithsForgeBlockEntity.class, f -> f.setPlan(sword.recipe()));
        k.say(80, book(k), "Pin the iron sword in the pattern book on the rim: planning costs nothing");
        ForgeJob job = sword.job(ThermalRules.FRESH_BILLET);
        smith.act(SmithClip.COMMIT, TONGS);
        k.commit(job);
        k.say(90, tray(k), "Commit with empty tongs at the billet tray: the metal and the stick are reserved");
        // Chapter 3: heat.
        k.tell(90, bellows(k), "Pump the bellows: the air drives the fire hotter");
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(0);
        k.tell(80, tray(k), "Turn the billet along the tray so both ends get their share");
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(2);
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(1);
        pump(k, smith, 3);
        k.say(70, tray(k), "Draw when even the coolest zone is workable");
        // Chapter 4: draw and carry.
        smith.play(SmithClip.DRAW, TONGS);
        k.idle(SmithClip.DRAW.contact);
        k.drawToTongs(smith, SceneKit.hammer());
        k.idle(SmithClip.DRAW.length - SmithClip.DRAW.contact + 4);
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.anvil, 25);
        smith.ready(SmithClip.READY_ANVIL);
        smith.play(SmithClip.PLACE, TONGS);
        k.idle(SmithClip.PLACE.contact);
        k.placeOnAnvil(smith, SceneKit.hammer());
        k.idle(6);
        // Chapter 5: shape, by the rules, whatever heat the billet was drawn at.
        k.tell(80, anvilFace(k), "Strike the chalk-marked parts, in order, while the piece is hot");
        k.work(smith, sword.forged(6400), 12, true);
        k.good(60, anvilFace(k), "Shaped: every part is done");
        // Chapter 6: quench.
        smith.play(SmithClip.TAKE, TONGS);
        k.idle(SmithClip.TAKE.contact);
        k.takeFromAnvil(smith, SceneKit.hammer());
        k.idle(6);
        smith.ready(SmithClip.CARRY);
        k.water(1);
        smith.goTo(k.trough, 25);
        smith.ready(SmithClip.READY_TROUGH);
        quenchOnce(k, smith, SceneKit.hammer(), sword.forged(6400));
        // Chapter 7: fit and collect.
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.anvil, 25);
        smith.ready(SmithClip.READY_ANVIL);
        smith.play(SmithClip.PLACE, TONGS);
        k.idle(SmithClip.PLACE.contact);
        k.placeOnAnvil(smith, SceneKit.hammer());
        k.idle(10);
        k.tell(70, anvilFace(k), "Fit the grip it reserved: use the anvil with an empty hand");
        smith.act(SmithClip.FIT, HAMMER);
        k.fit(0);
        k.success(k.anvil);
        k.idle(50);
        smith.play(SmithClip.COLLECT, TONGS);
        k.idle(SmithClip.COLLECT.contact);
        k.collectToHand(smith);
        k.good(70, k.top(k.anvil), "Collect your sword. Its grade comes from how well it was heated, shaped and quenched");
    }

    /**
     * Lowers the carried piece through the waterline, holds it while it hisses (at least {@code holdTicks} after the
     * waterline, and until the quench is done) and lifts it out cooled.
     */
    static void quenchOnce(SceneKit k, SceneKit.Actor smith, ItemStack main, WorkpieceData predicted) {
        smith.play(SmithClip.QUENCH_LOWER, TONGS);
        k.lowerCarried(smith, main);
        k.idle(com.otectus.immersivesmithing.work.QuenchRules.BOUNDARY_TICKS);
        k.immerse();
        smith.ready(SmithClip.QUENCH_HOLD);
        k.say(Math.max(quenchTicks(predicted) - 4, 60), water(k), "Lowered through the waterline it hisses: keep it under");
        smith.play(SmithClip.QUENCH_LIFT, TONGS);
        k.idle(SmithClip.QUENCH_LIFT.contact);
        k.liftToTongs(smith, main);
        k.say(60, water(k), "When the hiss settles and the steam clears, lift it out");
    }

    // ------------------------------------------------------------------ the forge

    private static void forgeTargets(SceneKit k) {
        k.showStations();
        SceneKit.Actor smith = k.actor(k.stand(k.forge), ItemStack.EMPTY, SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        k.markPart(k.forge, 3, 9.5, 7.5, 13, 13, 15, PonderPalette.WHITE, 70);
        k.say(70, basin(k), "Basin: metal goes in here");
        k.markPart(k.forge, 3.5, 0, 0, 12.5, 4.5, 4, PonderPalette.WHITE, 70);
        k.say(70, firebox(k), "Firebox: fuel, the fire, and taking back unburnt fuel");
        k.markPart(k.forge, 4, 9.5, 3.5, 12, 11.5, 6.5, PonderPalette.WHITE, 70);
        k.say(70, tray(k), "Billet tray: commit, turn and draw with tongs");
        k.markPart(k.forge, 12.5, 0, 0, 16, 9.5, 9.5, PonderPalette.WHITE, 70);
        k.say(70, bellows(k), "Bellows: pump for air");
        smith.act(SmithClip.BELLOWS_PUMP, TONGS);
        k.pump();
        k.markPart(k.forge, 3.5, 4.5, 0, 12.5, 9.5, 4, PonderPalette.WHITE, 70);
        k.say(70, rest(k), "Reheat rest: a piece from the anvil warms here, its work kept");
        k.markPart(k.forge, 0, 9.5, 0, 3, 14, 9, PonderPalette.WHITE, 70);
        k.say(70, book(k), "Pattern book: plan what to make");
        k.note(80, "In a work view, point at a part or pick it with the arrow keys; the hand nearer the part does the work");
    }

    private static void fuelAndIgnition(SceneKit k) {
        k.showStations();
        k.deposits(new ItemStack(Items.IRON_INGOT, 1), 9);
        SceneKit.Actor smith = k.actor(k.stand(k.forge), new ItemStack(Items.COAL, 4), ItemStack.EMPTY);
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.PLACE_LOW);
        k.fire(new ItemStack(Items.COAL, 4), false);
        k.say(70, firebox(k), "Right-click the lower half with fuel");
        smith.hold(new ItemStack(Items.FLINT_AND_STEEL));
        k.idle(10);
        smith.act(SmithClip.PLACE_LOW);
        k.fire(new ItemStack(Items.COAL, 4), true);
        k.say(80, firebox(k), "Light it with an igniter. It burns while there is something to heat");
        k.note(80, "Between heats the fire banks for a while, then goes out; new work lights it again");
        k.fire(new ItemStack(Items.COAL, 3), false);
        k.idle(10);
        smith.hold(ItemStack.EMPTY);
        smith.act(SmithClip.TAKE_LOW);
        k.nbt(k.forge, SmithsForgeBlockEntity.class, tag -> tag.put("Fuel", ItemStack.EMPTY.save(new net.minecraft.nbt.CompoundTag())));
        k.say(70, firebox(k), "Sneak-use with an empty hand to take back fuel that is not burning");
        smith.hold(new ItemStack(Items.LAVA_BUCKET));
        k.idle(10);
        smith.act(SmithClip.PLACE_LOW);
        smith.hold(new ItemStack(Items.BUCKET));
        k.lava(20 * 60 * 10);
        k.say(80, firebox(k), "Lava is different: it heats straight away, with no igniter");
        k.say(70, firebox(k), "An empty bucket scoops a full bucket back out");
    }

    private static void materialsAndUnits(SceneKit k) {
        k.showStations();
        k.example();
        SceneKit.Actor smith = k.actor(k.stand(k.forge), new ItemStack(Items.IRON_NUGGET), ItemStack.EMPTY);
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.PLACE);
        k.deposits(new ItemStack(Items.IRON_NUGGET), 1);
        k.say(60, basin(k), "A nugget is 1 unit");
        smith.hold(new ItemStack(Items.IRON_INGOT));
        smith.act(SmithClip.PLACE);
        k.deposits(new ItemStack(Items.IRON_INGOT), 9);
        k.say(60, basin(k), "An ingot or raw ore is 9");
        smith.hold(new ItemStack(Items.IRON_BLOCK));
        smith.act(SmithClip.PLACE);
        k.deposits(new ItemStack(Items.IRON_BLOCK), 81);
        k.say(60, basin(k), "A storage block is 81");
        smith.hold(new ItemStack(Items.GOLD_INGOT));
        smith.act(SmithClip.REFUSE);
        k.outline(k.forge, PonderPalette.RED, 60);
        k.warn(80, basin(k), "One metal family per forge: gold is refused while it holds iron");
        smith.hold(ItemStack.EMPTY);
        k.fire(new ItemStack(Items.COAL, 8), true);
        k.molten(91);
        k.say(70, basin(k), "Melted, it is 91 units of iron");
        k.idle(10);
        k.at(k.forge, SmithsForgeBlockEntity.class, f -> f.castUnits(81));
        k.scene.world().createItemEntity(k.top(k.forge).add(0, 0.3, 0.4), new Vec3(0, 0.25, 0.1), new ItemStack(Items.IRON_INGOT, 9));
        k.say(90, basin(k), "Cast free metal back into ingots from the pattern book's Cast panel: 9 units each");
        k.say(80, basin(k), "What does not make a whole ingot stays molten, ready for the next piece");
    }

    private static void planCommitCancel(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        readyForge(k, sword.units());
        SceneKit.Actor smith = k.actor(k.stand(k.forge), ItemStack.EMPTY, SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.PLACE);
        k.at(k.forge, SmithsForgeBlockEntity.class, f -> f.setPlan(sword.recipe()));
        k.say(80, book(k), "Pin a pattern in the book on the rim. Pinning spends nothing");
        k.note(70, "A pattern you cannot make yet is listed dimmed, with what it still needs");
        smith.act(SmithClip.COMMIT, TONGS);
        k.commit(sword.job(ThermalRules.FRESH_BILLET));
        k.say(90, tray(k), "Committing reserves the metal and the exact components; the billet appears on the tray");
        smith.act(SmithClip.CANCEL);
        k.say(60, tray(k), "Changed your mind? Before the billet is drawn, sneak-use the tray with an empty hand");
        smith.act(SmithClip.CANCEL);
        k.at(k.forge, SmithsForgeBlockEntity.class, SmithsForgeBlockEntity::cancelJob);
        k.scene.world().createItemEntity(tray(k).add(0, 0.2, 0.3), new Vec3(0, 0.2, 0.08), new ItemStack(Items.STICK));
        k.say(90, tray(k), "...twice, to confirm. The metal is free again and the components come back, once");
    }

    private static void evenHeat(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        readyForge(k, sword.units());
        k.commit(sword.job(ThermalRules.FRESH_BILLET));
        SceneKit.Actor smith = k.actor(k.stand(k.forge), ItemStack.EMPTY, SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        for (int zone = 0; zone < ThermalRules.ZONES; zone++) {
            Vec3 at = k.part(k.forge, StationLayout.trayZone(1, zone));
            k.scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "zone" + zone,
                    new net.minecraft.world.phys.AABB(at.add(-0.09, -0.03, -0.06), at.add(0.09, 0.05, 0.06)), 70);
        }
        k.say(80, tray(k), "The billet has three zones, each with its own heat. The middle of the tray is hottest");
        k.say(60, firebox(k), "A lit fire alone only brings it to a low working heat");
        k.tell(80, bellows(k), "Each bellows stroke drives the fire hotter for a few seconds");
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(0);
        k.tell(80, tray(k), "Turn the billet along the tray so both ends get their share");
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(2);
        pump(k, smith, 4);
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(1);
        pump(k, smith, 3);
        k.say(80, tray(k), "Dark, red, cherry, orange, yellow: the status names the heat in words too");
        k.good(80, tray(k), "Draw once the coolest zone is workable; ideal across all three is best");
    }

    private static void overheatAndScale(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        readyForge(k, sword.units());
        ForgeJob cold = sword.job(3000);
        k.commit(cold);
        SceneKit.Actor smith = k.actor(k.stand(k.forge), ItemStack.EMPTY, SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.REFUSE, TONGS);
        k.warn(80, tray(k), "Too cold: the billet cannot be drawn until its coolest zone is workable");
        ForgeJob uneven = sword.job(6000);
        uneven.heat = new int[]{4200, 7000, 5000};
        k.commit(uneven);
        k.warn(90, tray(k), "Uneven: one end lags. It still draws, but heats worse, and that is recorded");
        smith.act(SmithClip.TURN_BILLET, TONGS);
        k.turnBillet(0);
        k.say(70, tray(k), "Turn it so the cool end sits in the hottest middle");
        ForgeJob hot = sword.job(8800);
        hot.scale = 300;
        k.commit(hot);
        k.warn(90, tray(k), "Too hot: above the bands the metal builds scale, which costs quality");
        k.note(90, "Left far too hot, it can burn and become Faulty, if this server allows burning (the guide shows this server's rule)");
        k.lit(false);
        k.nbt(k.forge, SmithsForgeBlockEntity.class, tag -> tag.putInt("Air", 0));
        k.say(80, tray(k), "Correct it: stop pumping and let it come down into the band, then draw");
        k.note(70, "Hammering knocks some scale off again");
    }

    private static void drawAndTransport(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        readyForge(k, sword.units());
        k.commit(sword.job(6600));
        SceneKit.Actor smith = k.actor(k.stand(k.forge), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_FORGE);
        smith.play(SmithClip.DRAW, TONGS);
        k.idle(SmithClip.DRAW.contact);
        k.drawToTongs(smith, SceneKit.hammer());
        k.say(80, tray(k), "Empty tongs close around the billet and draw it: now it is a workpiece");
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.anvil, 30);
        k.say(80, new Vec3(3.5, 2.4, 1.1), "Carried, it keeps its progress. It cools in the air while you carry it");
        smith.ready(SmithClip.READY_ANVIL);
        smith.play(SmithClip.PLACE, TONGS);
        k.idle(SmithClip.PLACE.contact);
        k.placeOnAnvil(smith, SceneKit.hammer());
        k.say(70, anvilFace(k), "Loaded tongs set it down on the anvil; empty tongs pick it up again");
        smith.play(SmithClip.TAKE, TONGS);
        k.idle(SmithClip.TAKE.contact);
        k.takeFromAnvil(smith, SceneKit.hammer());
        k.idle(6);
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.forge, 30);
        smith.ready(SmithClip.READY_FORGE);
        smith.play(SmithClip.PLACE_LOW, TONGS);
        k.idle(SmithClip.PLACE_LOW.contact);
        k.placeOnRest(smith, SceneKit.hammer());
        k.say(80, rest(k), "The forge's rest takes it too, to reheat. Wherever it goes, it is one piece, never a copy");
    }

    // ------------------------------------------------------------------ the anvil

    private static void anvilBasics(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        k.example();
        WorkpieceData piece = sword.forged(7200);
        k.onAnvil(piece);
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        k.say(80, anvilFace(k), "Chalk marks outline what is left to do. Aim at a marked part and strike");
        int blade = piece.process().profile.operationIndex("draw_blade");
        int point = piece.process().profile.operationIndex("set_point");
        int edge = piece.process().profile.operationIndex("dress_edge");
        smith.act(SmithClip.STRIKE_LIGHT);
        k.strike(point, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.NEEDS_PREREQUISITE);
        k.warn(80, anvilFace(k), "Refused: the point needs its blade drawn first. The message says why");
        smith.act(SmithClip.STRIKE_LIGHT);
        k.strike(edge, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.WRONG_FACE);
        k.warn(70, anvilFace(k), "Refused: the edge is on the other face");
        smith.play(SmithClip.STRIKE_LIGHT);
        k.idle(SmithClip.STRIKE_LIGHT.contact);
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.ACCEPTED);
        k.sparks(k.anvil);
        k.idle(10);
        k.say(70, anvilFace(k), "A light blow: clean work on any part");
        for (int i = 0; i < 2; i++) {
            smith.play(SmithClip.STRIKE_HEAVY);
            k.idle(SmithClip.STRIKE_HEAVY.contact);
            k.strike(blade, ShapingRules.Strength.HEAVY, ShapingRules.Outcome.ACCEPTED);
            k.sparks(k.anvil);
            k.idle(SmithClip.STRIKE_HEAVY.length - SmithClip.STRIKE_HEAVY.contact + 4);
        }
        k.say(90, anvilFace(k), "Hold the heavy-blow key for rough work like drawing: it moves more metal, but mars finishing work");
        k.note(80, "Where inside the part you hit does not matter; the right part, in order, at the right heat does");
    }

    private static void turnAndReheat(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        readyForge(k, sword.units());
        WorkpieceData cooling = sword.forged(4400);
        k.onAnvil(cooling);
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        int blade = cooling.process().profile.operationIndex("draw_blade");
        int edge = cooling.process().profile.operationIndex("dress_edge");
        smith.act(SmithClip.STRIKE_LIGHT);
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.TOO_COLD);
        k.warn(80, anvilFace(k), "Too cold: below its workable heat the metal does not move");
        smith.play(SmithClip.TAKE, TONGS);
        k.idle(SmithClip.TAKE.contact);
        k.takeFromAnvil(smith, SceneKit.hammer());
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.forge, 30);
        smith.ready(SmithClip.READY_FORGE);
        smith.play(SmithClip.PLACE_LOW, TONGS);
        k.idle(SmithClip.PLACE_LOW.contact);
        k.placeOnRest(smith, SceneKit.hammer());
        k.say(80, rest(k), "Put it on the forge's reheat rest. All its shaping stays");
        pump(k, smith, 6);
        k.idle(30);
        smith.play(SmithClip.TAKE_LOW, TONGS);
        k.idle(SmithClip.TAKE_LOW.contact);
        k.takeFromRest(smith, SceneKit.hammer());
        smith.ready(SmithClip.CARRY);
        smith.goTo(k.anvil, 30);
        smith.ready(SmithClip.READY_ANVIL);
        smith.play(SmithClip.PLACE, TONGS);
        k.idle(SmithClip.PLACE.contact);
        k.placeOnAnvil(smith, SceneKit.hammer());
        k.say(70, anvilFace(k), "Back on the anvil, hot again, with its work intact");
        smith.play(SmithClip.STRIKE_LIGHT);
        k.idle(SmithClip.STRIKE_LIGHT.contact);
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.ACCEPTED);
        k.sparks(k.anvil);
        k.idle(10);
        smith.act(SmithClip.STRIKE_LIGHT);
        k.strike(edge, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.WRONG_FACE);
        k.warn(70, anvilFace(k), "This part is on the other face");
        smith.act(SmithClip.FLIP, TONGS);
        k.turnPiece();
        k.say(80, anvilFace(k), "Turn it over with the flip key or a use-click");
    }

    private static void marksAndRecovery(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        // Placed at the top of the ideal band: the clean blows below still land in it (the piece cools as the scene runs).
        WorkpieceData piece = sword.forged(7100);
        int tang = piece.process().profile.operationIndex("form_tang");
        int needed = 0;
        WorkpieceData done = piece;
        while (!done.process().complete(tang) && needed < 20) {
            done = TutorialExamples.strike(done, tang, ShapingRules.Strength.NORMAL, 7100, ShapingRules.Outcome.ACCEPTED);
            needed++;
        }
        k.onAnvil(done);
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        k.tell(60, anvilFace(k), "The tang is done: its work is saturated");
        k.idle(30);
        for (int i = 0; i < 2; i++) {
            smith.play(SmithClip.STRIKE_HEAVY);
            k.idle(SmithClip.STRIKE_HEAVY.contact);
            k.strike(tang, ShapingRules.Strength.HEAVY, ShapingRules.Outcome.OVERWORKED);
            k.idle(SmithClip.STRIKE_HEAVY.length - SmithClip.STRIKE_HEAVY.contact + 4);
        }
        k.flag(80, anvilFace(k), "More blows there only leave marks, and marks cost quality");
        k.idle(40);
        for (int i = 0; i < 2; i++) {
            smith.play(SmithClip.STRIKE_LIGHT);
            k.idle(SmithClip.STRIKE_LIGHT.contact);
            k.strike(tang, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.CORRECTED);
            k.sparks(k.anvil);
            k.idle(SmithClip.STRIKE_LIGHT.length - SmithClip.STRIKE_LIGHT.contact + 4);
        }
        k.good(90, anvilFace(k), "A few clean, light blows at the ideal heat smooth the marks out again");
        k.note(70, "A heavy blow on finishing work leaves marks too");
    }

    // ------------------------------------------------------------------ the trough and fitting

    private static WorkpieceData shapedSword(int heat) {
        return TutorialExamples.shapeAll(sword().forged(heat), heat, (p, op) -> {});
    }

    /** How long a piece quenches in this game's trough (the profile's time and the synchronised multiplier). */
    private static int quenchTicks(WorkpieceData piece) {
        return com.otectus.immersivesmithing.work.QuenchRules.duration(piece.process(),
                com.otectus.immersivesmithing.config.ServerConfig.get(com.otectus.immersivesmithing.config.ServerConfig.TROUGH_QUENCH_TIME_MULTIPLIER));
    }

    private static void quench(SceneKit k) {
        WorkpieceData shaped = shapedSword(6800);
        k.showStations();
        SceneKit.Actor smith = k.actor(k.stand(k.trough), new ItemStack(Items.WATER_BUCKET), SceneKit.tongs(shaped));
        k.carry(smith, new ItemStack(Items.WATER_BUCKET), shaped);
        smith.ready(SmithClip.READY_TROUGH);
        smith.act(SmithClip.PLACE_LOW, HAMMER);
        k.water(1);
        smith.hold(new ItemStack(Items.BUCKET), SceneKit.tongs(shaped));
        k.say(70, water(k), "Fill the trough with water buckets: each is good for several quenches");
        quenchOnce(k, smith, ItemStack.EMPTY, shaped);
        smith.ready(SmithClip.READY_TROUGH);
        k.good(70, water(k), "Lifted after the hiss: quenched");
        k.note(80, "Anything from the end of the hiss to a while after is a perfect quench");
    }

    private static void quenchInterruptions(SceneKit k) {
        WorkpieceData shaped = shapedSword(6800);
        k.showStations();
        k.water(2);
        SceneKit.Actor smith = k.actor(k.stand(k.trough), ItemStack.EMPTY, SceneKit.tongs(shaped));
        k.carry(smith, ItemStack.EMPTY, shaped);
        smith.ready(SmithClip.READY_TROUGH);
        smith.play(SmithClip.QUENCH_LOWER, TONGS);
        k.lowerCarried(smith, ItemStack.EMPTY);
        k.idle(4);
        smith.play(SmithClip.QUENCH_LIFT, TONGS);
        k.liftToTongs(smith, ItemStack.EMPTY);
        k.say(80, water(k), "Lifted before it reaches the water: nothing is used, nothing changes");
        smith.play(SmithClip.QUENCH_LOWER, TONGS);
        k.lowerCarried(smith, ItemStack.EMPTY);
        k.idle(com.otectus.immersivesmithing.work.QuenchRules.BOUNDARY_TICKS);
        k.immerse();
        smith.ready(SmithClip.QUENCH_HOLD);
        k.idle(15);
        smith.play(SmithClip.QUENCH_LIFT, TONGS);
        k.idle(SmithClip.QUENCH_LIFT.contact);
        k.liftToTongs(smith, ItemStack.EMPTY);
        smith.ready(SmithClip.READY_TROUGH);
        k.say(80, water(k), "Lifted early: it keeps its progress. Its water was used once, when it first went under");
        smith.play(SmithClip.QUENCH_LOWER, TONGS);
        k.lowerCarried(smith, ItemStack.EMPTY);
        k.idle(com.otectus.immersivesmithing.work.QuenchRules.BOUNDARY_TICKS);
        k.immerse();
        smith.ready(SmithClip.QUENCH_HOLD);
        k.say(80, water(k), "Lower it again to finish. Each extra dip costs a little quality");
        k.note(80, "Left in very long, it cools completely and costs a little more");
        k.idle(Math.max(0, quenchTicks(shaped) - 180));
        smith.play(SmithClip.QUENCH_LIFT, TONGS);
        k.idle(SmithClip.QUENCH_LIFT.contact);
        k.liftToTongs(smith, ItemStack.EMPTY);
        smith.ready(SmithClip.READY_TROUGH);
        k.good(60, water(k), "Lifted after the hiss: done");
    }

    private static void fitting(SceneKit k) {
        WorkpieceData cooled = TutorialExamples.cooled(shapedSword(6800));
        k.showStations();
        k.onAnvil(cooled);
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), ItemStack.EMPTY, SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        k.say(80, anvilFace(k), "A piece that needs components comes out of the water cooled but unfinished");
        k.say(80, anvilFace(k), "Its components were reserved when you committed: the stick waits at its socket");
        smith.act(SmithClip.FIT, HAMMER);
        k.fit(0);
        k.success(k.anvil);
        k.say(80, anvilFace(k), "Use the anvil with an empty hand to fit each one. The last fitting finishes it");
        smith.act(SmithClip.COLLECT, TONGS);
        k.collect();
        smith.hold(TutorialExamples.finished(TutorialExamples.fitted(cooled, 0)), SceneKit.tongs());
        k.good(70, k.top(k.anvil), "Collect it from the anvil");
        TutorialExamples.Example shears = TutorialExamples.atlas("generic");
        if (shears != null) {
            WorkpieceData plain = TutorialExamples.cooled(TutorialExamples.shapeAll(shears.forged(6800), 6800, (p, op) -> {}));
            k.finishOnAnvil(plain);
            k.say(90, anvilFace(k), "A piece with nothing to fit, like shears, is finished as it leaves the water");
        }
    }

    // ------------------------------------------------------------------ refinement

    private static ItemStack gradedSword(int forge, int anvil) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        new QualityData(forge, anvil, false).apply(stack);
        return stack;
    }

    private static void grindstone(SceneKit k) {
        k.showStations();
        k.example();
        ItemStack sword = gradedSword(62, 58);
        SceneKit.Actor smith = k.actor(k.stand(k.grindstone), sword, ItemStack.EMPTY);
        smith.ready(SmithClip.READY_GRINDSTONE);
        smith.act(SmithClip.PLACE);
        k.atWheel(sword);
        smith.hold(ItemStack.EMPTY);
        Vec3 wheel = k.part(k.grindstone, StationLayout.WHEEL_CONTACT);
        k.say(80, wheel, "Use the grindstone holding a finished, smithed piece: it rests by the wheel, and the price of one pass is shown");
        k.at(k.grindstone, SmithsGrindstoneBlockEntity.class, g -> g.setEfficacy(true));
        k.say(70, wheel, "Choose what to refine: durability or efficacy");
        smith.play(SmithClip.GRIND_ENTER);
        k.idle(SmithClip.GRIND_ENTER.length);
        smith.ready(SmithClip.GRIND_LOOP);
        k.contact(true);
        k.idle(30);
        k.contact(false);
        smith.ready(SmithClip.READY_GRINDSTONE);
        smith.play(SmithClip.GRIND_EXIT);
        k.say(80, wheel, "Lifted before the pass completes: nothing happens, and nothing is charged");
        smith.play(SmithClip.GRIND_ENTER);
        k.idle(SmithClip.GRIND_ENTER.length);
        smith.ready(SmithClip.GRIND_LOOP);
        k.contact(true);
        k.tell(90, wheel, "Hold the edge to the turning wheel for a whole pass");
        k.idle(100);
        k.contact(false);
        ItemStack better = gradedSword(62, 63);
        k.atWheel(better);
        smith.ready(SmithClip.READY_GRINDSTONE);
        smith.play(SmithClip.GRIND_EXIT);
        k.success(k.grindstone);
        k.good(90, wheel, "The pass completes: the score rises a step, and the experience is charged now, once");
        smith.act(SmithClip.TAKE);
        k.at(k.grindstone, SmithsGrindstoneBlockEntity.class, SmithsGrindstoneBlockEntity::takePiece);
        smith.hold(better);
        k.say(70, wheel, "Sneak-use with an empty hand to take it back. Faulty pieces cannot be refined");
    }

    private static void qualityAndMark(SceneKit k) {
        k.showStations();
        ItemStack sword = gradedSword(78, 86);
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), sword, ItemStack.EMPTY);
        smith.ready(SmithClip.READY_ANVIL);
        k.say(90, new Vec3(3.5, 2.6, 1.1), "Every smithed piece carries two scores: the Forge score sets durability, the Anvil score efficacy");
        k.note(80, "Hover a piece for its grade; hold Shift for both scores and what they do");
        smith.act(SmithClip.STAMP);
        k.success(k.anvil);
        k.say(90, anvilFace(k), "Sneak-use a Smith's Anvil with a finished piece in hand to engrave a title and an inscription");
        k.note(90, "A finished piece records who completed it. Engraving never changes its grade");
    }

    // ------------------------------------------------------------------ recovery

    private static void recycleAndCast(SceneKit k) {
        k.showStations();
        k.example();
        SceneKit.Actor smith = k.actor(k.stand(k.forge), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY);
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.RECYCLE);
        k.deposits(new ItemStack(Items.IRON_SWORD), 18);
        smith.hold(ItemStack.EMPTY);
        k.say(90, basin(k), "Metal equipment goes back into a forge of its metal: use it on the basin");
        k.say(80, basin(k), "It does not melt yet: until the fire has melted it, you can take it back unchanged");
        k.warn(80, basin(k), "Once melted, enchantments, quality and custom names are gone for good");
        k.fire(new ItemStack(Items.COAL, 4), true);
        k.idle(20);
        k.molten(18);
        k.say(70, basin(k), "Its metal is back in the basin: 18 units");
        k.note(80, "A workpiece in tongs is recycled only on purpose: sneak-use the basin with it, twice");
        k.at(k.forge, SmithsForgeBlockEntity.class, f -> f.castUnits(9));
        k.scene.world().createItemEntity(k.top(k.forge).add(0, 0.3, 0.4), new Vec3(0, 0.25, 0.1), new ItemStack(Items.IRON_INGOT));
        k.say(90, basin(k), "Cast free metal from the pattern book. Casting needs no fuel and gives no quality");
    }

    private static void toolTiers(SceneKit k) {
        k.showStations();
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), new ItemStack(ModItems.hammer(SmithingTier.STONE)), new ItemStack(ModItems.tongs(SmithingTier.STONE)));
        smith.ready(SmithClip.READY_ANVIL);
        String[] names = {"Stone", "Iron", "Diamond", "Netherite"};
        SmithingTier[] tiers = {SmithingTier.STONE, SmithingTier.IRON, SmithingTier.DIAMOND, SmithingTier.NETHERITE};
        for (int i = 0; i < tiers.length; i++) {
            smith.hold(new ItemStack(ModItems.hammer(tiers[i])), new ItemStack(ModItems.tongs(tiers[i])));
            smith.act(SmithClip.STRIKE_LIGHT);
            k.tell(40, new Vec3(3.5, 2.5, 1.1), names[i]);
            k.idle(30);
        }
        k.say(90, new Vec3(3.5, 2.5, 1.1), "Better tools last longer, and a better hammer recovers a little faster between blows");
        k.warn(90, anvilFace(k), "Tiers never add quality: a careful smith makes Masterwork with stone tools");
        k.note(80, "Repair tools with their material at a vanilla anvil. Tool wear never destroys a workpiece in the tongs");
    }

    private static void workViews(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        k.onAnvil(sword.forged(7000));
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        smith.ready(SmithClip.READY_ANVIL);
        k.note(90, "Two ways to work: Cinematic flies the camera to a framed view of the station; World never moves the camera");
        k.turn(-30);
        k.idle(20);
        int blade = sword.forged(7000).process().profile.operationIndex("draw_blade");
        k.input(anvilFace(k), Pointing.DOWN, 50).leftClick().withItem(SceneKit.hammer());
        smith.play(SmithClip.STRIKE_LIGHT);
        k.idle(SmithClip.STRIKE_LIGHT.contact);
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.ACCEPTED);
        k.sparks(k.anvil);
        k.say(80, anvilFace(k), "Point at a part and click: your attack button acts, your use button is the second action");
        k.note(90, "Or pick parts with the arrow keys and act with Space: every action works from the keyboard");
        k.turn(30);
        k.idle(20);
        k.note(90, "Both views use the same rules and reach the same quality");
        k.note(80, "Escape, the inventory key or the work key leave at once; a movement key flies to the station beside");
        k.note(80, "Tap the help key at a station for its page in the Smithing Guide; hold it to watch a demonstration");
    }

    private static void sharedWorkshop(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        WorkpieceData piece = sword.forged(7000);
        k.onAnvil(piece);
        SceneKit.Actor first = k.actor(k.stand(k.anvil), SceneKit.hammer(), SceneKit.tongs());
        first.ready(SmithClip.READY_ANVIL);
        first.act(SmithClip.STRIKE_LIGHT);
        int blade = piece.process().profile.operationIndex("draw_blade");
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.ACCEPTED);
        k.say(60, anvilFace(k), "One smith works a station at a time");
        SceneKit.Actor second = k.actor(new Vec3(1.5, 1, 0.4), SceneKit.hammer(), SceneKit.tongs());
        second.goTo(k.anvil, 25);
        second.act(SmithClip.REFUSE);
        k.warn(80, anvilFace(k), "Another smith is told the station is busy; others can watch the work");
        first.ready(null);
        first.walk(new Vec3(4.6, 1, 0.4), 25);
        k.say(80, anvilFace(k), "When the first smith lets go, the station is free");
        second.ready(SmithClip.READY_ANVIL);
        second.play(SmithClip.STRIKE_LIGHT);
        k.idle(SmithClip.STRIKE_LIGHT.contact);
        k.strike(blade, ShapingRules.Strength.NORMAL, ShapingRules.Outcome.ACCEPTED);
        k.sparks(k.anvil);
        k.good(80, anvilFace(k), "The second smith carries on the same piece: never a copy");
        k.note(90, "A committed job stays its smith's for a while after they last touched it; then anyone may work, draw or cancel it");
    }

    private static void interruptedWork(SceneKit k) {
        TutorialExamples.Example sword = sword();
        k.showStations();
        WorkpieceData piece = sword.forged(6800);
        SceneKit.Actor smith = k.actor(k.stand(k.forge), SceneKit.hammer(), SceneKit.tongs(piece));
        smith.ready(SmithClip.CARRY);
        smith.hold(SceneKit.hammer(), ItemStack.EMPTY);
        k.scene.world().createItemEntity(new Vec3(2.0, 1.6, 1.1), new Vec3(0.05, 0.1, 0.05), SceneKit.tongs(piece));
        k.say(90, new Vec3(2.0, 1.3, 1.1), "Dropped tongs keep the workpiece and all its progress; anyone can pick them up and carry on");
        k.onAnvil(piece);
        k.idle(10);
        k.scene.world().destroyBlock(k.anvil);
        k.scene.world().createItemEntity(k.centre(k.anvil), new Vec3(0, 0.2, 0), workpieceItem(piece));
        k.say(90, k.centre(k.anvil), "If an anvil breaks, the piece drops as a Hot Workpiece item with its progress");
        k.say(80, k.centre(k.anvil), "Use empty tongs in the air to pick it up again");
        k.note(80, "A carried piece cools only in a loaded world: never while you are offline or its chunk is unloaded");
    }

    private static ItemStack workpieceItem(WorkpieceData piece) {
        ItemStack stack = new ItemStack(ModItems.HOT_WORKPIECE.get());
        com.otectus.immersivesmithing.workpiece.WorkpieceCodec.setHeld(stack, piece);
        return stack;
    }

    // ------------------------------------------------------------------ packs and mods

    private static void automation(SceneKit k) {
        k.showAll();
        k.example();
        BlockPos above = k.forge.above(), behind = k.forge.south();
        k.outline(above, PonderPalette.GREEN, 70);
        k.say(80, k.centre(above), "Hoppers and pipes feed metal in from the top and sides");
        k.deposits(new ItemStack(Items.IRON_INGOT, 2), 9);
        k.outline(behind, PonderPalette.GREEN, 70);
        k.say(80, k.centre(behind), "Fuel goes in from below and the back");
        k.fire(new ItemStack(Items.COAL, 8), true);
        k.idle(20);
        k.molten(18);
        BlockPos comparator = k.forge.east();
        k.scene.world().modifyBlock(comparator, s -> s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                ? s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, true) : s, false);
        k.scene.world().modifyBlock(comparator.east(), s -> s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                ? s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true) : s, false);
        k.say(80, k.centre(comparator), "Comparators read how full the forge is, and the trough");
        k.note(90, "Which faces take what is this server's setting: the Smithing Guide shows the live answer");
        k.warn(100, tray(k), "Automation never pins a pattern, commits, heats or draws a billet, shapes, quenches or fits");
        k.good(70, tray(k), "Every item is made by a smith");
    }

    private static void recipeRoutes(SceneKit k) {
        k.showStations();
        k.scene.world().createItemEntity(new Vec3(0.8, 1.8, 1.4), Vec3.ZERO, new ItemStack(Items.CRAFTING_TABLE));
        k.scene.world().createItemEntity(new Vec3(2.5, 2.0, 2.5), Vec3.ZERO, new ItemStack(Items.IRON_SWORD));
        k.say(90, new Vec3(2.5, 1.9, 2.5), "A replaced recipe: the forge makes the iron sword, and the crafting table no longer does");
        k.say(80, new Vec3(0.8, 1.6, 1.4), "Recipes the mod keeps still work as before, such as a native reshaping");
        k.say(80, new Vec3(0.8, 1.6, 1.4), "A pack can disable or exclude a route: then the item is made the other way, or not at all");
        k.note(100, "The current answer for this server: the Smithing Guide's recipe cards, JEI, or /immersivesmithing recipe for operators");
    }

    private static void netherite(SceneKit k) {
        k.showStations();
        k.example();
        SceneKit.Actor smith = k.actor(k.stand(k.forge), new ItemStack(Items.NETHERITE_INGOT, 2), ItemStack.EMPTY);
        smith.ready(SmithClip.READY_FORGE);
        smith.act(SmithClip.PLACE);
        k.nbt(k.forge, SmithsForgeBlockEntity.class, tag -> {
            tag.putString("Family", "minecraft:netherite");
            tag.putInt("Tint", 0x4A4042);
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            net.minecraft.nbt.CompoundTag d = new net.minecraft.nbt.CompoundTag();
            d.put("Stack", new ItemStack(Items.NETHERITE_INGOT, 2).save(new net.minecraft.nbt.CompoundTag()));
            d.putInt("Units", 9);
            list.add(d);
            tag.put("Deposits", list);
        });
        smith.hold(ItemStack.EMPTY);
        k.say(90, basin(k), "Netherite equipment is forged directly from netherite ingots: no smithing template, no diamond tool");
        smith.hold(new ItemStack(Items.LAVA_BUCKET));
        smith.act(SmithClip.PLACE_LOW);
        smith.hold(new ItemStack(Items.BUCKET));
        k.lava(20 * 60 * 10);
        k.say(90, firebox(k), "It needs the heat of lava, unless this server changed that. Lava needs no igniter");
        k.note(90, "Other mods' smithing-table upgrades work the same way: forged from the metal, in the shape of the item");
    }

    private static void epicKnights(SceneKit k) {
        k.showStations();
        // The same texts whether or not Epic Knights is installed (Ponder numbers its texts in order).
        k.note(100, "This lesson is about Epic Knights: with it installed, its armour and weapons are smithed like any other metal gear");
        SceneKit.Actor smith = k.actor(k.stand(k.anvil), new ItemStack(Items.IRON_CHESTPLATE), ItemStack.EMPTY);
        smith.ready(SmithClip.READY_ANVIL);
        k.say(100, anvilFace(k), "A structural upgrade consumes the exact base piece, the added metal and every fitting");
        k.say(100, anvilFace(k), "Both scores and the maker are renewed; names, enchantments, decorations and wear survive");
        k.note(100, "Gilding, dyes, heraldry, trims and other cosmetic changes keep their native recipes, quality and maker");
        k.note(90, "Fire or unload guns before upgrading or melting them");
        k.note(80, "The recipe card in the Smithing Guide shows the exact pieces for this server");
    }

    private CatalogScenes() {}
}
