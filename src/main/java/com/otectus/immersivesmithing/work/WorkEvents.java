package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.item.SmithingHammerItem;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Semantic station events for everyone tracking the chunk. Each carries the contact point in station-local coordinates
 * (or, for anvil work, the canonical point on the piece), so every client draws the sound, sparks, material change and
 * body motion of one accepted action at the same place, at most once.
 *
 * <p>Since protocol 8 every event also names where it happened (dimension, station instance), who did it (entity id and
 * UUID) with which hand, which piece it concerned, the server's game time, and a <b>serial</b> that is unique for the
 * server's run: clients deduplicate on it, never on the acting client's sequence number (many events use sequence 0, and
 * one blow can produce two legitimate events, {@code STRIKE} and {@code SHAPED}). Events are presentation only: nothing a
 * client does with them changes the work.</p>
 */
public final class WorkEvents {
    public static final int STRIKE = 0;
    public static final int REFUSED = 1;
    public static final int PUMP = 2;
    public static final int TURN = 3;
    public static final int DRAW = 4;
    public static final int PLACE = 5;
    public static final int TAKE = 6;
    public static final int FLIP = 7;
    public static final int FIT = 8;
    public static final int COMPLETE = 9;
    public static final int LOWER = 10;
    public static final int LIFT = 11;
    public static final int GRIND = 12;
    public static final int STAMP = 13;
    public static final int RECYCLE = 14;
    public static final int COMMIT = 15;
    public static final int CANCEL = 16;
    public static final int COLLECT = 17;
    public static final int SHAPED = 18;
    public static final int REFINED = 19;
    /** Event types are 0..TYPE_COUNT-1; anything else is refused when decoded. */
    public static final int TYPE_COUNT = 20;

    /** The acting hand as sent: the main hand, the off hand, or both/none (two-handed work, the grindstone). */
    public static final int HAND_MAIN = 0;
    public static final int HAND_OFF = 1;
    public static final int HAND_NONE = 2;

    /** The bit of a strike's {@code data} that marks a heavy blow; bits 0-3 are the outcome, 4-11 the operation. */
    public static final int HEAVY_BIT = 1 << 12;

    private static final AtomicLong SERIAL = new AtomicLong();
    @Nullable
    private static volatile Consumer<WorkEventPacket> testSink;

    public static boolean validType(int type) {
        return type >= 0 && type < TYPE_COUNT;
    }

    /**
     * Sends one presentation event to the players tracking the station. {@code sequence} is the client intent the event
     * answers; an action reached any other way (ordinary block use, automation) passes a negative number and is sent as 0,
     * "no intent" (client intents start at 1), so every event decodes as valid.
     */
    public static void send(ServerLevel level, BlockPos pos, int type, @Nullable Player actor, @Nullable InteractionHand hand,
                            int sequence, float x, float y, float z, float strength, int data, @Nullable UUID piece) {
        BlockEntity be = level.getBlockEntity(pos);
        WorkEventPacket packet = new WorkEventPacket(level.dimension().location(), pos.immutable(),
                com.otectus.immersivesmithing.work.SmithingActionService.instanceOf(be), SERIAL.incrementAndGet(), type,
                actor != null ? actor.getId() : -1, actor != null ? actor.getUUID() : null, handId(hand), Math.max(0, sequence), x, y, z,
                strength, data, piece != null ? pieceKey(piece) : pieceKey(be), level.getGameTime());
        Consumer<WorkEventPacket> sink = testSink;
        if (sink != null) sink.accept(packet);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(pos)), packet);
    }

    public static void send(ServerLevel level, BlockPos pos, int type, @Nullable Player actor, @Nullable InteractionHand hand,
                            int sequence, Vec3 local, float strength, int data) {
        send(level, pos, type, actor, hand, sequence, (float) local.x, (float) local.y, (float) local.z, strength, data, null);
    }

    public static void send(ServerLevel level, BlockPos pos, int type, @Nullable Player actor, @Nullable InteractionHand hand,
                            int sequence, Vec3 local, float strength, int data, @Nullable UUID piece) {
        send(level, pos, type, actor, hand, sequence, (float) local.x, (float) local.y, (float) local.z, strength, data, piece);
    }

    public static int handId(@Nullable InteractionHand hand) {
        return hand == null ? HAND_NONE : hand == InteractionHand.MAIN_HAND ? HAND_MAIN : HAND_OFF;
    }

    @Nullable
    public static InteractionHand hand(int id) {
        return id == HAND_MAIN ? InteractionHand.MAIN_HAND : id == HAND_OFF ? InteractionHand.OFF_HAND : null;
    }

    /** The arm a hand is on for this player (the main hand is on their main arm). */
    public static HumanoidArm arm(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /** The hand holding a matching stack, main hand first, or {@code fallback}. */
    @Nullable
    public static InteractionHand holding(Player player, Predicate<ItemStack> wanted, @Nullable InteractionHand fallback) {
        for (InteractionHand hand : InteractionHand.values()) if (wanted.test(player.getItemInHand(hand))) return hand;
        return fallback;
    }

    /** The hand with tongs, the hand with a hammer, or the empty hand; used where an action names no hand of its own. */
    public static InteractionHand tongsHand(Player player) {
        InteractionHand hand = holding(player, s -> s.getItem() instanceof SmithingTongsItem, null);
        return hand != null ? hand : InteractionHand.MAIN_HAND;
    }

    public static InteractionHand hammerHand(Player player) {
        InteractionHand hand = holding(player, s -> s.getItem() instanceof SmithingHammerItem, null);
        return hand != null ? hand : tongsHand(player);
    }

    /** The hand free of smithing tools (the one that pumps, fits and collects), the main hand when both are free. */
    public static InteractionHand freeHand(Player player) {
        boolean mainBusy = isTool(player.getMainHandItem());
        boolean offBusy = isTool(player.getOffhandItem());
        if (mainBusy && !offBusy) return InteractionHand.OFF_HAND;
        return InteractionHand.MAIN_HAND;
    }

    /**
     * The hand on the side of a target (the bellows' handle on the forge's flank), unless that hand holds a smithing tool,
     * in which case the other one: the free hand nearest the work.
     */
    public static InteractionHand handToward(Player player, Vec3 target) {
        double yaw = Math.toRadians(player.yBodyRot);
        // The player's right in world space for a body yaw (0 = facing +z).
        double rightX = -Math.cos(yaw), rightZ = -Math.sin(yaw);
        double side = (target.x - player.getX()) * rightX + (target.z - player.getZ()) * rightZ;
        HumanoidArm arm = side >= 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (isTool(player.getItemInHand(hand))) hand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return hand;
    }

    /** The hand that turns a piece over: the tongs hand, else the hammer hand. */
    public static InteractionHand flipHand(Player player) {
        InteractionHand hand = holding(player, s -> s.getItem() instanceof SmithingTongsItem, null);
        return hand != null ? hand : hammerHand(player);
    }

    private static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof SmithingTongsItem || stack.getItem() instanceof SmithingHammerItem;
    }

    /** A short, stable key of a piece or job identity ({@code 0} = none); presentation only, never saved. */
    public static int pieceKey(@Nullable UUID id) {
        if (id == null) return 0;
        long bits = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
        int key = (int) (bits ^ (bits >>> 32));
        return key == 0 ? 1 : key;
    }

    /** The piece or job now at a station, as a key. */
    public static int pieceKey(@Nullable BlockEntity be) {
        if (be instanceof SmithsForgeBlockEntity forge) {
            if (forge.job() != null) return pieceKey(forge.job().id);
            WorkpieceData rest = forge.rest();
            return rest != null ? pieceKey(rest.id()) : 0;
        }
        if (be instanceof SmithsAnvilBlockEntity anvil) return anvil.workpiece() != null ? pieceKey(anvil.workpiece().id()) : 0;
        if (be instanceof SmithsTroughBlockEntity trough) return trough.quenchPiece() != null ? pieceKey(trough.quenchPiece().id()) : 0;
        return 0;
    }

    /** GameTests observe the events a real action emits. Server side only; null removes the sink. */
    public static void setTestSink(@Nullable Consumer<WorkEventPacket> sink) {
        testSink = sink;
    }

    private WorkEvents() {}
}
