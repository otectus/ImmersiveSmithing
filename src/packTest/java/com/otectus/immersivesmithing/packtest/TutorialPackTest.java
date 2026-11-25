package com.otectus.immersivesmithing.packtest;

import com.google.gson.GsonBuilder;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.compat.ponder.SmithingPonder;
import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.client.guide.HelpTopics;
import com.otectus.immersivesmithing.guide.GuideData;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.network.ModNetwork;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.api.PatchouliAPI;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The client pack test's guide and tutorial phases (100 to 112 of {@link ClientPackTest}'s advanced timeline): live guide
 * cards on screen, every lesson opened through the guide's own "Watch" path and checked to land on its scene, every scene
 * played to its end (so every rule-checked beat runs), the tutorial text exported for {@code tools/ponder_lang.py}, the
 * return to the guide page, help from a station topic, and the isolation proof: no packet leaves this client while the
 * guide and the tutorials run.
 */
final class TutorialPackTest {
    private static int baseline;
    private static int invalidBefore;
    private static int lessonIndex;
    private static int lessonStep;
    private static final List<String> wrongScene = new ArrayList<>();
    private static final List<String> unfinished = new ArrayList<>();
    private static int played;
    private static int settle;
    private static final int SETTLE_TICKS = 30;
    private static final int OPEN_WAIT_TICKS = 100;

    /** The last phase; after it the timeline goes back to {@link ClientPackTest}'s own phases. */
    static final int LAST = 113;

    private static List<ResourceLocation> entries;
    private static int entryIndex;
    private static int spread;
    private static int wait;
    private static int spreadsOpened;

    static int delay(int phase) {
        return switch (phase) {
            case 100, 101, 102 -> 15;
            case 104 -> 10;
            case 105 -> 60;
            case 107 -> 20;
            case 108 -> 10;
            case 111 -> 20;
            default -> 5;
        };
    }

    /** One step of a phase; true when the phase is done. */
    static boolean step(Minecraft mc, int phase, Map<String, Object> checks, String output) {
        // Ponder is optional: without it the tutorial phases check the guide's fallback instead and touch no Ponder class.
        if (phase >= 103 && phase <= 111 && !net.minecraftforge.fml.ModList.get().isLoaded("ponder")) return withoutPonder(mc, phase, checks);
        switch (phase) {
            case 100 -> GuideNavigator.openEntry(ImmersiveSmithing.id("forge/heating_the_billet"), 3);
            case 101 -> {
                checks.put("guide_open_on_entry", bookOpen());
                shot(mc, "packtest_guide_material_card");
                GuideNavigator.openEntry(ImmersiveSmithing.id("anvil/smiths_trough"), 1);
            }
            case 102 -> {
                shot(mc, "packtest_guide_live_facts");
                GuideNavigator.openEntry(ImmersiveSmithing.id("help/work_views"), 2);
            }
            case 103 -> {
                shot(mc, "packtest_guide_controls_card");
                mc.setScreen(null);
                baseline = ModNetwork.clientSent();
                invalidBefore = SmithingPonder.invalidBeats();
                List<String> problems = SmithingPonder.compileAll();
                checks.put("tutorials_compile_all_39", problems.isEmpty());
                if (!problems.isEmpty()) checks.put("tutorials_compile_problems", problems);
                exportLang(checks, output);
            }
            case 104 -> GuideNavigator.openEntry(ImmersiveSmithing.id("first_workshop/getting_started"), 6);
            case 105 -> GuideNavigator.watch(Lessons.FIRST_SWORD, ImmersiveSmithing.id("first_workshop/getting_started"), 6);
            case 106 -> {
                checks.put("tutorial_watch_opens_first_sword", activeScene(mc).equals(Lessons.FIRST_SWORD.sceneId()));
                shot(mc, "packtest_tutorial_first_sword");
            }
            case 107 -> {
                if (mc.screen instanceof PonderUI ui) ui.getActiveScene().seekToTime(ui.getActiveScene().getCurrentTime() + 1100);
            }
            case 108 -> {
                shot(mc, "packtest_tutorial_first_sword_anvil");
                mc.setScreen(null);
            }
            case 109 -> {
                checks.put("tutorial_close_returns_to_guide_page", bookOpen());
                mc.setScreen(null);
                lessonIndex = 0;
                lessonStep = 0;
            }
            case 110 -> {
                return everyLesson(mc, checks);
            }
            case 111 -> {
                checks.put("tutorials_send_no_packets", ModNetwork.clientSent() == baseline);
                checks.put("tutorial_packets_sent", ModNetwork.clientSent() - baseline);
                checks.put("tutorial_beats_valid_under_rules", SmithingPonder.invalidBeats() == invalidBefore && invalidBefore == 0);
                checks.put("tutorial_invalid_beats", SmithingPonder.invalidBeats());
                GuideNavigator.help(HelpTopics.PATTERN_BOOK, () -> {}, GuideNavigator.HelpMode.PAGE, null);
            }
            case 112 -> {
                checks.put("help_opens_guide_page", bookOpen());
                mc.setScreen(null);
            }
            case 113 -> {
                return everySpread(mc, checks);
            }
            default -> {
            }
        }
        return true;
    }

    /** The tutorial phases in a pack without Ponder: Watch is off, the guide stays open, nothing is sent. */
    private static boolean withoutPonder(Minecraft mc, int phase, Map<String, Object> checks) {
        switch (phase) {
            case 103 -> {
                shot(mc, "packtest_guide_controls_card");
                mc.setScreen(null);
                baseline = ModNetwork.clientSent();
                checks.put("tutorials_off_without_ponder", !GuideNavigator.tutorialsAvailable());
            }
            case 104 -> GuideNavigator.openEntry(ImmersiveSmithing.id("first_workshop/getting_started"), 6);
            case 105 -> GuideNavigator.watch(Lessons.FIRST_SWORD, ImmersiveSmithing.id("first_workshop/getting_started"), 6);
            case 106 -> {
                checks.put("watch_without_ponder_keeps_guide_open", bookOpen());
                shot(mc, "packtest_guide_watch_without_ponder");
                mc.setScreen(null);
            }
            case 111 -> {
                checks.put("tutorials_send_no_packets", ModNetwork.clientSent() == baseline);
                GuideNavigator.help(HelpTopics.PATTERN_BOOK, () -> {}, GuideNavigator.HelpMode.PAGE, null);
            }
            default -> {
            }
        }
        return true;
    }

    /** Every lesson through the guide's own Watch path: the right scene, played to its end; the atlas end states shot. */
    private static boolean everyLesson(Minecraft mc, Map<String, Object> checks) {
        Lessons[] all = Lessons.values();
        if (lessonIndex >= all.length) {
            checks.put("tutorial_deep_links_land_on_their_scene", wrongScene.isEmpty());
            if (!wrongScene.isEmpty()) checks.put("tutorial_deep_link_failures", wrongScene);
            checks.put("tutorial_scenes_played_to_end", unfinished.isEmpty() && played == all.length);
            if (!unfinished.isEmpty()) checks.put("tutorial_scenes_unfinished", unfinished);
            checks.put("tutorial_scenes_played", played);
            mc.setScreen(null);
            return true;
        }
        Lessons lesson = all[lessonIndex];
        switch (lessonStep) {
            case 0 -> {
                mc.setScreen(null);
                GuideNavigator.watch(lesson, lesson.entryId(), 0);
                lessonStep++;
            }
            case 1 -> {
                // Ponder opens its screen on a later frame, and a busy pack runs several ticks per frame: wait for it.
                if (mc.screen instanceof PonderUI) {
                    settle = 0;
                    lessonStep++;
                } else if (++settle > OPEN_WAIT_TICKS) {
                    settle = 0;
                    lessonStep = 3;
                }
            }
            case 2 -> {
                // The screen picks the tagged scene in its first ticks.
                if (++settle >= 3) {
                    settle = 0;
                    lessonStep++;
                }
            }
            case 3 -> {
                ResourceLocation active = activeScene(mc);
                if (!active.equals(lesson.sceneId())) wrongScene.add(lesson.id() + " opened " + active);
                if (mc.screen instanceof PonderUI ui) {
                    PonderScene scene = ui.getActiveScene();
                    scene.seekToTime(scene.getCurrentTime() + 30_000);
                    if (scene.isFinished()) played++;
                    else unfinished.add(lesson.id());
                }
                lessonStep++;
            }
            case 4 -> {
                // Ponder's tag deep link slides from the item's first scene to the lesson: photograph once it has settled.
                if (lesson.profile != null && ++settle < SETTLE_TICKS) return false;
                settle = 0;
                if (lesson.profile != null) shot(mc, "packtest_tutorial_" + lesson.id());
                lessonStep++;
            }
            default -> {
                // Closing Ponder brings the guide back at the lesson's entry; close that too and go on.
                mc.setScreen(null);
                lessonStep = lessonStep >= 6 ? 0 : lessonStep + 1;
                if (lessonStep == 0) lessonIndex++;
            }
        }
        return false;
    }

    /**
     * Every spread of every entry of the book, rendered once: a card that draws past the bottom of its page reports itself
     * ({@link GuideCard#overflows}), so clipped text fails here in whatever language and on whatever server it shows up.
     */
    private static boolean everySpread(Minecraft mc, Map<String, Object> checks) {
        if (entries == null) {
            entries = new ArrayList<>();
            String folder = "patchouli_books/" + GuideData.BOOK.getPath() + "/en_us/entries";
            for (ResourceLocation file : mc.getResourceManager().listResources(folder, rl -> rl.getPath().endsWith(".json")).keySet()) {
                if (!file.getNamespace().equals(ImmersiveSmithing.MOD_ID)) continue;
                String path = file.getPath().substring(folder.length() + 1, file.getPath().length() - ".json".length());
                entries.add(new ResourceLocation(file.getNamespace(), path));
            }
            entries.sort(java.util.Comparator.comparing(ResourceLocation::toString));
            entryIndex = 0;
            spread = 0;
            wait = 0;
            spreadsOpened = 0;
        }
        if (wait > 0) {
            wait--;
            return false;
        }
        if (entryIndex >= entries.size()) {
            checks.put("guide_entries_paged", entries.size());
            checks.put("guide_spreads_rendered", spreadsOpened);
            List<String> overflow = com.otectus.immersivesmithing.client.guide.GuideCard.overflows();
            checks.put("guide_cards_fit_their_pages", overflow.isEmpty() && spreadsOpened > 0);
            if (!overflow.isEmpty()) checks.put("guide_card_overflows", overflow);
            mc.setScreen(null);
            entries = null;
            return true;
        }
        ResourceLocation entry = entries.get(entryIndex);
        int pages = com.otectus.immersivesmithing.client.guide.GuideAnchors.pageCount(entry);
        if (spread * 2 >= Math.max(1, pages)) {
            entryIndex++;
            spread = 0;
            return false;
        }
        GuideNavigator.openEntry(entry, spread * 2);
        spreadsOpened++;
        spread++;
        wait = 2;
        return false;
    }

    private static void exportLang(Map<String, Object> checks, String output) {
        Map<String, String> lang = new TreeMap<>();
        try {
            SmithingPonder.exportLang(lang::put);
            Files.createDirectories(Path.of(output));
            Files.writeString(Path.of(output, "ponder_lang_en_us.json"), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(lang),
                    StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            ImmersiveSmithing.LOGGER.error("Could not export the tutorial text", e);
            checks.put("tutorial_lang_exported", false);
            return;
        }
        List<String> missing = lang.keySet().stream().filter(k -> !I18n.exists(k)).toList();
        checks.put("tutorial_lang_keys", lang.size());
        checks.put("tutorial_lang_in_lang_files", missing.isEmpty());
        if (!missing.isEmpty()) checks.put("tutorial_lang_missing_count", missing.size());
    }

    private static ResourceLocation activeScene(Minecraft mc) {
        return mc.screen instanceof PonderUI ui && ui.getActiveScene() != null ? ui.getActiveScene().getId() : new ResourceLocation("none", "none");
    }

    private static boolean bookOpen() {
        return GuideData.BOOK.equals(PatchouliAPI.get().getOpenBookGui());
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> ImmersiveSmithing.LOGGER.info("screenshot {}", name));
    }

    private TutorialPackTest() {}
}
