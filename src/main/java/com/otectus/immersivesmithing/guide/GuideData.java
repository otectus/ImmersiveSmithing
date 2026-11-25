package com.otectus.immersivesmithing.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Smithing Guide's structure as data. Since 1.3.1 the guide is the Patchouli book {@link #BOOK}; the 25 chapters of the
 * 1.3.0 guide are entries of that book, each keeping its chapter name as its leaf id under a category folder
 * ({@link #ENTRIES}, the explicit migration map). Chapter numbers (1-based, in {@link #CHAPTERS} order) stay valid links: the
 * numbered entry points and the stations' tooltips map through here. Entry titles keep their 1.3.0 translation keys
 * ({@code guide.immersive_smithing.<chapter>.title}); page text lives under {@code book.immersive_smithing.*}.
 */
public final class GuideData {
    /** The book (and its item, {@code immersive_smithing:smithing_guide}). */
    public static final ResourceLocation BOOK = ImmersiveSmithing.id("smithing_guide");

    public static final String[] CHAPTERS = {
            "getting_started", "smiths_forge", "fuels_and_ignition", "material_families", "pattern_book", "heating_the_billet",
            "smithing_tongs", "smiths_anvil", "shaping", "smiths_trough", "fitting", "work_views", "makers_mark", "equipment_quality",
            "faulty_equipment", "reforging", "casting", "smiths_grindstone", "tool_tiers", "netherite", "modded_equipment",
            "epic_knights", "automation", "jei", "troubleshooting"
    };

    /** Chapter (1.3.0 guide) to book entry (category folder / stable leaf). */
    public static final Map<String, String> ENTRIES;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        for (String c : new String[]{"getting_started", "smithing_tongs", "tool_tiers"}) m.put(c, "first_workshop/" + c);
        for (String c : new String[]{"smiths_forge", "fuels_and_ignition", "pattern_book", "heating_the_billet", "casting"}) m.put(c, "forge/" + c);
        for (String c : new String[]{"smiths_anvil", "shaping", "smiths_trough", "fitting"}) m.put(c, "anvil/" + c);
        for (String c : new String[]{"equipment_quality", "faulty_equipment", "makers_mark", "smiths_grindstone", "reforging"}) {
            m.put(c, "finished/" + c);
        }
        for (String c : new String[]{"material_families", "netherite", "modded_equipment", "epic_knights", "automation", "jei"}) {
            m.put(c, "materials/" + c);
        }
        for (String c : new String[]{"work_views", "troubleshooting"}) m.put(c, "help/" + c);
        ENTRIES = java.util.Collections.unmodifiableMap(m);
        for (String chapter : CHAPTERS) {
            if (!ENTRIES.containsKey(chapter)) throw new IllegalStateException("Smithing Guide chapter without an entry: " + chapter);
        }
    }

    public static int chapterCount() {
        return CHAPTERS.length;
    }

    /** Chapters are numbered from 1; out-of-range numbers are clamped. */
    public static String chapter(int chapter) {
        return CHAPTERS[Math.max(1, Math.min(CHAPTERS.length, chapter)) - 1];
    }

    /** The book entry of a 1-based chapter number. */
    public static ResourceLocation entry(int chapter) {
        return ImmersiveSmithing.id(ENTRIES.get(chapter(chapter)));
    }

    /** The entry of a chapter name, or null. */
    public static ResourceLocation entry(String chapter) {
        String entry = ENTRIES.get(chapter);
        return entry == null ? null : ImmersiveSmithing.id(entry);
    }

    public static Component chapterTitle(int chapter) {
        return Component.translatable("guide.immersive_smithing." + chapter(chapter) + ".title");
    }

    private GuideData() {}
}
