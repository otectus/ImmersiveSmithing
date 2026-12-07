package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.block.SmithsForgeBlock;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.ForgeJob;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The tutorials' scene kit: the bench layouts (each a structure under {@code assets/immersive_smithing/ponder/}), short
 * texts that point at what matters, and station states set through the stations' own methods and save format, in the
 * tutorial's level only. Everything here is a Ponder instruction: it runs at its moment in the scene and again, from the
 * start, on every replay. Camera turns are skipped under reduced tutorial motion.
 */
final class SceneKit {
    /**
     * Where the stations face on every bench: north, toward Ponder's camera (which looks from the north-west), so their
     * working fronts are in view and the smith, in front of them, is seen over the shoulder. Also in the structures
     * (tools/generate_ponder_structures.py).
     */
    static final Direction FACING = Direction.NORTH;

    /** The bench layouts: plate size and where each station stands (facing {@link #FACING}). */
    enum Layout {
        WORKSHOP("workshop", 9, at(1, 3), at(3, 3), at(5, 3), at(7, 3)),
        FORGE("forge", 5, at(2, 2), null, null, null),
        FORGE_ANVIL("forge_anvil", 5, at(1, 2), at(3, 2), null, null),
        ANVIL_TROUGH("anvil_trough", 5, null, at(1, 2), at(3, 2), null),
        GRINDSTONE("grindstone", 5, null, null, null, at(2, 2)),
        AUTOMATION("automation", 5, at(2, 2), null, null, null);

        final String structure;
        final int plate;
        @Nullable
        final BlockPos forge, anvil, trough, grindstone;

        Layout(String structure, int plate, @Nullable BlockPos forge, @Nullable BlockPos anvil, @Nullable BlockPos trough, @Nullable BlockPos grindstone) {
            this.structure = structure;
            this.plate = plate;
            this.forge = forge;
            this.anvil = anvil;
            this.trough = trough;
            this.grindstone = grindstone;
        }

        private static BlockPos at(int x, int z) {
            return new BlockPos(x, 1, z);
        }
    }

    final SceneBuilder scene;
    final SceneBuildingUtil util;
    final Lessons lesson;
    final Layout layout;
    @Nullable
    final BlockPos forge, anvil, trough, grindstone;
    private final boolean reducedMotion;

    private SceneKit(SceneBuilder scene, SceneBuildingUtil util, Lessons lesson, Layout layout) {
        this.scene = scene;
        this.util = util;
        this.lesson = lesson;
        this.layout = layout;
        this.forge = layout.forge;
        this.anvil = layout.anvil;
        this.trough = layout.trough;
        this.grindstone = layout.grindstone;
        this.reducedMotion = ClientConfig.get(ClientConfig.TUTORIAL_MOTION) == ClientConfig.TutorialMotion.REDUCED || ClientConfig.get(ClientConfig.REDUCED_MOTION);
    }

    /** A storyboard: the title, the bench, then the lesson's program. */
    static PonderStoryBoard board(Lessons lesson, Layout layout, String title, Consumer<SceneKit> program) {
        return (scene, util) -> {
            SceneKit kit = new SceneKit(scene, util, lesson, layout);
            scene.title(lesson.id(), title);
            scene.configureBasePlate(0, 0, layout.plate);
            if (layout.plate > 5) scene.scaleSceneView(0.7F);
            scene.showBasePlate();
            scene.idle(10);
            program.accept(kit);
            scene.idle(20);
            scene.markAsFinished();
        };
    }

    // ------------------------------------------------------------------ layout

    /** Brings in the stations of the layout, one by one. */
    void showStations() {
        for (BlockPos pos : new BlockPos[]{forge, anvil, trough, grindstone}) {
            if (pos == null) continue;
            scene.world().showSection(util.select().position(pos), Direction.DOWN);
            scene.idle(6);
        }
    }

    /** Brings in everything above the plate (stations and the blocks around them). */
    void showAll() {
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        scene.idle(15);
    }

    void show(BlockPos pos) {
        scene.world().showSection(util.select().position(pos), Direction.DOWN);
        scene.idle(6);
    }

    void idle(int ticks) {
        scene.idle(ticks);
    }

    void turn(float degrees) {
        if (!reducedMotion) scene.rotateCameraY(degrees);
    }

    void focus(BlockPos pos) {
        scene.special().movePointOfInterest(pos);
    }

    // ------------------------------------------------------------------ text

    /** A short text pointing at a spot, a keyframe at its start; the scene waits {@code ticks} plus a beat to read. */
    void say(int ticks, Vec3 at, String text, Object... args) {
        text(ticks, text, args).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(ticks + 10);
    }

    /** As {@link #say} without waiting: the scene goes on while it shows. */
    void tell(int ticks, Vec3 at, String text, Object... args) {
        text(ticks, text, args).pointAt(at).placeNearTarget();
    }

    /** A text that points at nothing (a rule, a summary), at the top. */
    void note(int ticks, String text, Object... args) {
        text(ticks, text, args).independent(0).attachKeyFrame();
        scene.idle(ticks + 10);
    }

    /** A warning in red (what goes wrong, what is refused), pointing at a spot. */
    void warn(int ticks, Vec3 at, String text, Object... args) {
        text(ticks, text, args).colored(PonderPalette.RED).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(ticks + 10);
    }

    /** A warning in red that stays up while the scene goes on (the beats it warns about happen under it). */
    void flag(int ticks, Vec3 at, String text, Object... args) {
        text(ticks, text, args).colored(PonderPalette.RED).pointAt(at).placeNearTarget().attachKeyFrame();
    }

    /** A success in green, pointing at a spot. */
    void good(int ticks, Vec3 at, String text, Object... args) {
        text(ticks, text, args).colored(PonderPalette.GREEN).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(ticks + 10);
    }

    /** The bundled example notice: these numbers are the mod's defaults and a pack can change them. */
    void example() {
        scene.overlay().showText(70).sharedText(ImmersiveSmithing.id("example")).colored(PonderPalette.BLUE).independent(0);
        scene.idle(80);
    }

    private TextElementBuilder text(int ticks, String text, Object... args) {
        TextElementBuilder builder = scene.overlay().showText(ticks);
        return args.length == 0 ? builder.text(text) : builder.text(text, args);
    }

    // ------------------------------------------------------------------ markers

    void outline(BlockPos pos, PonderPalette color, int ticks) {
        scene.overlay().showOutline(color, pos, util.select().position(pos), ticks);
    }

    /** A box around a part of a station, in block coordinates relative to the station's block. */
    void mark(BlockPos pos, double x0, double y0, double z0, double x1, double y1, double z1, PonderPalette color, int ticks) {
        AABB box = new AABB(pos.getX() + x0, pos.getY() + y0, pos.getZ() + z0, pos.getX() + x1, pos.getY() + y1, pos.getZ() + z1);
        scene.overlay().chaseBoundingBoxOutline(color, box, box, ticks);
    }

    /** A box around a station part given in the station's own sixteenths (as {@link StationLayout} names its parts). */
    void markPart(@Nullable BlockPos pos, double x0, double y0, double z0, double x1, double y1, double z1, PonderPalette color, int ticks) {
        if (pos == null) return;
        Vec3 a = StationLayout.toWorld(pos, FACING, x0 / 16.0, y0 / 16.0, z0 / 16.0);
        Vec3 b = StationLayout.toWorld(pos, FACING, x1 / 16.0, y1 / 16.0, z1 / 16.0);
        AABB box = new AABB(a, b);
        scene.overlay().chaseBoundingBoxOutline(color, box, box, ticks);
    }

    /** A point on a station part, from the station's own coordinates. */
    Vec3 part(@Nullable BlockPos pos, Vec3 local) {
        return pos == null ? Vec3.ZERO : StationLayout.toWorld(pos, FACING, local);
    }

    InputElementBuilder input(Vec3 at, Pointing pointing, int ticks) {
        return scene.overlay().showControls(at, pointing, ticks);
    }

    void success(BlockPos pos) {
        scene.effects().indicateSuccess(pos);
    }

    Vec3 top(BlockPos pos) {
        return util.vector().topOf(pos);
    }

    Vec3 centre(BlockPos pos) {
        return util.vector().centerOf(pos);
    }

    Vec3 front(BlockPos pos) {
        return util.vector().blockSurface(pos, FACING);
    }

    /** Where a smith stands to work the station at {@code pos}: a step in front of it (north), facing it. */
    Vec3 stand(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.85);
    }

    // ------------------------------------------------------------------ stations (the tutorial's level only)

    <T extends BlockEntity> void at(@Nullable BlockPos pos, Class<T> type, Consumer<T> change) {
        if (pos != null) scene.world().modifyBlockEntity(pos, type, change);
    }

    /** Changes a station through its own save format (what its load reads), for state no public method sets. */
    void nbt(@Nullable BlockPos pos, Class<? extends BlockEntity> type, Consumer<CompoundTag> change) {
        if (pos != null) scene.world().modifyBlockEntityNBT(util.select().position(pos), type, change, true);
    }

    /** The forge's metal: molten iron (units), as its save keeps it, with the block showing a ready basin. */
    void molten(int units) {
        nbt(forge, SmithsForgeBlockEntity.class, tag -> {
            tag.putString("Family", TutorialExamples.IRON.toString());
            tag.putInt("Tint", 0xFF8A3D);
            tag.put("Deposits", new ListTag());
            tag.putInt("Molten", units);
        });
        if (forge != null) scene.world().modifyBlock(forge, s -> s.setValue(SmithsForgeBlock.READY, units > 0), false);
    }

    /** Ingots in the basin, not yet melted (deposits, as the forge keeps them). */
    void deposits(ItemStack stack, int unitsEach) {
        nbt(forge, SmithsForgeBlockEntity.class, tag -> {
            tag.putString("Family", TutorialExamples.IRON.toString());
            tag.putInt("Tint", 0xFF8A3D);
            ListTag list = tag.getList("Deposits", 10);
            CompoundTag d = new CompoundTag();
            d.put("Stack", saveStack(stack));
            d.putInt("Units", unitsEach);
            list.add(d);
            tag.put("Deposits", list);
        });
    }

    /** Fuel in the firebox: {@code burning} lit (the fire on) or only stored. */
    void fire(ItemStack fuel, boolean burning) {
        nbt(forge, SmithsForgeBlockEntity.class, tag -> {
            if (burning) {
                tag.put("Burning", saveStack(fuel.copyWithCount(1)));
                tag.putInt("BurnTicks", 1600);
                tag.putInt("BurnTotal", 1600);
                tag.putBoolean("Ignited", true);
                ItemStack rest = fuel.copyWithCount(Math.max(0, fuel.getCount() - 1));
                tag.put("Fuel", saveStack(rest));
            } else {
                tag.put("Fuel", saveStack(fuel));
                tag.putBoolean("Ignited", false);
                tag.putInt("BurnTicks", 0);
            }
        });
        lit(burning);
    }

    void lava(int ticks) {
        nbt(forge, SmithsForgeBlockEntity.class, tag -> tag.putInt("Lava", ticks));
        lit(ticks > 0);
    }

    void lit(boolean on) {
        if (forge != null) scene.world().modifyBlock(forge, s -> s.setValue(SmithsForgeBlock.LIT, on), false);
    }

    static net.minecraft.nbt.Tag saveStack(ItemStack stack) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        net.minecraft.core.HolderLookup.Provider registries = level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY;
        return stack.saveOptional(registries);
    }

    void commit(ForgeJob job) {
        at(forge, SmithsForgeBlockEntity.class, f -> f.beginJob(job));
    }

    void pump() {
        at(forge, SmithsForgeBlockEntity.class, SmithsForgeBlockEntity::pump);
    }

    void turnBillet(int position) {
        at(forge, SmithsForgeBlockEntity.class, f -> f.turnBillet(position));
    }

    void onAnvil(@Nullable WorkpieceData piece) {
        at(anvil, SmithsAnvilBlockEntity.class, a -> a.setWorkpiece(piece));
    }

    /** The piece on the anvil as the rules left it, keeping its heat clock (as a blow or a turn does). */
    void reworked(WorkpieceData piece) {
        at(anvil, SmithsAnvilBlockEntity.class, a -> {
            WorkpieceData current = a.workpiece();
            if (current == null) {
                a.setWorkpiece(piece);
                return;
            }
            var p = piece.process().copy();
            p.heat = current.process().heat.clone();
            p.heatTick = current.process().heatTick;
            a.replaceWorkpiece(piece.withProcess(p));
        });
    }

    /**
     * One blow at scene time on the piece on the anvil, with the anvil's real heat at that part, exactly as the anvil's
     * action applies it; the outcome is checked against the one the scene shows.
     */
    void strike(int op, ShapingRules.Strength strength, ShapingRules.Outcome expected) {
        at(anvil, SmithsAnvilBlockEntity.class, a -> {
            WorkpieceData piece = a.workpiece();
            if (piece == null || op < 0 || op >= piece.process().profile.operations().size()) {
                TutorialExamples.refused("blow " + op + " with no piece to work in " + lesson.id());
                return;
            }
            int heat = a.currentHeat()[piece.process().profile.operations().get(op).zone()];
            var next = piece.process().copy();
            ShapingRules.StrikeResult result = ShapingRules.strike(next, op, strength, heat);
            if (result.outcome() != expected) {
                TutorialExamples.refused("blow " + op + " in " + lesson.id() + " gave " + result.outcome() + " at heat " + heat + ", the scene shows " + expected);
            }
            if (result.outcome().changed()) a.replaceWorkpiece(piece.withProcess(next));
        });
    }

    /** The piece on the anvil turned over (the anvil's flip). */
    void turnPiece() {
        at(anvil, SmithsAnvilBlockEntity.class, a -> {
            WorkpieceData piece = a.workpiece();
            if (piece != null) a.replaceWorkpiece(TutorialExamples.flipped(piece));
        });
    }

    /** One component fitted on the anvil; the last one finishes the piece onto the anvil's output, as the anvil does. */
    void fit(int socket) {
        fit(socket, null);
    }

    /**
     * One component fitted; the last one finishes the piece onto the anvil's output, as the anvil does, as {@code result}
     * (null: the piece's own item). With nothing to make, the finished piece leaves the anvil and nothing is set out.
     */
    void fit(int socket, @Nullable ItemStack result) {
        at(anvil, SmithsAnvilBlockEntity.class, a -> {
            WorkpieceData piece = a.workpiece();
            if (piece == null || !piece.stage().quenched()) {
                TutorialExamples.refused("fitting socket " + socket + " with no quenched piece in " + lesson.id());
                return;
            }
            WorkpieceData next = TutorialExamples.fitted(piece, socket);
            if (next.process().needsFitting()) {
                a.replaceWorkpiece(next);
            } else {
                a.takeWorkpiece();
                ItemStack out = TutorialExamples.finished(next, result != null ? result : next.target());
                if (!out.isEmpty()) a.setOutput(out, next.process().profile.visual(), next.process().flipped);
            }
        });
    }

    /** A cooled piece with nothing to fit set out on the anvil as the finished item. */
    void finishOnAnvil(WorkpieceData cooled) {
        at(anvil, SmithsAnvilBlockEntity.class, a -> {
            a.takeWorkpiece();
            a.setOutput(TutorialExamples.finished(cooled), cooled.process().profile.visual(), cooled.process().flipped);
        });
    }

    void collect() {
        at(anvil, SmithsAnvilBlockEntity.class, SmithsAnvilBlockEntity::takeOutput);
    }

    /**
     * The smith shapes the piece on the anvil at scene time, by the rules, until every part is done ({@link ShapingRun}).
     * The run lasts as long as the plan for {@code predicted} (the piece as it is expected to arrive) plus a few beats;
     * blocking, the scene waits for it. Returns its length in ticks.
     */
    int work(Actor smith, WorkpieceData predicted, int interval, boolean blocking) {
        int beats = TutorialExamples.plan(predicted, interval, 200).size();
        int ticks = (beats + 3) * interval;
        if (anvil != null) scene.addInstruction(new ShapingRun(blocking, ticks, smith.link, anvil, interval, lesson.id()));
        return ticks;
    }

    // ------------------------------------------------------------------ the piece in the smith's tongs (scene time)

    /**
     * The piece the smith carries, as the stations hand it over at scene time (drawn from the tray, taken from the anvil,
     * lifted out of the water); every replay runs the same hand-offs in the same order, so it is the same piece each time.
     */
    private final WorkpieceData[] carried = new WorkpieceData[1];

    private void handOver(Actor smith, ItemStack main, java.util.function.Function<net.createmod.ponder.foundation.PonderScene, WorkpieceData> step) {
        ItemStack hand = main.copy();
        scene.addInstruction(s -> {
            carried[0] = step.apply(s);
            TutorialActorElement actor = s.resolve(smith.link);
            if (actor != null) actor.hold(hand, carried[0] != null ? tongs(carried[0]) : tongs());
        });
    }

    @Nullable
    private <T extends BlockEntity> T station(net.createmod.ponder.foundation.PonderScene s, @Nullable BlockPos pos, Class<T> type) {
        if (pos == null) return null;
        BlockEntity be = s.getWorld().getBlockEntity(pos);
        return type.isInstance(be) ? type.cast(be) : null;
    }

    /** Draws the billet from the tray into the smith's tongs (the forge's own draw). */
    void drawToTongs(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsForgeBlockEntity f = station(s, forge, SmithsForgeBlockEntity.class);
            WorkpieceData piece = f != null ? f.drawJob() : null;
            if (piece == null) TutorialExamples.refused("nothing to draw in " + lesson.id());
            return piece;
        });
    }

    /** Sets the carried piece on the anvil (the anvil's own placement, its heat clock starting there). */
    void placeOnAnvil(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsAnvilBlockEntity a = station(s, anvil, SmithsAnvilBlockEntity.class);
            if (a != null && carried[0] != null) a.setWorkpiece(carried[0]);
            return null;
        });
    }

    void takeFromAnvil(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsAnvilBlockEntity a = station(s, anvil, SmithsAnvilBlockEntity.class);
            WorkpieceData piece = a != null ? a.workpiece() : null;
            if (piece != null) {
                // Taken into tongs, its heat is written as of now and travels with it.
                var p = piece.process().copy();
                p.bake(a.clock(), com.otectus.immersivesmithing.work.ProcessState.ITEM_HELD);
                piece = piece.withProcess(p);
                a.setWorkpiece(null);
            }
            return piece;
        });
    }

    void placeOnRest(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsForgeBlockEntity f = station(s, forge, SmithsForgeBlockEntity.class);
            if (f != null && carried[0] != null) f.placeOnRest(carried[0]);
            return null;
        });
    }

    void takeFromRest(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsForgeBlockEntity f = station(s, forge, SmithsForgeBlockEntity.class);
            return f != null ? f.takeFromRest() : null;
        });
    }

    /** Lowers the carried piece into the trough (the trough's own lowering: its water is used once it goes under). */
    void lowerCarried(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsTroughBlockEntity t = station(s, trough, SmithsTroughBlockEntity.class);
            if (t != null && carried[0] != null && !t.lower(carried[0], TutorialExamples.SMITH)) {
                TutorialExamples.refused("the trough refused the piece in " + lesson.id());
            }
            return null;
        });
    }

    /**
     * Lifts the piece out, as the trough's lift decides: before the waterline or before the hiss settles it comes out as
     * it is; a finished quench comes out cooled, its forge score set once.
     */
    void liftToTongs(Actor smith, ItemStack main) {
        handOver(smith, main, s -> {
            SmithsTroughBlockEntity t = station(s, trough, SmithsTroughBlockEntity.class);
            if (t == null) return null;
            boolean wasImmersed = t.immersed();
            int duration = t.quenchDuration();
            WorkpieceData piece = t.lift();
            if (piece == null) return null;
            if (!wasImmersed || !com.otectus.immersivesmithing.work.QuenchRules.done(piece.process(), duration)) return piece;
            return TutorialExamples.cooledFrom(piece, duration);
        });
    }

    /** The piece crosses the waterline (the trough's own transition), once its lowering has reached the water. */
    void immerse() {
        at(trough, SmithsTroughBlockEntity.class, SmithsTroughBlockEntity::enterWater);
    }

    /** The smith starts with this piece in the tongs. */
    void carry(Actor smith, ItemStack main, WorkpieceData piece) {
        handOver(smith, main, s -> piece);
    }

    /** The finished piece taken off the anvil into the smith's main hand (the anvil's own collect). */
    void collectToHand(Actor smith) {
        scene.addInstruction(s -> {
            SmithsAnvilBlockEntity a = station(s, anvil, SmithsAnvilBlockEntity.class);
            ItemStack out = a != null ? a.takeOutput() : ItemStack.EMPTY;
            if (out.isEmpty()) TutorialExamples.refused("nothing to collect in " + lesson.id());
            TutorialActorElement actor = s.resolve(smith.link);
            if (actor != null) actor.hold(out, tongs());
        });
    }

    /** A cooled piece with nothing to fit is finished as it leaves the water: the smith holds the finished item. */
    void finishFromTongs(Actor smith) {
        finishFromTongs(smith, null);
    }

    /** As {@link #finishFromTongs(Actor)}, the finished item being {@code result} (null: the piece's own item). */
    void finishFromTongs(Actor smith, @Nullable ItemStack result) {
        scene.addInstruction(s -> {
            WorkpieceData piece = carried[0];
            if (piece == null || !piece.stage().quenched() || piece.process().needsFitting()) {
                TutorialExamples.refused("no finished piece in the tongs in " + lesson.id());
                return;
            }
            carried[0] = null;
            TutorialActorElement actor = s.resolve(smith.link);
            if (actor != null) actor.hold(TutorialExamples.finished(piece, result != null ? result : piece.target()), tongs());
        });
    }

    /** The carried piece now, for a step that needs it at program time (null until a hand-off ran). */
    @Nullable
    WorkpieceData carried() {
        return carried[0];
    }

    /** A few sparks off the work (the tutorial's own particles). */
    void sparks(@Nullable BlockPos pos) {
        if (pos == null) return;
        scene.effects().emitParticles(util.vector().topOf(pos).add(0, 0.05, 0),
                scene.effects().simpleParticleEmitter(com.otectus.immersivesmithing.registry.ModParticles.SPARK.get(), new Vec3(0, 0.08, 0)), 4F, 1);
    }

    void water(int buckets) {
        at(trough, SmithsTroughBlockEntity.class, t -> {
            for (int i = 0; i < buckets; i++) if (t.canAcceptBucket()) t.addBucket();
        });
    }

    void atWheel(ItemStack piece) {
        at(grindstone, SmithsGrindstoneBlockEntity.class, g -> g.setPiece(piece));
    }

    /** An edge held to the wheel (the wheel speeds up) or lifted off. */
    void contact(boolean on) {
        nbt(grindstone, SmithsGrindstoneBlockEntity.class, tag -> {
            if (on) tag.putUUID("Contact", TutorialExamples.SMITH);
            else tag.remove("Contact");
            tag.putInt("ContactTicks", 0);
        });
    }

    // ------------------------------------------------------------------ the demonstrating smith

    static ItemStack tongs() {
        return new ItemStack(ModItems.tongs(SmithingTier.IRON));
    }

    static ItemStack tongs(WorkpieceData piece) {
        ItemStack stack = tongs();
        WorkpieceCodec.setHeld(stack, piece);
        return stack;
    }

    static ItemStack hammer() {
        return new ItemStack(ModItems.hammer(SmithingTier.IRON));
    }

    /** The smith, faded in standing at {@code pos} facing the stations. */
    Actor actor(Vec3 pos, ItemStack main, ItemStack off) {
        TutorialActorElement element = new TutorialActorElement(pos, FACING.getOpposite().toYRot(), main, off);
        ActorInstruction instruction = new ActorInstruction(12, Direction.DOWN, element);
        scene.addInstruction(instruction);
        Actor actor = new Actor(instruction.createLink(scene.getScene()));
        scene.idle(12);
        return actor;
    }

    /** Scene instructions for the smith; each runs at its moment in the scene. */
    final class Actor {
        final ElementLink<TutorialActorElement> link;

        private Actor(ElementLink<TutorialActorElement> link) {
            this.link = link;
        }

        void play(SmithClip clip, InteractionHand hand) {
            scene.addInstruction(s -> s.resolve(link).play(clip, hand, s.getCurrentTime()));
        }

        void play(SmithClip clip) {
            play(clip, InteractionHand.MAIN_HAND);
        }

        /** Plays a clip and waits for it to finish. */
        void act(SmithClip clip, InteractionHand hand) {
            play(clip, hand);
            scene.idle(clip.length + 2);
        }

        void act(SmithClip clip) {
            act(clip, InteractionHand.MAIN_HAND);
        }

        void ready(@Nullable SmithClip clip) {
            scene.addInstruction(s -> s.resolve(link).idle(clip, InteractionHand.MAIN_HAND));
        }

        void walk(Vec3 to, int ticks) {
            scene.addInstruction(s -> s.resolve(link).walk(to, s.getCurrentTime(), ticks));
            scene.idle(ticks);
        }

        /** Walks to the working spot of a station. */
        void goTo(BlockPos station, int ticks) {
            walk(stand(station), ticks);
        }

        void face(float yaw) {
            scene.addInstruction(s -> s.resolve(link).face(yaw));
        }

        void hold(ItemStack main, ItemStack off) {
            ItemStack m = main.copy(), o = off.copy();
            scene.addInstruction(s -> s.resolve(link).hold(m, o));
        }

        void hold(ItemStack main) {
            hold(main, ItemStack.EMPTY);
        }
    }
}
