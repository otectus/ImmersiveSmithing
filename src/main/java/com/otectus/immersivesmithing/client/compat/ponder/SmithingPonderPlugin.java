package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.presentation.StationVisuals;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.registry.ModItems;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * The Smithing tutorials as one Ponder plugin: a scene for every lesson ({@link Lessons}: the 26-lesson catalog and the
 * 13-profile Process Atlas), listed under the items it teaches (every tier of tongs and hammers), six topic tags in the
 * index, and one hidden tag per lesson that the guide's "Watch" buttons and the help key open precisely
 * ({@code PonderUI.of(item, tag)} starts at the first scene carrying the tag). Registered once from client setup.
 */
final class SmithingPonderPlugin implements PonderPlugin {
    private static final String[][] TOPICS = {
            {"first_workshop", "First Workshop", "The four stations, the tools and the route a piece takes"},
            {"forge", "Forge", "Fuel, metal, planning, heat and drawing the billet"},
            {"shaping", "Shaping", "Striking, turning, reheating, and every process in the Process Atlas"},
            {"quenching_and_fitting", "Quenching and Fitting", "The trough, the quench, and fitting components"},
            {"refinement", "Refinement", "Quality, the grindstone and the maker's mark"},
            {"recovery", "Recovery", "When something goes wrong: refusals, interruptions, recycling"},
    };

    @Override
    public String getModId() {
        return ImmersiveSmithing.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (Lessons lesson : Lessons.values()) {
            TutorialScene scene = lesson.profile != null ? AtlasScenes.scene(lesson) : CatalogScenes.scene(lesson);
            helper.forComponents(components(lesson.component))
                    .addStoryBoard(scene.layout().structure, scene.board(), lesson.topic.id(), lesson.tagId());
        }
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        for (String[] topic : TOPICS) {
            Lessons.Topic t = Lessons.Topic.valueOf(topic[0].toUpperCase(java.util.Locale.ROOT));
            helper.registerTag(t.id()).addToIndex().item(icon(t), true, false).title(topic[1]).description(topic[2]).register();
        }
        for (Lessons lesson : Lessons.values()) {
            // Not in the index and on no item: a deep-link anchor that only the guide and the help key use, never shown.
            helper.registerTag(lesson.tagId()).item(item(primary(lesson)), true, false).title("Smithing lesson " + lesson.id())
                    .description("Opened from the Smithing Guide").register();
        }
        // The index pages of the topics list the items they teach.
        helper.addToTag(Lessons.Topic.FIRST_WORKSHOP.id()).add(id(ModItems.SMITHS_FORGE.get())).add(id(ModItems.SMITHS_ANVIL.get()))
                .add(id(ModItems.SMITHS_TROUGH.get())).add(id(ModItems.SMITHS_GRINDSTONE.get())).add(id(ModItems.tongs(SmithingTier.IRON)))
                .add(id(ModItems.hammer(SmithingTier.IRON)));
        helper.addToTag(Lessons.Topic.FORGE.id()).add(id(ModItems.SMITHS_FORGE.get())).add(id(ModItems.tongs(SmithingTier.IRON)));
        helper.addToTag(Lessons.Topic.SHAPING.id()).add(id(ModItems.SMITHS_ANVIL.get())).add(id(ModItems.hammer(SmithingTier.IRON)))
                .add(id(ModItems.HOT_WORKPIECE.get()));
        helper.addToTag(Lessons.Topic.QUENCHING_AND_FITTING.id()).add(id(ModItems.SMITHS_TROUGH.get())).add(id(ModItems.SMITHS_ANVIL.get()));
        helper.addToTag(Lessons.Topic.REFINEMENT.id()).add(id(ModItems.SMITHS_GRINDSTONE.get())).add(id(ModItems.SMITHS_ANVIL.get()));
        helper.addToTag(Lessons.Topic.RECOVERY.id()).add(id(ModItems.tongs(SmithingTier.IRON))).add(id(ModItems.SMITHS_FORGE.get()))
                .add(id(ModItems.SMITHS_ANVIL.get()));
    }

    @Override
    public void registerSharedText(SharedTextRegistrationHelper helper) {
        helper.registerSharedText("example", "Example: the numbers the mod ships with. A pack can change recipes, heat and costs; the Smithing Guide shows this server's.");
    }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        // One tongs and one hammer in the index; every tier still opens the same lessons from its tooltip.
        for (SmithingTier tier : SmithingTier.values()) {
            if (tier == SmithingTier.IRON) continue;
            helper.exclude(ModItems.tongs(tier));
            helper.exclude(ModItems.hammer(tier));
        }
    }

    /** A replay or a closed scene: what Smithing keeps for a tutorial level goes with it. */
    @Override
    public void onPonderLevelRestore(PonderLevel level) {
        StationVisuals.forget(level);
    }

    /** The items a lesson is listed under; the first is the one the guide opens it from. */
    static List<ResourceLocation> components(Lessons.Component component) {
        List<ResourceLocation> out = new ArrayList<>();
        switch (component) {
            case FORGE -> out.add(id(ModItems.SMITHS_FORGE.get()));
            case ANVIL -> out.add(id(ModItems.SMITHS_ANVIL.get()));
            case TROUGH -> out.add(id(ModItems.SMITHS_TROUGH.get()));
            case GRINDSTONE -> out.add(id(ModItems.SMITHS_GRINDSTONE.get()));
            case TONGS -> {
                out.add(id(ModItems.tongs(SmithingTier.IRON)));
                for (SmithingTier tier : SmithingTier.values()) if (tier != SmithingTier.IRON) out.add(id(ModItems.tongs(tier)));
            }
            case HAMMER -> {
                out.add(id(ModItems.hammer(SmithingTier.IRON)));
                for (SmithingTier tier : SmithingTier.values()) if (tier != SmithingTier.IRON) out.add(id(ModItems.hammer(tier)));
            }
            case WORKPIECE -> out.add(id(ModItems.HOT_WORKPIECE.get()));
            case GUIDE -> out.add(id(ModItems.SMITHING_GUIDE.get()));
        }
        return out;
    }

    static ResourceLocation primary(Lessons lesson) {
        return components(lesson.component).get(0);
    }

    private static Item icon(Lessons.Topic topic) {
        return switch (topic) {
            case FIRST_WORKSHOP -> ModItems.SMITHING_GUIDE.get();
            case FORGE -> ModItems.SMITHS_FORGE.get();
            case SHAPING -> ModItems.hammer(SmithingTier.IRON);
            case QUENCHING_AND_FITTING -> ModItems.SMITHS_TROUGH.get();
            case REFINEMENT -> ModItems.SMITHS_GRINDSTONE.get();
            case RECOVERY -> ModItems.tongs(SmithingTier.IRON);
        };
    }

    static Item item(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item != null ? item : ModItems.SMITHING_GUIDE.get();
    }

    private static ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }
}
