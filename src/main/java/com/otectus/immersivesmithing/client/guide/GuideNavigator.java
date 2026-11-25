package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.client.work.WorkKeys;
import com.otectus.immersivesmithing.guide.GuideData;
import com.otectus.immersivesmithing.guide.Lessons;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.PatchouliAPI;

/**
 * Every way into the Smithing Guide and its tutorials, through Patchouli's public API only.
 *
 * <ul>
 *   <li>The guide item and the numbered entry points open the book (Patchouli keeps the last page read) or an entry.</li>
 *   <li>A "Watch" button remembers only where it was pressed (entry and page, a small navigation token) and opens the
 *       lesson; when the tutorial closes, the book opens again at that page. Nothing else is remembered.</li>
 *   <li>Help (the help key at a station, in a work view or the World view, and the "?" of the pattern book and the
 *       Maker's Mark) goes to the page for the refusal on screen, the part in question or the station
 *       ({@link HelpTopics}). It first stops a held action through the station's own intent path, leaves the view (Diegesis
 *       flies the camera back and the server releases the hold), and opens the documentation only once the camera is
 *       back. Nothing is kept that would let the work resume: working again takes a fresh, valid use of the station.</li>
 * </ul>
 * Reading never pauses a server: heat, cooling and other smiths go on (the pages that matter say so).
 */
public final class GuideNavigator {
    /** Opens a lesson (the tutorial adapter); false when it cannot. */
    public interface TutorialLauncher {
        boolean open(Lessons lesson);

        boolean available();

        /** Client tick: the adapter notices its tutorial closing (and calls {@link #tutorialClosed} or {@link #bookOpened}). */
        default void tick() {}
    }

    /** How long a help request waits for the camera to come back before opening anyway. */
    private static final int HELP_WAIT_TICKS = 60;
    /** Holding the help key this long opens the demonstration instead of the page (Ponder's own hold-to-watch habit). */
    public static final int HOLD_TO_WATCH_TICKS = 12;

    private static TutorialLauncher launcher = new TutorialLauncher() {
        @Override public boolean open(Lessons lesson) { return false; }
        @Override public boolean available() { return false; }
    };

    private record Destination(ResourceLocation entry, int page) {}

    @Nullable
    private static Destination returnTo;
    /** How a help request was made: the help key (tap: page, hold: lesson), or a button for the page or the lesson. */
    public enum HelpMode { KEY, PAGE, WATCH }

    /** A help request between the key press and the guide opening: the topic, and tap or hold once decided. */
    private static final class HelpRequest {
        final HelpTopics.Topic topic;
        @Nullable
        final BlockPos station;
        boolean decided;
        boolean watch;
        int age;

        HelpRequest(HelpTopics.Topic topic, @Nullable BlockPos station, boolean decided) {
            this.topic = topic;
            this.station = station;
            this.decided = decided;
        }
    }

    @Nullable
    private static HelpRequest pending;

    public static void setLauncher(TutorialLauncher tutorials) {
        launcher = tutorials;
    }

    public static boolean tutorialsAvailable() {
        return launcher.available();
    }

    /** The book, at the page last read (Patchouli remembers it while the game runs). */
    public static void openBook() {
        PatchouliAPI.get().openBookGUI(GuideData.BOOK);
    }

    public static void openEntry(ResourceLocation entry, int page) {
        PatchouliAPI.get().openBookEntry(GuideData.BOOK, entry, Math.max(0, page));
    }

    /** The 1.3.0 entry point: a 1-based chapter opens its entry; 0 or less opens the book where it was left. */
    public static void openChapter(int chapter) {
        if (chapter <= 0) openBook();
        else openEntry(GuideData.entry(chapter), 0);
    }

    /** A "Watch" button: the lesson, then back to {@code entry}'s {@code page} when the tutorial closes. */
    public static void watch(Lessons lesson, @Nullable ResourceLocation entry, int page) {
        if (!launcher.available()) {
            StationNotices.show(Component.translatable("message.immersive_smithing.tutorials_unavailable"), true);
            return;
        }
        returnTo = entry != null ? new Destination(entry, page) : null;
        if (!launcher.open(lesson)) {
            returnTo = null;
            StationNotices.show(Component.translatable("message.immersive_smithing.tutorial_missing"), true);
        }
    }

    /** The tutorial adapter: the lesson's screen closed to the world. Back to the page the lesson was opened from. */
    public static void tutorialClosed() {
        Destination destination = returnTo;
        returnTo = null;
        Minecraft mc = Minecraft.getInstance();
        if (destination != null && mc.screen == null && mc.player != null) openEntry(destination.entry, destination.page);
    }

    /** The book came back by itself (the tutorial's own back button): nothing left to return to. */
    public static void bookOpened() {
        returnTo = null;
    }

    /**
     * Help: the held action stops at once (through the station's ordinary intents: an edge lifted off the wheel, a held
     * piece lifted as releasing the button would), a work view ends (Diegesis flies the camera back, the server releases
     * the hold and the lease), and the topic opens once the camera is back (or after {@link #HELP_WAIT_TICKS}). Pressed
     * with the help key, a tap opens the guide page and holding the key opens the demonstration instead; from a button
     * the guide page opens. Nothing is kept that would let the work resume: working again takes a fresh use.
     *
     * @param mode    {@link HelpMode#KEY}: decided by how long the help key is held; otherwise the page or the lesson
     * @param station the station the help was asked at (what keeps going while the player reads), or null
     */
    public static void help(HelpTopics.Topic topic, Runnable stopHeld, HelpMode mode, @Nullable BlockPos station) {
        try {
            stopHeld.run();
        } finally {
            StationFocus.leave();
            HelpRequest request = new HelpRequest(topic, station, mode != HelpMode.KEY);
            request.watch = mode == HelpMode.WATCH && topic.lesson() != null && launcher.available();
            pending = request;
        }
    }

    /** Client tick: a waiting help request is decided (tap or hold) and opens when the camera is back. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reset();
            return;
        }
        HelpBanner.tick();
        launcher.tick();
        HelpRequest request = pending;
        if (request == null) return;
        request.age++;
        if (!request.decided) {
            if (!WorkKeys.held(WorkKeys.HELP)) request.decided = true;
            else if (request.age >= HOLD_TO_WATCH_TICKS) {
                request.decided = true;
                // Without the tutorials (no Ponder installed) a held key still opens the page.
                request.watch = request.topic.lesson() != null && launcher.available();
            }
        }
        if (!request.decided) return;
        boolean back = !StationFocus.anyStation() && mc.screen == null;
        if (!back && request.age <= HELP_WAIT_TICKS) return;
        pending = null;
        try {
            if (request.station != null) HelpBanner.show(request.station);
            int page = request.topic.page();
            if (request.watch) watch(request.topic.lesson(), request.topic.entry(), page);
            else openEntry(request.topic.entry(), page);
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.error("Could not open the Smithing Guide", e);
        }
    }

    /** Whether a help request waits for the camera (the client pack test). */
    public static boolean helpPending() {
        return pending != null;
    }

    /** Leaving a world: no destination survives it. */
    public static void reset() {
        returnTo = null;
        pending = null;
        HelpBanner.clear();
    }

    private GuideNavigator() {}
}
