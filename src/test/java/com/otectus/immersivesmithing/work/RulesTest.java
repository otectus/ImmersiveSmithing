package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {

    private static ProcessProfile twoStepProfile() {
        var draw = new ProcessProfile.Operation(
                "draw", "blade", ProcessProfile.Kind.DRAW, 100, 1,
                ProcessProfile.Face.FRONT, 0F, 1F, -0.5F, 0.5F, List.of());
        var finish = new ProcessProfile.Operation(
                "finish", "edge", ProcessProfile.Kind.FINISH, 100, 1,
                ProcessProfile.Face.BACK, 0F, 1F, -0.5F, 0.5F, List.of("draw"));
        return new ProcessProfile(
                ImmersiveSmithing.id("test_blade"),
                ImmersiveSmithing.id("test_blade"),
                ThermalProfile.DEFAULT,
                List.of(draw, finish),
                40,
                10,
                List.of(),
                List.of()
        );
    }

    @Test
    void thermalRulesFollowBandsAndExponentialCooling() {
        ThermalProfile p = ThermalProfile.DEFAULT;
        assertEquals(0, ThermalRules.fireTarget(false, 500));
        assertEquals(ThermalRules.FIRE_BASE, ThermalRules.fireTarget(true, 0));
        assertEquals(ThermalRules.FIRE_MAX, ThermalRules.fireTarget(true, ThermalRules.AIR_MAX));

        assertEquals(0, ThermalRules.heatQuality(p.workableMin() - 1, p));
        assertEquals(1000, ThermalRules.heatQuality(p.optimalMin(), p));
        assertEquals(1000, ThermalRules.heatQuality(p.optimalMax(), p));

        int cooled = ThermalRules.cool(7000, 100, p, 1.0);
        assertTrue(cooled < 7000 && cooled > 0);
        assertEquals(0, ThermalRules.cool(0, 100, p, 1.0));

        int evenPrep = ThermalRules.heatPreparation(new int[]{6500, 6500, 6500}, p);
        int unevenPrep = ThermalRules.heatPreparation(new int[]{6500, 5000, 8000}, p);
        assertEquals(1000, evenPrep);
        assertTrue(unevenPrep < evenPrep);
    }

    @Test
    void shapingRulesEnforceFaceOrderHeatAndMarks() {
        ProcessProfile profile = twoStepProfile();
        ProcessState state = ProcessState.fresh(profile, ThermalProfile.DEFAULT, 1000, List.of());

        assertEquals(ShapingRules.Outcome.TOO_COLD,
                ShapingRules.strike(state, 0, ShapingRules.Strength.NORMAL, 1000).outcome());
        assertEquals(ShapingRules.Outcome.WRONG_FACE,
                ShapingRules.strike(state, 1, ShapingRules.Strength.NORMAL, 6500).outcome());

        state.flipped = true;
        assertEquals(ShapingRules.Outcome.NEEDS_PREREQUISITE,
                ShapingRules.strike(state, 1, ShapingRules.Strength.NORMAL, 6500).outcome());
        state.flipped = false;

        ShapingRules.StrikeResult first = ShapingRules.strike(state, 0, ShapingRules.Strength.NORMAL, 6500);
        assertEquals(ShapingRules.Outcome.ACCEPTED, first.outcome());
        assertFalse(first.finishedOperation(), "Optimal heat gives 87% workFactor (< 100 required on first blow)");
        ShapingRules.StrikeResult finishOp0 = ShapingRules.strike(state, 0, ShapingRules.Strength.NORMAL, 6500);
        assertEquals(ShapingRules.Outcome.ACCEPTED, finishOp0.outcome());
        assertTrue(finishOp0.finishedOperation());
        assertFalse(finishOp0.finishedAll());
        assertEquals(WorkStage.SHAPING, state.stage);

        state.flipped = true;
        ShapingRules.StrikeResult secondA = ShapingRules.strike(state, 1, ShapingRules.Strength.HEAVY, 6500);
        ShapingRules.StrikeResult secondB = ShapingRules.strike(state, 1, ShapingRules.Strength.HEAVY, 6500);
        assertEquals(ShapingRules.Outcome.ACCEPTED, secondB.outcome());
        assertTrue(secondB.finishedAll());
        assertEquals(WorkStage.SHAPED, state.stage);
        assertTrue(state.marks[1] > 0, "Heavy blow on FINISH operation should leave tool marks");
    }

    @Test
    void quenchRulesComputeDurationAndPenalties() {
        ProcessState state = ProcessState.fresh(twoStepProfile(), ThermalProfile.DEFAULT, 1000, List.of());
        int duration = QuenchRules.duration(state, 1.0);
        assertEquals(40, duration);

        state.dips = 1;
        state.quenchTicks = duration;
        assertTrue(QuenchRules.done(state, duration));
        assertEquals(1000, QuenchRules.control(state, duration));

        state.dips = 3;
        state.quenchTicks = duration * 4;
        int penalized = QuenchRules.control(state, duration);
        assertTrue(penalized < 1000 - QuenchRules.DIP_PENALTY);
    }
}
