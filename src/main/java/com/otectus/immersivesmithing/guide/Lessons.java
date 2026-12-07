package com.otectus.immersivesmithing.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The tutorials: every demonstration the Smithing Guide links to, as plain data shared by the guide (its "Watch" buttons),
 * the tutorial plugin on the client (which registers a scene for each), help navigation and the coverage GameTests. A
 * lesson names the item it is listed under in the tutorial index (its <i>component</i>), the topic tag it belongs to, the
 * Smithing Guide entry it returns to, and, for the Process Atlas, the process profile it demonstrates.
 *
 * <p>Ids are stable: they name the scene ({@code immersive_smithing:<id>}), the deep-link tag
 * ({@code immersive_smithing:lesson/<id>}) and the guide's buttons. Server-dependent lessons say so ({@link #conditional}).</p>
 */
public enum Lessons {
    // ---------------------------------------------------------------- the catalog
    FIRST_WORKSHOP(Component.FORGE, Topic.FIRST_WORKSHOP, "first_workshop/getting_started", null),
    FIRST_SWORD(Component.FORGE, Topic.FIRST_WORKSHOP, "first_workshop/getting_started", null),
    FORGE_TARGETS(Component.FORGE, Topic.FORGE, "forge/smiths_forge", null),
    FUEL_AND_IGNITION(Component.FORGE, Topic.FORGE, "forge/fuels_and_ignition", null),
    MATERIALS_AND_UNITS(Component.FORGE, Topic.FORGE, "materials/material_families", null),
    PLAN_COMMIT_CANCEL(Component.FORGE, Topic.FORGE, "forge/pattern_book", null),
    EVEN_HEAT(Component.FORGE, Topic.FORGE, "forge/heating_the_billet", null),
    OVERHEAT_AND_SCALE(Component.FORGE, Topic.RECOVERY, "forge/heating_the_billet", null),
    DRAW_AND_TRANSPORT(Component.TONGS, Topic.FORGE, "first_workshop/smithing_tongs", null),
    ANVIL_BASICS(Component.ANVIL, Topic.SHAPING, "anvil/smiths_anvil", null),
    TURN_AND_REHEAT(Component.ANVIL, Topic.SHAPING, "anvil/shaping", null),
    MARKS_AND_RECOVERY(Component.ANVIL, Topic.RECOVERY, "anvil/shaping", null),
    QUENCH(Component.TROUGH, Topic.QUENCHING_AND_FITTING, "anvil/smiths_trough", null),
    QUENCH_INTERRUPTIONS(Component.TROUGH, Topic.RECOVERY, "anvil/smiths_trough", null),
    FITTING(Component.ANVIL, Topic.QUENCHING_AND_FITTING, "anvil/fitting", null),
    GRINDSTONE(Component.GRINDSTONE, Topic.REFINEMENT, "finished/smiths_grindstone", null),
    QUALITY_AND_MARK(Component.ANVIL, Topic.REFINEMENT, "finished/equipment_quality", null),
    RECYCLE_AND_CAST(Component.FORGE, Topic.RECOVERY, "finished/reforging", null),
    TOOL_TIERS(Component.HAMMER, Topic.FIRST_WORKSHOP, "first_workshop/tool_tiers", null),
    WORK_VIEWS_AND_CONTROLS(Component.ANVIL, Topic.FIRST_WORKSHOP, "help/work_views", null),
    SHARED_WORKSHOP(Component.ANVIL, Topic.RECOVERY, "help/troubleshooting", null),
    INTERRUPTED_WORK(Component.TONGS, Topic.RECOVERY, "first_workshop/smithing_tongs", null),
    AUTOMATION_BOUNDARIES(Component.FORGE, Topic.FORGE, "materials/automation", null),
    RECIPE_ROUTES(Component.GUIDE, Topic.FIRST_WORKSHOP, "materials/modded_equipment", null),
    NETHERITE(Component.FORGE, Topic.FORGE, "materials/netherite", null),
    EPIC_KNIGHTS_UPGRADES(Component.GUIDE, Topic.FORGE, "materials/epic_knights", null),

    // ---------------------------------------------------------------- the Process Atlas: one per bundled profile
    ATLAS_STRAIGHT_BLADE(Component.WORKPIECE, Topic.SHAPING, "atlas/straight_blade", "straight_blade"),
    ATLAS_SHORT_BLADE(Component.WORKPIECE, Topic.SHAPING, "atlas/short_blade", "short_blade"),
    ATLAS_CURVED_BLADE(Component.WORKPIECE, Topic.SHAPING, "atlas/curved_blade", "curved_blade"),
    ATLAS_CURVED_THROWN(Component.WORKPIECE, Topic.SHAPING, "atlas/curved_thrown", "curved_thrown"),
    ATLAS_POLEARM_HEAD(Component.WORKPIECE, Topic.SHAPING, "atlas/polearm_head", "polearm_head"),
    ATLAS_CHOPPING_HEAD(Component.WORKPIECE, Topic.SHAPING, "atlas/chopping_head", "chopping_head"),
    ATLAS_PICK_HEAD(Component.WORKPIECE, Topic.SHAPING, "atlas/pick_head", "pick_head"),
    ATLAS_HAMMER_HEAD(Component.WORKPIECE, Topic.SHAPING, "atlas/hammer_head", "hammer_head"),
    ATLAS_DIGGING_PLATE(Component.WORKPIECE, Topic.SHAPING, "atlas/digging_plate", "digging_plate"),
    ATLAS_ARMOR_PLATE(Component.WORKPIECE, Topic.SHAPING, "atlas/armor_plate", "armor_plate"),
    ATLAS_SHIELD_HARDWARE(Component.WORKPIECE, Topic.SHAPING, "atlas/shield_hardware", "shield_hardware"),
    ATLAS_RANGED_HARDWARE(Component.WORKPIECE, Topic.SHAPING, "atlas/ranged_hardware", "ranged_hardware"),
    ATLAS_KATAR_BLADE(Component.WORKPIECE, Topic.SHAPING, "atlas/katar_blade", "katar_blade"),
    ATLAS_BEAKED_HEAD(Component.WORKPIECE, Topic.SHAPING, "atlas/beaked_head", "beaked_head"),
    ATLAS_GENERIC(Component.WORKPIECE, Topic.SHAPING, "atlas/generic", "generic");

    /** The item a lesson is listed under in the tutorial index (all tiers of a tool family list it). */
    public enum Component { FORGE, ANVIL, TROUGH, GRINDSTONE, TONGS, HAMMER, WORKPIECE, GUIDE }

    /** The topic tags of the tutorial index. */
    public enum Topic {
        FIRST_WORKSHOP, FORGE, SHAPING, QUENCHING_AND_FITTING, REFINEMENT, RECOVERY;

        public ResourceLocation id() {
            return ImmersiveSmithing.id(name().toLowerCase(Locale.ROOT));
        }
    }

    public final Component component;
    public final Topic topic;
    /** The Smithing Guide entry (under the book's entries) the lesson belongs to and returns to. */
    public final String entry;
    /** The bundled process profile an atlas lesson demonstrates, or null. */
    @Nullable
    public final String profile;

    Lessons(Component component, Topic topic, String entry, @Nullable String profile) {
        this.component = component;
        this.topic = topic;
        this.entry = entry;
        this.profile = profile;
    }

    /** The stable id, e.g. {@code first_sword} or {@code atlas_straight_blade}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The scene's id and the lesson's deep-link tag. */
    public ResourceLocation sceneId() {
        return ImmersiveSmithing.id(id());
    }

    public ResourceLocation tagId() {
        return ImmersiveSmithing.id("lesson/" + id());
    }

    public ResourceLocation entryId() {
        return ImmersiveSmithing.id(entry);
    }

    /** Lessons whose example depends on other mods being installed and their recipes active on the server. */
    public boolean conditional() {
        return this == EPIC_KNIGHTS_UPGRADES;
    }

    @Nullable
    public static Lessons byId(@Nullable String id) {
        if (id == null) return null;
        for (Lessons lesson : values()) if (lesson.id().equals(id)) return lesson;
        return null;
    }

    /** The atlas lesson of a bundled profile id (path), or null for a profile without one (a datapack's own). */
    @Nullable
    public static Lessons forProfile(@Nullable ResourceLocation profile) {
        if (profile == null || !profile.getNamespace().equals(ImmersiveSmithing.MOD_ID)) return null;
        for (Lessons lesson : values()) if (profile.getPath().equals(lesson.profile)) return lesson;
        return null;
    }

    public static List<Lessons> atlas() {
        return Arrays.stream(values()).filter(l -> l.profile != null).toList();
    }

    public static List<Lessons> catalog() {
        return Arrays.stream(values()).filter(l -> l.profile == null).toList();
    }
}
