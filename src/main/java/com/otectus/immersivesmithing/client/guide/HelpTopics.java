package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where help goes: the Smithing Guide page (entry and anchor) and the demonstration for what the player is doing. A
 * refusal still on screen comes first (the page that explains it), then the part selected or aimed at, then the station.
 * At the anvil, a piece being shaped opens its own process in the Process Atlas (a datapack's process: the Atlas's list of
 * every process, with it selected). Every topic names a page anchor that
 * tools/generate_guide.py checks against the book, and every failure message the server sends has a topic (the same
 * check lists any that do not).
 */
public final class HelpTopics {
    /** A page of the guide and the lesson that shows it. */
    public record Topic(ResourceLocation entry, @Nullable String anchor, @Nullable Lessons lesson) {
        public int page() {
            return GuideAnchors.page(entry, anchor);
        }
    }

    private static Topic topic(String entry, @Nullable String anchor, @Nullable Lessons lesson) {
        return new Topic(ImmersiveSmithing.id(entry), anchor, lesson);
    }

    public static final Topic WORK_VIEWS = topic("help/work_views", "help", Lessons.WORK_VIEWS_AND_CONTROLS);
    public static final Topic PATTERN_BOOK = topic("forge/pattern_book", "find", Lessons.PLAN_COMMIT_CANCEL);
    public static final Topic CASTING = topic("forge/casting", "cast", Lessons.RECYCLE_AND_CAST);
    public static final Topic MAKERS_MARK = topic("finished/makers_mark", "engrave", Lessons.QUALITY_AND_MARK);

    private static final Topic FORGE = topic("forge/smiths_forge", "parts", Lessons.FORGE_TARGETS);
    private static final Topic FORGE_LOAD = topic("forge/smiths_forge", "load", Lessons.FORGE_TARGETS);
    private static final Topic FORGE_BREAKING = topic("forge/smiths_forge", "breaking", Lessons.RECYCLE_AND_CAST);
    private static final Topic FUEL = topic("forge/fuels_and_ignition", "fuel", Lessons.FUEL_AND_IGNITION);
    private static final Topic LAVA = topic("forge/fuels_and_ignition", "lava", Lessons.FUEL_AND_IGNITION);
    private static final Topic FUEL_RECOVER = topic("forge/fuels_and_ignition", "recover", Lessons.FUEL_AND_IGNITION);
    private static final Topic COMMIT = topic("forge/pattern_book", "commit", Lessons.PLAN_COMMIT_CANCEL);
    private static final Topic PLAN = topic("forge/pattern_book", "plan", Lessons.PLAN_COMMIT_CANCEL);
    private static final Topic AIR = topic("forge/heating_the_billet", "air", Lessons.EVEN_HEAT);
    private static final Topic EVEN_HEAT = topic("forge/heating_the_billet", "even", Lessons.EVEN_HEAT);
    private static final Topic HEAT_BANDS = topic("forge/heating_the_billet", "bands", Lessons.OVERHEAT_AND_SCALE);
    private static final Topic TONGS = topic("first_workshop/smithing_tongs", "carry", Lessons.DRAW_AND_TRANSPORT);
    private static final Topic DROPPED = topic("first_workshop/smithing_tongs", "dropped", Lessons.INTERRUPTED_WORK);
    private static final Topic ANVIL = topic("anvil/smiths_anvil", "place", Lessons.ANVIL_BASICS);
    private static final Topic MARKS = topic("anvil/shaping", "marks", Lessons.ANVIL_BASICS);
    private static final Topic REHEAT = topic("anvil/shaping", "heat", Lessons.TURN_AND_REHEAT);
    private static final Topic BLOWS = topic("anvil/shaping", "blows", Lessons.MARKS_AND_RECOVERY);
    private static final Topic FLIP = topic("anvil/shaping", "flip", Lessons.TURN_AND_REHEAT);
    private static final Topic ORDER = topic("anvil/shaping", "order", Lessons.ANVIL_BASICS);
    private static final Topic TROUGH_FILL = topic("anvil/smiths_trough", "fill", Lessons.QUENCH);
    private static final Topic QUENCH = topic("anvil/smiths_trough", "quench", Lessons.QUENCH);
    private static final Topic QUENCH_INTERRUPTED = topic("anvil/smiths_trough", "interrupt", Lessons.QUENCH_INTERRUPTIONS);
    private static final Topic AFTER_QUENCH = topic("anvil/fitting", "after", Lessons.FITTING);
    private static final Topic FIT = topic("anvil/fitting", "fit", Lessons.FITTING);
    private static final Topic GRINDSTONE = topic("finished/smiths_grindstone", "rest", Lessons.GRINDSTONE);
    private static final Topic WHEEL = topic("finished/smiths_grindstone", "wheel", Lessons.GRINDSTONE);
    private static final Topic GRINDSTONE_TAKE = topic("finished/smiths_grindstone", "take", Lessons.GRINDSTONE);
    private static final Topic FAULTY = topic("finished/faulty_equipment", "recover", Lessons.RECYCLE_AND_CAST);
    private static final Topic FAMILY = topic("materials/material_families", "family", Lessons.MATERIALS_AND_UNITS);
    private static final Topic RECIPES = topic("help/troubleshooting", "recipe", Lessons.RECIPE_ROUTES);
    private static final Topic NOTHING_TO_COMMIT = topic("help/troubleshooting", "commit", Lessons.PLAN_COMMIT_CANCEL);
    private static final Topic DIMMED = topic("help/troubleshooting", "dimmed", Lessons.PLAN_COMMIT_CANCEL);
    private static final Topic BUSY = topic("help/troubleshooting", "busy", Lessons.SHARED_WORKSHOP);
    private static final Topic TOO_FAR = topic("help/work_views", "views", Lessons.WORK_VIEWS_AND_CONTROLS);
    private static final Topic BROWSER = topic("atlas/overview", "browser", Lessons.ANVIL_BASICS);

    /** Failure messages (the key after {@code message.immersive_smithing.}, or a whole screen key) and their page. */
    private static final Map<String, Topic> FAILURES = new LinkedHashMap<>();

    static {
        failure(BUSY, "station_in_use", "station_protected", "job_owned", "job_in_progress", "job_unreadable");
        failure(TOO_FAR, "too_far", "no_work_view", "no_room_for_view", "camera_unavailable", "station_changed");
        failure(TONGS, "tongs_needed", "empty_tongs_needed", "tongs_holding_for_book", "stacked_tongs");
        failure(DROPPED, "workpiece_unreadable", "inventory_full_unload");
        failure(FORGE_LOAD, "forge_empty", "fuel_goes_below", "metal_goes_above", "anvil_needs_forge");
        failure(FORGE_BREAKING, "empty_forge_before_breaking");
        failure(FUEL, "not_fuel");
        failure(LAVA, "no_lava_to_take");
        failure(FUEL_RECOVER, "cannot_extract_while_heating", "cannot_extract_burning_fuel");
        failure(FAMILY, "not_metal", "plan_wrong_metal", "external_workflow_metal", "smelt_raw_ore_first");
        failure(DIMMED, "not_enough_metal_now", "missing_auxiliary_now", "screen.immersive_smithing.forge.needs_component",
                "screen.immersive_smithing.forge.needs_more");
        failure(NOTHING_TO_COMMIT, "no_billet");
        failure(HEAT_BANDS, "billet_not_ready");
        failure(REHEAT, "nothing_to_reheat", "too_cold_reheat", "rest_occupied", "rest_occupied_item", "rest_empty", "nothing_to_place");
        failure(MARKS, "hammer_needed", "hammer_first", "work_first");
        failure(ANVIL, "anvil_empty", "anvil_occupied");
        failure(BLOWS, "overworked");
        failure(FLIP, "flip_to_reach");
        failure(QUENCH, "nothing_to_quench", "use_tongs_to_quench", "trough_only_workpieces", "trough_busy", "reheat_before_quench");
        failure(TROUGH_FILL, "trough_not_enough_water", "trough_full", "trough_empty");
        failure(AFTER_QUENCH, "already_quenched", "finish_quench_first");
        failure(FIT, "inventory_full_collect");
        failure(WHEEL, "grindstone_no_xp", "grindstone_maxed");
        failure(GRINDSTONE, "grindstone_help", "grindstone_occupied", "grindstone_disabled");
        failure(FAULTY, "grindstone_faulty");
        failure(MAKERS_MARK, "sign_piece_changed", "sign_not_yours", "sign_faulty", "sign_already");
        failure(RECIPES, "result_unavailable", "too_many_components");
    }

    private static void failure(Topic topic, String... keys) {
        for (String key : keys) FAILURES.put(key, topic);
    }

    /** The page for a failure message's translation key, or null for a message that is not a smithing refusal. */
    @Nullable
    public static Topic forFailure(@Nullable String translationKey) {
        if (translationKey == null) return null;
        String prefix = "message." + ImmersiveSmithing.MOD_ID + ".";
        return FAILURES.get(translationKey.startsWith(prefix) ? translationKey.substring(prefix.length()) : translationKey);
    }

    /**
     * Help at a station: the refusal still on screen, else the part in question, else the station. {@code be} is the
     * station's block entity (for the piece on the anvil), {@code part} the part selected or aimed at.
     */
    public static Topic forStation(WorkLeases.Station kind, @Nullable BlockEntity be, @Nullable WorkTargets.Kind part,
                                   @Nullable String failureKey) {
        Topic failure = forFailure(failureKey);
        if (failure != null) return failure;
        if (part != null) {
            Topic topic = forPart(part, be);
            if (topic != null) return topic;
        }
        return switch (kind) {
            case FORGE -> be instanceof SmithsForgeBlockEntity forge && forge.job() != null ? EVEN_HEAT : FORGE;
            case ANVIL -> anvil(be);
            case TROUGH -> be instanceof SmithsTroughBlockEntity trough && trough.occupied() ? QUENCH_INTERRUPTED : QUENCH;
            case GRINDSTONE -> GRINDSTONE;
        };
    }

    @Nullable
    private static Topic forPart(WorkTargets.Kind part, @Nullable BlockEntity be) {
        return switch (part) {
            case BELLOWS -> AIR;
            case BILLET -> EVEN_HEAT;
            case DRAW -> HEAT_BANDS;
            case COMMIT -> COMMIT;
            case BOOK -> PLAN;
            case REST -> REHEAT;
            case OPERATION -> anvil(be);
            case SOCKET, OUTPUT -> FIT;
            case PIECE, PLACE -> ANVIL;
            case WATER -> QUENCH;
            case WHEEL -> WHEEL;
            case TAKE -> GRINDSTONE_TAKE;
        };
    }

    /** At the anvil: the piece's own process while it is shaped, fitting after the quench. */
    private static Topic anvil(@Nullable BlockEntity be) {
        if (!(be instanceof SmithsAnvilBlockEntity anvil) || anvil.workpiece() == null) return ANVIL;
        WorkpieceData piece = anvil.workpiece();
        if (piece.stage().quenched()) return FIT;
        return forProfile(piece.process().profile.id());
    }

    /**
     * The page for a process: its Process Atlas page when it is bundled; otherwise the Atlas's list of every process on the
     * server, with this one selected (its live card), and the lesson a resource pack maps it to or the general one.
     */
    public static Topic forProfile(ResourceLocation profile) {
        Lessons atlas = Lessons.forProfile(profile);
        if (atlas != null) return new Topic(atlas.entryId(), null, atlas);
        ProcessBrowser.select(profile);
        Lessons mapped = LessonMappings.lessonFor(profile);
        return new Topic(BROWSER.entry(), BROWSER.anchor(), mapped != null ? mapped : LessonMappings.general());
    }

    /** Every failure key with a topic (the content audit and the client pack test). */
    public static Map<String, Topic> failures() {
        return java.util.Collections.unmodifiableMap(FAILURES);
    }

    /** Every fixed topic (the content audit and the client pack test resolve each one). */
    public static List<Topic> all() {
        List<Topic> out = new java.util.ArrayList<>(FAILURES.values());
        out.addAll(List.of(WORK_VIEWS, PATTERN_BOOK, CASTING, MAKERS_MARK, FORGE, EVEN_HEAT, AIR, HEAT_BANDS, COMMIT, PLAN, REHEAT, MARKS, ORDER,
                FIT, ANVIL, QUENCH, QUENCH_INTERRUPTED, WHEEL, GRINDSTONE, GRINDSTONE_TAKE, BROWSER));
        return out;
    }

    private HelpTopics() {}
}
