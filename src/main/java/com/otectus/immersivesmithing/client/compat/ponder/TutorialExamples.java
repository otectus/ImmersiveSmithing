package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.guide.BundledReference;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.work.ForgeJob;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessResolver;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.QuenchRules;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.ThermalProfile;
import com.otectus.immersivesmithing.work.ThermalRules;
import com.otectus.immersivesmithing.work.WorkQuality;
import com.otectus.immersivesmithing.work.WorkStage;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The tutorials' example pieces. They come from the mod's own bundled data (a scene labels them "Example": a pack can
 * change recipes, profiles and heat bands), and they change only through the same pure rules the server uses
 * ({@link ShapingRules}, {@link QuenchRules}, {@link WorkQuality}), never through a second, approximate simulation. A beat
 * the rules refuse is logged and counted ({@link #invalidBeats()}; the client pack test fails on any), so a scene never
 * shows a state its demonstrated actions could not produce.
 */
final class TutorialExamples {
    /** The demonstrating smith: a fixed identity that no real player has. */
    static final UUID SMITH = UUID.nameUUIDFromBytes("immersive_smithing:tutorial_smith".getBytes(StandardCharsets.UTF_8));
    static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("minecraft", "iron");
    /** A comfortable working heat for examples (inside every bundled ideal band). */
    static final int IDEAL = 6600;
    private static final AtomicInteger INVALID = new AtomicInteger();

    /** One example: a bundled recipe where the mod ships one for the profile, else the profile's own shape. */
    record Example(String name, ItemStack target, ResourceLocation recipe, ResourceLocation family, ResourceLocation pattern, int units,
                   List<ItemStack> components, ProcessProfile profile, ThermalProfile thermal, boolean shippedRecipe) {

        /** A committed billet, as the forge's commit builds one, with its three zones at {@code heat}. */
        ForgeJob job(int heat) {
            ForgeJob job = new ForgeJob();
            job.id = UUID.nameUUIDFromBytes(("tutorial:" + name).getBytes(StandardCharsets.UTF_8));
            job.owner = SMITH;
            job.lastTouch = 0;
            job.recipeId = recipe;
            job.family = family;
            job.anvilPattern = pattern;
            job.units = units;
            job.recoverable = units;
            job.target = target.copy();
            job.escrow = components.stream().map(ItemStack::copy).toList();
            job.sockets = sockets();
            job.profile = profile;
            job.thermal = thermal;
            job.workScale = ProcessResolver.workScale(units);
            job.heat = new int[]{heat, heat, heat};
            return job;
        }

        /** The workpiece drawn from {@link #job} at an even {@code heat}. */
        WorkpieceData forged(int heat) {
            return job(heat).draw();
        }

        /** One socket per component, named as the profile names its components (the forge's own rule). */
        List<ProcessState.Socket> sockets() {
            List<ProcessState.Socket> out = new ArrayList<>();
            for (int i = 0; i < components.size(); i++) {
                String name = i < profile.sockets().size() ? profile.sockets().get(i) : "component";
                out.add(new ProcessState.Socket(name, List.of(components.get(i).copy()), false));
            }
            return out;
        }
    }

    private record Source(String recipe, String pattern, Item[] parts) {}

    /** Per profile: the shipped recipe it is shown with, or (for profiles with no vanilla item) a pattern and components. */
    private static final Map<String, Source> ATLAS = Map.ofEntries(
            Map.entry("straight_blade", new Source("smithing/iron_sword", "sword", new Item[0])),
            Map.entry("short_blade", new Source(null, "dagger", new Item[]{Items.STICK})),
            Map.entry("curved_blade", new Source(null, "saber", new Item[]{Items.STICK, Items.IRON_NUGGET})),
            Map.entry("curved_thrown", new Source(null, "boomerang", new Item[]{Items.LEATHER})),
            Map.entry("polearm_head", new Source(null, "spear", new Item[]{Items.STICK})),
            Map.entry("chopping_head", new Source("smithing/iron_axe", "axe", new Item[0])),
            Map.entry("pick_head", new Source("smithing/iron_pickaxe", "pickaxe", new Item[0])),
            Map.entry("hammer_head", new Source(null, "warhammer", new Item[]{Items.STICK, Items.LEATHER})),
            Map.entry("digging_plate", new Source("smithing/iron_shovel", "shovel", new Item[0])),
            Map.entry("armor_plate", new Source("smithing/iron_chestplate", "chestplate", new Item[0])),
            Map.entry("shield_hardware", new Source(null, "shield", new Item[]{Items.OAK_PLANKS, Items.LEATHER})),
            Map.entry("ranged_hardware", new Source(null, "heavy_crossbow", new Item[]{Items.STRING, Items.LEATHER, Items.OAK_PLANKS})),
            Map.entry("katar_blade", new Source(null, "katar", new Item[]{Items.STICK, Items.STICK})),
            Map.entry("beaked_head", new Source(null, "crowbill", new Item[]{Items.STICK, Items.STICK})),
            Map.entry("generic", new Source("smithing/shears", "generic_tool", new Item[0])));

    /** The example of a bundled profile, or null when the profile is not bundled (or could not be read). */
    static Example atlas(String profilePath) {
        ProcessProfile profile = BundledReference.profile(profilePath);
        Source source = ATLAS.get(profilePath);
        if (profile == null || source == null) return null;
        ThermalProfile thermal = thermal(profile);
        if (source.recipe() != null) {
            BundledReference.BundledRecipe recipe = BundledReference.recipe(source.recipe());
            if (recipe != null) {
                return new Example(profilePath, recipe.result().copy(), ImmersiveSmithing.id(source.recipe()), recipe.material(), recipe.anvilPattern(),
                        recipe.units(), recipe.auxiliary(), profile, thermal, true);
            }
        }
        List<ItemStack> parts = new ArrayList<>();
        for (Item item : source.parts()) parts.add(new ItemStack(item));
        // No vanilla item uses this profile: the piece shows the profile's own geometry (an empty target), never a sword's.
        return new Example(profilePath, ItemStack.EMPTY, ImmersiveSmithing.id("example/" + profilePath), IRON,
                ImmersiveSmithing.id(source.pattern()), 18, List.copyOf(parts), profile, thermal, false);
    }

    static Example ironSword() {
        return atlas("straight_blade");
    }

    /** Iron's bundled heat bands, else the profile's own, else the defaults. */
    static ThermalProfile thermal(ProcessProfile profile) {
        ThermalProfile iron = BundledReference.thermal("iron");
        if (iron != null) return iron;
        return profile.heat() != null ? profile.heat() : ThermalProfile.DEFAULT;
    }

    // ------------------------------------------------------------------ rule-checked beats

    /** One blow on a copy of the piece, as the anvil applies it; checked against the outcome the scene says it shows. */
    static WorkpieceData strike(WorkpieceData piece, int op, ShapingRules.Strength strength, int heat, ShapingRules.Outcome expected) {
        ProcessState next = piece.process().copy();
        ShapingRules.StrikeResult result = ShapingRules.strike(next, op, strength, heat);
        check(result.outcome() == expected, "blow " + op + " on " + piece.process().profile.id() + " gave " + result.outcome() + ", the scene shows " + expected);
        return result.outcome().changed() ? piece.withProcess(next) : piece;
    }

    /** Turned over, as the anvil's flip does. */
    static WorkpieceData flipped(WorkpieceData piece) {
        ProcessState next = piece.process().copy();
        next.flipped = !next.flipped;
        next.revision++;
        return piece.withProcess(next);
    }

    /**
     * The blows that finish every part in a valid order (prerequisites first, turned over when a part is on the other
     * face), each one checked; {@code beats} receives every intermediate piece with the operation struck (or -1 for a turn).
     */
    static WorkpieceData shapeAll(WorkpieceData piece, int heat, java.util.function.BiConsumer<WorkpieceData, Integer> beats) {
        WorkpieceData current = piece;
        for (int guard = 0; guard < 400 && !current.process().allComplete(); guard++) {
            ProcessState p = current.process();
            int op = ShapingRules.nextOperation(p);
            if (op < 0) {
                check(false, "no next operation on an unfinished " + p.profile.id());
                break;
            }
            if (!p.profile.operations().get(op).face().matches(p.flipped)) {
                current = flipped(current);
                beats.accept(current, -1);
                continue;
            }
            current = strike(current, op, ShapingRules.Strength.NORMAL, heat, ShapingRules.Outcome.ACCEPTED);
            beats.accept(current, op);
        }
        check(current.process().allComplete(), "shaping did not finish " + piece.process().profile.id());
        return current;
    }

    /** One planned beat of shaping: a blow on an operation (and the outcome the rules give it), or a turn. */
    record Beat(int op, boolean turn, int at) {}

    /**
     * Blows (and turns) that finish every part in a valid order, one every {@code interval} ticks after the piece is set
     * on the anvil, each meeting the heat the anvil will show then (air cooling since placement, as the anvil computes
     * it). Stops early, unfinished, if the piece would be too cold: the scene reheats there.
     */
    static java.util.List<Beat> plan(WorkpieceData placed, int interval, int maxBeats) {
        java.util.List<Beat> beats = new ArrayList<>();
        ProcessState p = placed.process().copy();
        int[] start = p.heat.clone();
        int t = 0;
        while (beats.size() < maxBeats && !p.allComplete()) {
            t += interval;
            int op = ShapingRules.nextOperation(p);
            if (op < 0) break;
            if (!p.profile.operations().get(op).face().matches(p.flipped)) {
                p.flipped = !p.flipped;
                beats.add(new Beat(-1, true, t));
                continue;
            }
            int zone = p.profile.operations().get(op).zone();
            int heat = ThermalRules.cool(start[Math.min(zone, start.length - 1)], t, p.thermal, 1.0);
            ShapingRules.StrikeResult result = ShapingRules.strike(p, op, ShapingRules.Strength.NORMAL, heat);
            if (result.outcome() != ShapingRules.Outcome.ACCEPTED) break;
            beats.add(new Beat(op, false, t));
        }
        return beats;
    }

    /** Records a beat the rules refused at scene time (the scene's prediction and the rules disagree). */
    static void refused(String what) {
        check(false, what);
    }

    /** A finished quench, lifted: the forge score finalised once and the piece cooled, as the trough's lift does it. */
    static WorkpieceData cooled(WorkpieceData shaped) {
        ProcessState next = shaped.process().copy();
        int duration = QuenchRules.duration(next, 1.0);
        next.quenchTicks = QuenchRules.maxTicks(duration);
        for (int z = 0; z < next.heat.length; z++) next.heat[z] = ThermalRules.quenchCool(next.heat[z], next.quenchTicks, duration);
        check(QuenchRules.done(next, duration), "the example quench of " + next.profile.id() + " is not done");
        next.quenchControl = QuenchRules.control(next, duration);
        int forge = WorkQuality.forgeScore(next, shaped.forgeScore(), com.otectus.immersivesmithing.config.ServerConfig.WORK_HEAT_WEIGHT.getDefault());
        int anvil = shaped.anvilScore() >= 0 ? shaped.anvilScore() : WorkQuality.anvilScore(next, shaped.anvilScore());
        next.stage = WorkStage.COOLED;
        next.revision++;
        return shaped.withScores(forge, anvil, shaped.faulty() || next.burnt, next);
    }

    /** A quench lifted from the trough when done: its control, the forge score set once, the piece cooled (the trough's lift). */
    static WorkpieceData cooledFrom(WorkpieceData lifted, int duration) {
        ProcessState next = lifted.process().copy();
        next.quenchControl = QuenchRules.control(next, duration);
        int forge = WorkQuality.forgeScore(next, lifted.forgeScore(), com.otectus.immersivesmithing.config.ServerConfig.WORK_HEAT_WEIGHT.getDefault());
        int anvil = lifted.anvilScore() >= 0 ? lifted.anvilScore() : WorkQuality.anvilScore(next, lifted.anvilScore());
        next.stage = WorkStage.COOLED;
        next.revision++;
        return lifted.withScores(forge, anvil, lifted.faulty() || next.burnt, next);
    }

    /** The piece reheated (on the forge's rest) to an even {@code heat}, its work untouched. */
    static WorkpieceData reheated(WorkpieceData piece, int heat) {
        ProcessState next = piece.process().copy();
        java.util.Arrays.fill(next.heat, heat);
        next.heatTick = ProcessState.ITEM_HELD;
        return piece.withProcess(next);
    }

    /** One component fitted, as the anvil's fit does. */
    static WorkpieceData fitted(WorkpieceData cooled, int socket) {
        ProcessState next = cooled.process().copy();
        check(socket >= 0 && socket < next.sockets.size() && !next.sockets.get(socket).attached(), "socket " + socket + " cannot be fitted");
        ProcessState.Socket s = next.sockets.get(socket);
        next.sockets.set(socket, new ProcessState.Socket(s.name(), s.stacks(), true));
        next.stage = WorkStage.FITTING;
        next.revision++;
        return cooled.withProcess(next);
    }

    /** The finished item with its two scores, as the completion writes them (for display only). */
    static ItemStack finished(WorkpieceData piece) {
        return finished(piece, piece.target());
    }

    /** {@code as} with the piece's two scores (empty stays empty: a process no item is made with finishes nothing). */
    static ItemStack finished(WorkpieceData piece, ItemStack as) {
        ItemStack stack = as.isEmpty() ? ItemStack.EMPTY : as.copyWithCount(1);
        if (!stack.isEmpty()) new QualityData(Math.max(0, piece.forgeScore()), Math.max(0, piece.anvilScore()), piece.faulty()).apply(stack);
        return stack;
    }

    /**
     * An item this server makes with the process, as the forge would resolve its recipes (the synchronised reference), the
     * first by registry name so the choice is stable; empty when none does or the reference has not arrived.
     */
    static ItemStack madeThisWay(ResourceLocation profile) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || !com.otectus.immersivesmithing.client.guide.KnowledgeView.available()) return ItemStack.EMPTY;
        Item best = null;
        String bestName = null;
        for (var holder : mc.level.getRecipeManager().getAllRecipesFor(com.otectus.immersivesmithing.registry.ModRecipeTypes.SMITHING.get())) {
            var recipe = holder.value();
            ProcessProfile resolved = com.otectus.immersivesmithing.client.guide.KnowledgeView.resolve(recipe);
            if (resolved == null || !resolved.id().equals(profile)) continue;
            Item item = recipe.resultItem();
            ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            String name = key == null ? "" : key.toString();
            if (bestName == null || name.compareTo(bestName) < 0) {
                best = item;
                bestName = name;
            }
        }
        return best == null ? ItemStack.EMPTY : new ItemStack(best);
    }

    private static void check(boolean ok, String what) {
        if (ok) return;
        INVALID.incrementAndGet();
        ImmersiveSmithing.LOGGER.error("Tutorial example not valid under the rules: {}", what);
    }

    /** Beats the rules refused since the game started (the client pack test requires none). */
    static int invalidBeats() {
        return INVALID.get();
    }

    private TutorialExamples() {}
}
