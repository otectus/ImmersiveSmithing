package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.registry.ModParticles;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/**
 * The demonstrating smith shaping the piece on the anvil, decided at scene time from the real piece: every beat, the next
 * part the rules name is struck (with the anvil's real heat at that part, exactly as the anvil's action applies a blow),
 * or the piece is turned over when that part is on the other face. So the blows shown are always a valid order for the
 * piece actually on the anvil, whatever heat it arrived with. A refused blow is recorded ({@link TutorialExamples}); a run
 * that ends with work left is recorded too. Deterministic in scene time, so replays and chapter jumps repeat it exactly.
 */
final class ShapingRun extends TickingInstruction {
    private final ElementLink<TutorialActorElement> smith;
    private final BlockPos anvil;
    private final int interval;
    private final String lesson;
    private int elapsed;
    private int pendingOp = -2;
    private int pendingAt = -1;

    ShapingRun(boolean blocking, int ticks, ElementLink<TutorialActorElement> smith, BlockPos anvil, int interval, String lesson) {
        super(blocking, ticks);
        this.smith = smith;
        this.anvil = anvil;
        this.interval = Math.max(SmithClip.STRIKE_LIGHT.length + 1, interval);
        this.lesson = lesson;
    }

    @Override
    public void reset(PonderScene scene) {
        super.reset(scene);
        elapsed = 0;
        pendingOp = -2;
        pendingAt = -1;
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        if (!(scene.getWorld().getBlockEntity(anvil) instanceof SmithsAnvilBlockEntity station)) return;
        if (pendingAt == elapsed) apply(scene, station);
        if (elapsed > 0 && elapsed % interval == 0 && pendingAt < elapsed) decide(scene, station);
        elapsed++;
        if (remainingTicks <= 0) finish(station);
    }

    private void decide(PonderScene scene, SmithsAnvilBlockEntity station) {
        WorkpieceData piece = station.workpiece();
        if (piece == null || !piece.stage().shapeable() || piece.process().allComplete()) return;
        ProcessState p = piece.process();
        int op = ShapingRules.nextOperation(p);
        if (op < 0) return;
        TutorialActorElement actor = scene.resolve(smith);
        if (!p.profile.operations().get(op).face().matches(p.flipped)) {
            if (actor != null) actor.play(SmithClip.FLIP, InteractionHand.OFF_HAND, scene.getCurrentTime());
            pendingOp = -1;
            pendingAt = elapsed + SmithClip.FLIP.contact;
        } else {
            if (actor != null) actor.play(SmithClip.STRIKE_LIGHT, InteractionHand.MAIN_HAND, scene.getCurrentTime());
            pendingOp = op;
            pendingAt = elapsed + SmithClip.STRIKE_LIGHT.contact;
        }
    }

    private void apply(PonderScene scene, SmithsAnvilBlockEntity station) {
        WorkpieceData piece = station.workpiece();
        if (piece == null) return;
        if (pendingOp == -1) {
            station.replaceWorkpiece(TutorialExamples.flipped(piece));
            return;
        }
        ProcessState next = piece.process().copy();
        int heat = station.currentHeat()[next.profile.operations().get(pendingOp).zone()];
        ShapingRules.StrikeResult result = ShapingRules.strike(next, pendingOp, ShapingRules.Strength.NORMAL, heat);
        if (result.outcome() != ShapingRules.Outcome.ACCEPTED) {
            TutorialExamples.refused("a blow in " + lesson + " gave " + result.outcome() + " at heat " + heat);
        }
        if (result.outcome().changed()) station.replaceWorkpiece(piece.withProcess(next));
        Vec3 at = StationLayout.toWorld(anvil, SceneKit.FACING, StationLayout.ANVIL_WORK_CENTER);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + elapsed * 0.7;
            scene.getWorld().addParticle(ModParticles.SPARK.get(), at.x, at.y + 0.06, at.z, Math.cos(a) * 0.06, 0.12, Math.sin(a) * 0.06);
        }
    }

    private void finish(SmithsAnvilBlockEntity station) {
        WorkpieceData piece = station.workpiece();
        if (piece != null && piece.stage().shapeable() && !piece.process().allComplete()) {
            TutorialExamples.refused("the shaping run in " + lesson + " ended with work left");
        }
    }
}
