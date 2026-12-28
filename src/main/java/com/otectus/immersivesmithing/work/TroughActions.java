package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.advancement.ModAdvancements;
import com.otectus.immersivesmithing.api.event.ItemSmithedEvent;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.quality.SigningService;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.registry.ModSounds;
import com.otectus.immersivesmithing.util.Feedback;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * Trough work: lowering a shaped piece, and lifting it once the hiss has subsided. A piece with components to fit comes
 * out cooled and goes to the anvil; a piece without them (or one forged before 1.3.0) is completed as it is lifted.
 */
public final class TroughActions {

    /** Right-click (main hand) on the trough. */
    public static void use(ServerPlayer player, SmithsTroughBlockEntity trough, InteractionHand hand, ItemStack held) {
        if (held.is(Items.WATER_BUCKET)) {
            if (!trough.canAcceptBucket()) {
                Feedback.fail(player, "trough_full");
                return;
            }
            trough.addBucket();
            if (!player.getAbilities().instabuild) player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
            player.level().playSound(null, trough.getBlockPos(), ModSounds.TROUGH_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return;
        }
        if (held.is(Items.BUCKET)) {
            if (trough.takeBucket()) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.WATER_BUCKET)));
                player.level().playSound(null, trough.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                Feedback.fail(player, "trough_not_enough_water");
            }
            return;
        }
        if (held.getItem() instanceof SmithingTongsItem) {
            if (WorkpieceCodec.isHolding(held)) lower(player, trough, hand);
            else if (trough.occupied()) lift(player, trough, hand);
            else Feedback.fail(player, "nothing_to_quench");
            return;
        }
        if (held.is(ModItems.HOT_WORKPIECE.get())) {
            Feedback.fail(player, "use_tongs_to_quench");
            return;
        }
        if (held.isEmpty()) {
            if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().getItem() instanceof SmithingTongsItem) {
                ItemStack offhand = player.getOffhandItem();
                if (WorkpieceCodec.isHolding(offhand) && !trough.occupied()) {
                    lower(player, trough, InteractionHand.OFF_HAND);
                    return;
                }
                if (!WorkpieceCodec.isHolding(offhand) && trough.occupied()) {
                    lift(player, trough, InteractionHand.OFF_HAND);
                    return;
                }
            }
            WorkpieceData piece = trough.quenchPiece();
            if (piece != null && trough.immersed()) {
                int progress = QuenchRules.progress(piece.process(), trough.quenchDuration());
                Feedback.info(player, progress >= 1000 ? "quench_ready_to_lift" : "quench_in_progress", Math.min(100, progress / 10));
            } else {
                Feedback.info(player, "trough_status", trough.quenchesLeft());
            }
            return;
        }
        Feedback.fail(player, "trough_only_workpieces");
    }

    /** Lowers the piece in the tongs: the trough takes it and reserves the water; immersion begins after the lowering. */
    public static void lower(ServerPlayer player, SmithsTroughBlockEntity trough, @Nullable InteractionHand preferred) {
        WorkpieceTransfer.Result moved = WorkpieceTransfer.lowerIntoTrough(player, trough, preferred);
        if (!moved.ok()) {
            switch (moved.status()) {
                case NO_SOURCE -> Feedback.fail(player, "nothing_to_quench");
                case STACKED_SOURCE -> Feedback.fail(player, "stacked_tongs");
                case UNREADABLE_SOURCE -> Feedback.fail(player, "workpiece_unreadable");
                case WRONG_STAGE_QUENCHED -> {
                    InteractionHand h = WorkpieceTransfer.resolveLoadedHolder(player, preferred, false);
                    boolean fitting = h != null && WorkpieceCodec.getHeld(player.getItemInHand(h))
                            .map(w -> w.process().needsFitting()).orElse(true);
                    Feedback.fail(player, fitting ? "already_quenched" : "workpiece_to_trough");
                }
                case WRONG_STAGE_UNSHAPED -> Feedback.fail(player, "hammer_first");
                case TOO_COLD_FOR_QUENCH -> Feedback.fail(player, "reheat_before_quench");
                case DESTINATION_OCCUPIED -> Feedback.fail(player, "trough_busy");
                case TROUGH_NO_WATER -> Feedback.fail(player, "trough_empty");
                default -> { }
            }
            return;
        }
        WorkpieceData piece = moved.piece();
        InteractionHand hand = moved.hand() != null ? moved.hand() : InteractionHand.MAIN_HAND;
        ServerLevel level = player.serverLevel();
        WorkEvents.send(level, trough.getBlockPos(), WorkEvents.LOWER, player, hand, 0, StationLayout.TROUGH_CENTER, 1F, 0, piece.id());
        Feedback.info(player, "lowering");
    }

    /**
     * Lifts the piece out with empty tongs. Before the immersion boundary it comes out as it went in (water released);
     * a quench lifted before the hiss subsides keeps its progress and can be lowered again; a finished quench finalizes the
     * forge score once and either completes the piece or leaves it cooled for fitting.
     */
    public static void lift(ServerPlayer player, SmithsTroughBlockEntity trough, @Nullable InteractionHand preferred) {
        WorkpieceTransfer.PreparedLift prep = WorkpieceTransfer.beginLiftFromTrough(player, trough, preferred);
        if (!prep.ok()) {
            switch (prep.status()) {
                case EMPTY_TONGS_NEEDED -> Feedback.fail(player, "empty_tongs_needed");
                case UNREADABLE_DESTINATION -> Feedback.fail(player, "workpiece_unreadable");
                case INVENTORY_FULL -> Feedback.fail(player, "inventory_full_collect");
                case DESTINATION_EMPTY -> Feedback.fail(player, "nothing_to_quench");
                default -> { }
            }
            return;
        }
        InteractionHand hand = prep.hand();
        int duration = prep.duration();
        boolean wasImmersed = prep.wasImmersed();
        WorkpieceData piece = prep.piece();
        ServerLevel level = player.serverLevel();
        ProcessState p = piece.process();
        if (!wasImmersed || !QuenchRules.done(p, duration)) {
            if (!WorkpieceTransfer.writeIntoEmptyTongs(player, hand, piece)) {
                ItemStack fallback = new ItemStack(ModItems.HOT_WORKPIECE.get());
                WorkpieceCodec.setHeld(fallback, piece);
                Containers.dropItemStack(player.level(), trough.getBlockPos().getX() + 0.5, trough.getBlockPos().getY() + 1.0,
                        trough.getBlockPos().getZ() + 0.5, fallback);
            }
            WorkpieceTransfer.commitSync(player, trough);
            WorkpieceTransfer.log("liftFromTrough", piece, "trough", "tongs." + hand.name(), wasImmersed ? "early" : "cancelled");
            WorkEvents.send(level, trough.getBlockPos(), WorkEvents.LIFT, player, hand, 0, StationLayout.TROUGH_CENTER, 0F, 0, piece.id());
            Feedback.info(player, wasImmersed ? "lifted_early" : "lowering_cancelled");
            return;
        }
        ProcessState next = p.copy();
        next.quenchControl = QuenchRules.control(next, duration);
        int forge = WorkQuality.forgeScore(next, piece.forgeScore(), ServerConfig.get(ServerConfig.WORK_HEAT_WEIGHT));
        int anvil = piece.anvilScore() >= 0 ? piece.anvilScore() : WorkQuality.anvilScore(next, piece.anvilScore());
        boolean faulty = piece.faulty() || next.burnt;
        next.stage = WorkStage.COOLED;
        next.revision++;
        WorkpieceData cooled = piece.withScores(forge, anvil, faulty, next);
        ModAdvancements.award(player, ModAdvancements.HISS);
        level.playSound(null, trough.getBlockPos(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.4F);
        if (next.needsFitting()) {
            if (!WorkpieceTransfer.writeIntoEmptyTongs(player, hand, cooled)) {
                ItemStack fallback = new ItemStack(ModItems.HOT_WORKPIECE.get());
                WorkpieceCodec.setHeld(fallback, cooled);
                Containers.dropItemStack(player.level(), trough.getBlockPos().getX() + 0.5, trough.getBlockPos().getY() + 1.0,
                        trough.getBlockPos().getZ() + 0.5, fallback);
            }
            WorkpieceTransfer.commitSync(player, trough);
            WorkpieceTransfer.log("liftFromTrough", cooled, "trough", "tongs." + hand.name(), "quenched_for_fitting");
            WorkEvents.send(level, trough.getBlockPos(), WorkEvents.LIFT, player, hand, 0, StationLayout.TROUGH_CENTER, 1F, 0, piece.id());
            Feedback.info(player, "quenched_fit_next", cooled.target().getHoverName());
            return;
        }
        ItemStack tongs = player.getItemInHand(hand);
        ItemStack result = SmithingCompletionService.complete(player, cooled, trough.getBlockPos(), ItemSmithedEvent.Station.TROUGH);
        ItemStack finished = result.copy();
        if (!player.getInventory().add(result) && !result.isEmpty()) {
            Containers.dropItemStack(player.level(), trough.getBlockPos().getX() + 0.5, trough.getBlockPos().getY() + 1.0,
                    trough.getBlockPos().getZ() + 0.5, result);
        }
        // One wear per completed cycle. The tongs are empty now, so wear can safely break them.
        InteractionHand used = hand;
        tongs.hurtAndBreak(1, player, pl -> pl.broadcastBreakEvent(used));
        WorkpieceTransfer.commitSync(player, trough);
        WorkpieceTransfer.log("liftFromTrough", cooled, "trough", "finished." + finished.getItem(), "completed");
        QualityData quality = QualityData.get(finished).orElse(null);
        WorkEvents.send(level, trough.getBlockPos(), WorkEvents.COMPLETE, player, hand, 0, StationLayout.TROUGH_CENTER, 1F,
                quality != null ? quality.quality().ordinal() : 0, piece.id());
        Feedback.info(player, "quenched", quality != null ? quality.quality().displayName() : Component.empty());
        if (ServerConfig.get(ServerConfig.OPEN_SIGNING_AFTER_QUENCH)) {
            int slot = player.getInventory().findSlotMatchingItem(finished);
            if (slot >= 0) SigningService.open(player, slot, null);
        } else if (SigningService.canSign(finished, player)) {
            Feedback.info(player, "engrave_later");
        }
    }

    private TroughActions() {}
}
