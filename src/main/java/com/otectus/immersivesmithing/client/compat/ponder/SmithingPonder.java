package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.client.presentation.PresentationClock;
import com.otectus.immersivesmithing.guide.Lessons;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BiConsumer;

/**
 * The tutorials (Ponder) for Smithing: everything that touches Ponder lives in this package, and this class is its only
 * entry point. Called once from client setup when Ponder is loaded: registers the plugin, makes the guide's "Watch" buttons
 * and the help key open lessons, and claims Ponder's levels for presentation time (their scene time, which follows the
 * scene's pause, replay and speed), so station mechanisms, poses and effects in a tutorial never use the world's clock.
 */
public final class SmithingPonder {
    private static final PonderNavigation NAVIGATION = new PonderNavigation();

    public static void init() {
        PonderIndex.addPlugin(new SmithingPonderPlugin());
        GuideNavigator.setLauncher(NAVIGATION);
        PresentationClock.registerTutorialTime(SmithingPonder::sceneTime);
    }

    /** A Ponder level's scene time (ticks, partial included), or empty for any other level. */
    static OptionalDouble sceneTime(Level level) {
        if (!(level instanceof PonderLevel ponder) || ponder.scene == null) return OptionalDouble.empty();
        return OptionalDouble.of(ponder.scene.getCurrentTime() + PonderUI.getPartialTicks());
    }

    /** A resource reload: the demonstrating smith's model is rebuilt. */
    public static void reload() {
        TutorialActorElement.reload();
    }

    // ------------------------------------------------------------------ test seams (the client pack test)

    /** Every lesson's scenes, compiled as Ponder compiles them when opened; a lesson that cannot be compiled is reported. */
    public static List<String> compileAll() {
        List<String> problems = new ArrayList<>();
        for (Lessons lesson : Lessons.values()) {
            try {
                List<PonderScene> scenes = PonderIndex.getSceneAccess().compile(SmithingPonderPlugin.primary(lesson));
                boolean found = scenes.stream().anyMatch(s -> s.getId().equals(lesson.sceneId()));
                if (!found) problems.add(lesson.id() + ": no scene " + lesson.sceneId() + " under " + SmithingPonderPlugin.primary(lesson));
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.error("Tutorial {} could not be compiled", lesson.id(), e);
                problems.add(lesson.id() + ": " + e);
            }
        }
        return problems;
    }

    /** Ponder's English text for this mod (scene text, tags, shared text), for {@code tools/ponder_lang.py}. */
    public static void exportLang(BiConsumer<String, String> out) {
        PonderIndex.getLangAccess().provideLang(ImmersiveSmithing.MOD_ID, out);
    }

    /** Beats the rules refused in compiled or played scenes (none expected). */
    public static int invalidBeats() {
        return TutorialExamples.invalidBeats();
    }

    /** Whether a lesson opened from the guide is on screen. */
    public static boolean watching() {
        return NAVIGATION.watching();
    }

    private SmithingPonder() {}
}
