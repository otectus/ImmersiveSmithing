package com.otectus.immersivesmithing.client.presentation;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Presentation time and context. A level is either <b>the world</b> (the client's own level, by identity) or a
 * <b>tutorial</b> (a demonstration level, which a tutorial adapter claims). Time is in ticks plus the frame's partial
 * tick: the world's game time, which stops when the game pauses, or the tutorial's scene time, which follows its pause,
 * replay and speed. Nothing here uses wall-clock time, so a pause, a world switch or a slow tutorial never advances an
 * animation by itself.
 *
 * <p>Caches of effects, loops and poses must be keyed by context, never by block position alone: a tutorial's stations
 * can stand at the same coordinates as real ones.</p>
 */
public final class PresentationClock {
    private static final List<Function<Level, OptionalDouble>> TUTORIAL_TIME = new CopyOnWriteArrayList<>();

    /** A tutorial adapter claims its levels: their presentation time (ticks, partial included) or empty for "not mine". */
    public static void registerTutorialTime(Function<Level, OptionalDouble> resolver) {
        TUTORIAL_TIME.add(resolver);
    }

    /** Whether this is the player's own world (not a demonstration level). */
    public static boolean isWorld(@Nullable Level level) {
        return level != null && level == Minecraft.getInstance().level;
    }

    /** Whether a tutorial adapter claims this level. */
    public static boolean isTutorial(@Nullable Level level) {
        if (level == null || isWorld(level)) return false;
        for (Function<Level, OptionalDouble> resolver : TUTORIAL_TIME) if (resolver.apply(level).isPresent()) return true;
        return false;
    }

    /** Presentation ticks for a level at this frame (partial tick included). */
    public static double ticks(@Nullable Level level, float partialTick) {
        if (level == null) return 0;
        if (!isWorld(level)) {
            for (Function<Level, OptionalDouble> resolver : TUTORIAL_TIME) {
                OptionalDouble time = resolver.apply(level);
                if (time.isPresent()) return time.getAsDouble();
            }
        }
        return level.getGameTime() + partialTick;
    }

    /** The world's presentation ticks now (render thread), paused with the game. */
    public static double worldTicks() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
    }

    private PresentationClock() {}
}
