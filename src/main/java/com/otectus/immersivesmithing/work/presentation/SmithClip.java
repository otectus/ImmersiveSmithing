package com.otectus.immersivesmithing.work.presentation;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.QuenchRules;
import com.otectus.immersivesmithing.work.ThermalRules;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * The smith's body clips, as semantic names. Library-independent: the client's pose driver maps each to a finished
 * animation asset ({@code assets/immersive_smithing/player_animation/<name>.json}, with a {@code <name>_reduced} variant
 * for reduced motion), and the asset checks compare these timings with the files. Every clip is authored for the right
 * arm and mirrored for a left-armed action; two-handed clips are symmetric in purpose and never mirrored by hand.
 *
 * <p>{@code length} and {@code contact} are in ticks: the frame where the tool meets its target (0 = no contact).
 * Lengths stay inside the gameplay cadence they illustrate (a light blow within the fastest hammer's recovery, a pump
 * within the bellows' stroke), so a clip never asks the player to wait.</p>
 */
public enum SmithClip {
    READY_FORGE(40, 0, true, false),
    READY_ANVIL(40, 0, true, false),
    READY_TROUGH(40, 0, true, false),
    READY_GRINDSTONE(40, 0, true, true),
    CARRY(40, 0, true, false),
    BELLOWS_PUMP(ThermalRules.PUMP_COOLDOWN_TICKS, ThermalRules.PUMP_COOLDOWN_TICKS / 2, false, false),
    TURN_BILLET(8, 4, false, false),
    DRAW(10, 4, false, false),
    PLACE(9, 5, false, false),
    TAKE(9, 4, false, false),
    PLACE_LOW(10, 6, false, false),
    TAKE_LOW(10, 5, false, false),
    STRIKE_LIGHT(9, 4, false, false),
    STRIKE_HEAVY(12, 6, false, false),
    FLIP(8, 4, false, false),
    QUENCH_LOWER(QuenchRules.BOUNDARY_TICKS, QuenchRules.BOUNDARY_TICKS, false, false),
    QUENCH_HOLD(40, 0, true, false),
    QUENCH_LIFT(8, 2, false, false),
    FIT(10, 6, false, false),
    GRIND_ENTER(5, 5, false, true),
    GRIND_LOOP(20, 0, true, true),
    GRIND_EXIT(5, 0, false, true),
    STAMP(8, 4, false, false),
    COLLECT(8, 4, false, false),
    REFUSE(5, 0, false, false),
    COMMIT(8, 4, false, false),
    CANCEL(6, 0, false, false),
    RECYCLE(10, 6, false, false);

    /** Ticks into an ordinary activity, out of it, and out of anything when safety demands (death, a dimension change). */
    public static final int FADE_IN = 3;
    public static final int FADE_OUT = 4;
    public static final int FADE_NOW = 0;

    public final int length;
    public final int contact;
    public final boolean loop;
    public final boolean twoHanded;

    SmithClip(int length, int contact, boolean loop, boolean twoHanded) {
        this.length = length;
        this.contact = contact;
        this.loop = loop;
        this.twoHanded = twoHanded;
    }

    /** The asset name, e.g. {@code strike_light}. */
    public String assetName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public ResourceLocation id(boolean reduced) {
        return ImmersiveSmithing.id(reduced ? assetName() + "_reduced" : assetName());
    }

    /** The sustained pose of standing ready at a station of this kind. */
    public static SmithClip ready(com.otectus.immersivesmithing.work.WorkLeases.Station station) {
        return switch (station) {
            case FORGE -> READY_FORGE;
            case ANVIL -> READY_ANVIL;
            case TROUGH -> READY_TROUGH;
            case GRINDSTONE -> READY_GRINDSTONE;
        };
    }
}
