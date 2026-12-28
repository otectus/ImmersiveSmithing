package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.item.SmithingToolItem;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.util.InventoryRoom;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Single authoritative server-side transfer boundary for every workpiece move across tongs, {@code HotWorkpieceItem}
 * stacks, the Smith's Forge (billet draw, reheat rest, deliberate recycle), the Smith's Anvil, and the Smith's Trough.
 *
 * <p>Invariants enforced at every transition:</p>
 * <ul>
 *   <li>A concrete source/destination hand is resolved once against the live {@link ServerPlayer} inventory. When an
 *       explicit {@code preferred} hand is given, the opposite hand is never silently substituted.</li>
 *   <li>Destination capacity and stage eligibility are verified before mutating the source, and stacked tongs
 *       ({@code count > 1}) are split or refused before taking a piece so a single {@link WorkpieceData#id()} can never
 *       multiply across a stack.</li>
 *   <li>Authoritative inventory and station sync run only after both sides hold their final state; denied or stale
 *       requests resync the player's inventory and station without altering ownership.</li>
 * </ul>
 */
public final class WorkpieceTransfer {

    public enum Status {
        OK,
        NO_SOURCE,
        EMPTY_TONGS_NEEDED,
        UNREADABLE_SOURCE,
        UNREADABLE_DESTINATION,
        DESTINATION_OCCUPIED,
        DESTINATION_EMPTY,
        WRONG_STAGE_QUENCHING,
        WRONG_STAGE_QUENCHED,
        WRONG_STAGE_UNSHAPED,
        TOO_COLD_FOR_QUENCH,
        TROUGH_NO_WATER,
        NOT_ENOUGH_METAL,
        INVENTORY_FULL,
        LEASE_DENIED,
        STACKED_SOURCE
    }

    public record Result(Status status, @Nullable WorkpieceData piece, @Nullable InteractionHand hand) {
        public boolean ok() {
            return status == Status.OK && piece != null;
        }

        static Result fail(Status status) {
            return new Result(status, null, null);
        }
    }

    public record PreparedLift(Status status, @Nullable InteractionHand hand, boolean wasImmersed, int duration,
                               @Nullable WorkpieceData piece) {
        public boolean ok() {
            return status == Status.OK && hand != null && piece != null;
        }
    }

    /** Resolves an empty-tongs hand: strictly {@code preferred} when non-null, otherwise main hand then offhand. */
    @Nullable
    public static InteractionHand resolveEmptyTongs(ServerPlayer player, @Nullable InteractionHand preferred) {
        if (preferred != null) {
            return isEmptyTongs(player.getItemInHand(preferred)) ? preferred : null;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            if (isEmptyTongs(player.getItemInHand(hand))) return hand;
        }
        return null;
    }

    /** Resolves a loaded-holder hand (tongs or Hot Workpiece if {@code allowHotItem}): strictly {@code preferred} when non-null. */
    @Nullable
    public static InteractionHand resolveLoadedHolder(ServerPlayer player, @Nullable InteractionHand preferred, boolean allowHotItem) {
        if (preferred != null) {
            ItemStack stack = player.getItemInHand(preferred);
            return isLoadedHolder(stack, allowHotItem) ? preferred : null;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SmithingTongsItem && WorkpieceCodec.isHolding(stack)) return hand;
        }
        if (allowHotItem) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.is(ModItems.HOT_WORKPIECE.get()) && WorkpieceCodec.isHolding(stack)) return hand;
            }
        }
        return null;
    }

    public static boolean isEmptyTongs(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof SmithingTongsItem && !WorkpieceCodec.isHolding(stack);
    }

    private static boolean isLoadedHolder(ItemStack stack, boolean allowHotItem) {
        if (stack.isEmpty() || !WorkpieceCodec.isHolding(stack)) return false;
        if (stack.getItem() instanceof SmithingTongsItem) return true;
        return allowHotItem && stack.is(ModItems.HOT_WORKPIECE.get());
    }

    /** Whether {@code hand} can receive one held workpiece without duplicating across a stacked tongs item. */
    private static boolean canWriteSingleTongs(ServerPlayer player, InteractionHand hand) {
        ItemStack tongs = player.getItemInHand(hand);
        if (!isEmptyTongs(tongs)) return false;
        if (tongs.getCount() == 1) return true;
        ItemStack remainder = tongs.copyWithCount(tongs.getCount() - 1);
        return InventoryRoom.room(player.getInventory(), remainder) >= remainder.getCount();
    }

    /** Writes {@code piece} into {@code hand}'s empty tongs, splitting a multi-count tongs stack safely if needed. */
    public static boolean writeIntoEmptyTongs(ServerPlayer player, InteractionHand hand, WorkpieceData piece) {
        ItemStack tongs = player.getItemInHand(hand);
        if (!isEmptyTongs(tongs)) return false;
        if (tongs.getCount() == 1) {
            WorkpieceCodec.setHeld(tongs, piece);
            return true;
        }
        ItemStack remainder = tongs.copyWithCount(tongs.getCount() - 1);
        if (InventoryRoom.room(player.getInventory(), remainder) < remainder.getCount()) return false;
        ItemStack single = tongs.copyWithCount(1);
        WorkpieceCodec.setHeld(single, piece);
        player.setItemInHand(hand, single);
        if (!player.getInventory().add(remainder) && !remainder.isEmpty()) {
            Containers.dropItemStack(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), remainder);
        }
        return true;
    }

    /** Draws a ready billet from the forge tray into empty tongs. */
    public static Result drawBillet(ServerPlayer player, SmithsForgeBlockEntity forge, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        InteractionHand hand = resolveEmptyTongs(player, preferred);
        if (hand == null) {
            resync(player, forge);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        if (!canWriteSingleTongs(player, hand)) {
            resync(player, forge);
            return Result.fail(Status.INVENTORY_FULL);
        }
        WorkpieceData piece = forge.drawJob();
        if (piece == null) {
            resync(player, forge);
            return Result.fail(Status.NOT_ENOUGH_METAL);
        }
        if (!writeIntoEmptyTongs(player, hand, piece)) {
            // Safe single-copy fallback if hand changed mid-call: never drop AND keep.
            dropOneHotWorkpiece(player, forge.getBlockPos().getX() + 0.5, forge.getBlockPos().getY() + 1.0, forge.getBlockPos().getZ() + 0.5, piece);
            commitSync(player, forge);
            log("drawBillet", piece, "forge.tray", "world.recovery", "hand mutated during draw; recovered 1 HotWorkpiece");
            return new Result(Status.OK, piece, hand);
        }
        ItemStack tongs = player.getItemInHand(hand);
        if (!player.getAbilities().instabuild) SmithingToolItem.wearWithoutBreaking(tongs);
        commitSync(player, forge);
        log("drawBillet", piece, "forge.tray", "tongs." + hand.name(), "ok");
        return new Result(Status.OK, piece, hand);
    }

    /** Places a carried workpiece from tongs onto the forge's reheat rest. */
    public static Result placeOnRest(ServerPlayer player, SmithsForgeBlockEntity forge, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        InteractionHand hand = resolveLoadedHolder(player, preferred, false);
        if (hand == null) {
            resync(player, forge);
            return Result.fail(Status.NO_SOURCE);
        }
        ItemStack tongs = player.getItemInHand(hand);
        if (tongs.getCount() != 1) {
            resync(player, forge);
            return Result.fail(Status.STACKED_SOURCE);
        }
        WorkpieceData piece = WorkpieceCodec.getHeld(tongs).orElse(null);
        if (piece == null) {
            resync(player, forge);
            return Result.fail(Status.UNREADABLE_SOURCE);
        }
        WorkStage stage = piece.stage();
        if (stage == WorkStage.QUENCHING) {
            resync(player, forge);
            return Result.fail(Status.WRONG_STAGE_QUENCHING);
        }
        if (stage.quenched()) {
            resync(player, forge);
            return Result.fail(Status.WRONG_STAGE_QUENCHED);
        }
        if (forge.restOccupied() || !forge.placeOnRest(piece)) {
            resync(player, forge);
            return Result.fail(Status.DESTINATION_OCCUPIED);
        }
        WorkpieceCodec.clearHeld(tongs);
        commitSync(player, forge);
        log("placeOnRest", piece, "tongs." + hand.name(), "forge.rest", "ok");
        return new Result(Status.OK, piece, hand);
    }

    /** Takes a reheated workpiece from the forge's reheat rest into empty tongs. */
    public static Result takeFromRest(ServerPlayer player, SmithsForgeBlockEntity forge, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        InteractionHand hand = resolveEmptyTongs(player, preferred);
        if (hand == null) {
            resync(player, forge);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        if (forge.rest() == null) {
            resync(player, forge);
            return Result.fail(forge.restOccupied() ? Status.UNREADABLE_DESTINATION : Status.DESTINATION_EMPTY);
        }
        if (!canWriteSingleTongs(player, hand)) {
            resync(player, forge);
            return Result.fail(Status.INVENTORY_FULL);
        }
        WorkpieceData piece = forge.takeFromRest();
        if (piece == null) {
            resync(player, forge);
            return Result.fail(Status.DESTINATION_EMPTY);
        }
        if (!writeIntoEmptyTongs(player, hand, piece)) {
            if (!forge.placeOnRest(piece)) {
                dropOneHotWorkpiece(player, forge.getBlockPos().getX() + 0.5, forge.getBlockPos().getY() + 0.6, forge.getBlockPos().getZ() + 0.5, piece);
            }
            commitSync(player, forge);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        commitSync(player, forge);
        log("takeFromRest", piece, "forge.rest", "tongs." + hand.name(), "ok");
        return new Result(Status.OK, piece, hand);
    }

    /** Places a carried workpiece (from tongs or a single Hot Workpiece item) onto an unoccupied Smith's Anvil. */
    public static Result placeOnAnvil(ServerPlayer player, SmithsAnvilBlockEntity anvil, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        if (anvil.isOccupied()) {
            resync(player, anvil);
            return Result.fail(Status.DESTINATION_OCCUPIED);
        }
        InteractionHand hand = resolveLoadedHolder(player, preferred, true);
        if (hand == null) {
            resync(player, anvil);
            return Result.fail(Status.NO_SOURCE);
        }
        ItemStack holder = player.getItemInHand(hand);
        boolean hotItem = holder.is(ModItems.HOT_WORKPIECE.get());
        if (!hotItem && holder.getCount() != 1) {
            resync(player, anvil);
            return Result.fail(Status.STACKED_SOURCE);
        }
        if (WorkLeases.acquire(player, anvil.getBlockPos(), WorkLeases.Station.ANVIL, false) == null) {
            resync(player, anvil);
            return Result.fail(Status.LEASE_DENIED);
        }
        WorkpieceData piece = WorkpieceCodec.getHeld(holder).orElse(null);
        if (piece == null) {
            resync(player, anvil);
            return Result.fail(Status.UNREADABLE_SOURCE);
        }
        if (!anvil.placeWorkpiece(piece)) {
            resync(player, anvil);
            return Result.fail(Status.DESTINATION_OCCUPIED);
        }
        if (hotItem) holder.shrink(1);
        else WorkpieceCodec.clearHeld(holder);
        commitSync(player, anvil);
        log("placeOnAnvil", piece, (hotItem ? "hotItem." : "tongs.") + hand.name(), "anvil", "ok");
        return new Result(Status.OK, piece, hand);
    }

    /** Lifts a workpiece off the Smith's Anvil into empty tongs. */
    public static Result takeFromAnvil(ServerPlayer player, SmithsAnvilBlockEntity anvil, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        InteractionHand hand = resolveEmptyTongs(player, preferred);
        if (hand == null) {
            resync(player, anvil);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        if (anvil.workpiece() == null) {
            resync(player, anvil);
            return Result.fail(anvil.hasUnreadablePiece() ? Status.UNREADABLE_DESTINATION : Status.DESTINATION_EMPTY);
        }
        if (!canWriteSingleTongs(player, hand)) {
            resync(player, anvil);
            return Result.fail(Status.INVENTORY_FULL);
        }
        if (WorkLeases.acquire(player, anvil.getBlockPos(), WorkLeases.Station.ANVIL, false) == null) {
            resync(player, anvil);
            return Result.fail(Status.LEASE_DENIED);
        }
        WorkpieceData piece = anvil.takeWorkpiece();
        if (piece == null) {
            resync(player, anvil);
            return Result.fail(Status.DESTINATION_EMPTY);
        }
        if (!writeIntoEmptyTongs(player, hand, piece)) {
            if (!anvil.placeWorkpiece(piece)) {
                dropOneHotWorkpiece(player, anvil.getBlockPos().getX() + 0.5, anvil.getBlockPos().getY() + 1.0, anvil.getBlockPos().getZ() + 0.5, piece);
            }
            commitSync(player, anvil);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        commitSync(player, anvil);
        log("takeFromAnvil", piece, "anvil", "tongs." + hand.name(), "ok");
        return new Result(Status.OK, piece, hand);
    }

    /** Lowers a shaped workpiece from tongs into the Smith's Trough. */
    public static Result lowerIntoTrough(ServerPlayer player, SmithsTroughBlockEntity trough, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        InteractionHand hand = resolveLoadedHolder(player, preferred, false);
        if (hand == null) {
            resync(player, trough);
            return Result.fail(Status.NO_SOURCE);
        }
        ItemStack tongs = player.getItemInHand(hand);
        if (tongs.getCount() != 1) {
            resync(player, trough);
            return Result.fail(Status.STACKED_SOURCE);
        }
        WorkpieceData piece = WorkpieceCodec.getHeld(tongs).orElse(null);
        if (piece == null) {
            resync(player, trough);
            return Result.fail(Status.UNREADABLE_SOURCE);
        }
        ProcessState p = piece.process();
        if (p.stage.quenched()) {
            resync(player, trough);
            return Result.fail(Status.WRONG_STAGE_QUENCHED);
        }
        if (p.stage != WorkStage.QUENCHING && !p.allComplete()) {
            resync(player, trough);
            return Result.fail(Status.WRONG_STAGE_UNSHAPED);
        }
        if (p.stage != WorkStage.QUENCHING && !p.thermal.workable(ThermalRules.mean(p.heat))) {
            resync(player, trough);
            return Result.fail(Status.TOO_COLD_FOR_QUENCH);
        }
        if (trough.occupied()) {
            resync(player, trough);
            return Result.fail(Status.DESTINATION_OCCUPIED);
        }
        if (WorkLeases.acquire(player, trough.getBlockPos(), WorkLeases.Station.TROUGH, false) == null) {
            resync(player, trough);
            return Result.fail(Status.LEASE_DENIED);
        }
        if (!trough.lower(piece, player.getUUID())) {
            resync(player, trough);
            return Result.fail(Status.TROUGH_NO_WATER);
        }
        WorkpieceCodec.clearHeld(tongs);
        commitSync(player, trough);
        log("lowerIntoTrough", piece, "tongs." + hand.name(), "trough", "ok");
        return new Result(Status.OK, piece, hand);
    }

    /**
     * Validates empty tongs and lease before extracting a piece from the trough; caller then either writes the cooled/early
     * piece into {@code hand} via {@link #writeIntoEmptyTongs} or completes it into equipment, followed by {@link #commitSync}.
     */
    public static PreparedLift beginLiftFromTrough(ServerPlayer player, SmithsTroughBlockEntity trough, @Nullable InteractionHand preferred) {
        if (!validActor(player)) return new PreparedLift(Status.LEASE_DENIED, null, false, 0, null);
        InteractionHand hand = resolveEmptyTongs(player, preferred);
        if (hand == null) {
            resync(player, trough);
            return new PreparedLift(Status.EMPTY_TONGS_NEEDED, null, false, 0, null);
        }
        if (trough.quenchPiece() == null) {
            resync(player, trough);
            return new PreparedLift(trough.occupied() ? Status.UNREADABLE_DESTINATION : Status.DESTINATION_EMPTY, null, false, 0, null);
        }
        if (!canWriteSingleTongs(player, hand)) {
            resync(player, trough);
            return new PreparedLift(Status.INVENTORY_FULL, null, false, 0, null);
        }
        if (WorkLeases.acquire(player, trough.getBlockPos(), WorkLeases.Station.TROUGH, false) == null) {
            resync(player, trough);
            return new PreparedLift(Status.LEASE_DENIED, null, false, 0, null);
        }
        int duration = trough.quenchDuration();
        boolean wasImmersed = trough.immersed();
        WorkpieceData piece = trough.lift();
        if (piece == null) {
            resync(player, trough);
            return new PreparedLift(Status.DESTINATION_EMPTY, null, false, 0, null);
        }
        return new PreparedLift(Status.OK, hand, wasImmersed, duration, piece);
    }

    /** Picks up one readable Hot Workpiece from the player's inventory into empty tongs in {@code hand}. */
    public static Result pickupHotWorkpiece(ServerPlayer player, InteractionHand hand) {
        if (!validActor(player)) return Result.fail(Status.LEASE_DENIED);
        if (!isEmptyTongs(player.getItemInHand(hand))) return Result.fail(Status.EMPTY_TONGS_NEEDED);
        Inventory inv = player.getInventory();
        int foundSlot = -1;
        WorkpieceData foundData = null;
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack candidate = inv.getItem(slot);
            if (!candidate.is(ModItems.HOT_WORKPIECE.get())) continue;
            WorkpieceData decoded = WorkpieceCodec.getHeld(candidate).orElse(null);
            if (decoded != null) {
                foundSlot = slot;
                foundData = decoded;
                break;
            }
        }
        if (foundSlot < 0 || foundData == null) return Result.fail(Status.NO_SOURCE);
        if (!canWriteSingleTongs(player, hand)) {
            resync(player, null);
            return Result.fail(Status.INVENTORY_FULL);
        }
        ItemStack candidate = inv.getItem(foundSlot);
        candidate.shrink(1);
        if (!writeIntoEmptyTongs(player, hand, foundData)) {
            ItemStack restored = new ItemStack(ModItems.HOT_WORKPIECE.get());
            WorkpieceCodec.setHeld(restored, foundData);
            if (!inv.add(restored)) {
                Containers.dropItemStack(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), restored);
            }
            commitSync(player, null);
            return Result.fail(Status.EMPTY_TONGS_NEEDED);
        }
        commitSync(player, null);
        log("pickupHotWorkpiece", foundData, "inventory.slot" + foundSlot, "tongs." + hand.name(), "ok");
        return new Result(Status.OK, foundData, hand);
    }

    /**
     * Safely unloads a held workpiece (readable or raw unreadable) from tongs in {@code hand} into a single
     * {@code HotWorkpieceItem} in the player's inventory, preserving all tongs durability, enchantments, and metadata
     * without resetting heat or spawning an uncontrolled ground drop. Refuses cleanly when the inventory is full.
     */
    public static Status unloadTongsToInventory(ServerPlayer player, InteractionHand hand) {
        if (!validActor(player)) return Status.LEASE_DENIED;
        ItemStack tongs = player.getItemInHand(hand);
        if (!(tongs.getItem() instanceof SmithingTongsItem) || !WorkpieceCodec.isHolding(tongs)) return Status.NO_SOURCE;
        if (tongs.getCount() != 1) {
            resync(player, null);
            return Status.STACKED_SOURCE;
        }
        WorkpieceData decoded = WorkpieceCodec.getHeld(tongs).orElse(null);
        CompoundTag raw = decoded == null ? WorkpieceCodec.rawHeld(tongs) : null;
        if (decoded == null && raw == null) {
            resync(player, null);
            return Status.NO_SOURCE;
        }
        ItemStack hotItem = new ItemStack(ModItems.HOT_WORKPIECE.get());
        if (decoded != null) {
            ProcessState next = decoded.process().copy();
            next.heatTick = ProcessState.ITEM_HELD;
            next.revision++;
            WorkpieceCodec.setHeld(hotItem, decoded.withProcess(next));
        } else {
            WorkpieceCodec.setRawHeld(hotItem, raw);
        }
        if (InventoryRoom.room(player.getInventory(), hotItem) < 1) {
            resync(player, null);
            return Status.INVENTORY_FULL;
        }
        WorkpieceCodec.clearHeld(tongs);
        if (!player.getInventory().add(hotItem) && !hotItem.isEmpty()) {
            // Roll back onto tongs if add failed despite room preflight: never lose or duplicate.
            if (decoded != null) WorkpieceCodec.setHeld(tongs, decoded);
            else WorkpieceCodec.setRawHeld(tongs, raw);
            resync(player, null);
            return Status.INVENTORY_FULL;
        }
        commitSync(player, null);
        if (decoded != null) log("unloadTongs", decoded, "tongs." + hand.name(), "inventory.hot_workpiece", "ok");
        return Status.OK;
    }

    private static void dropOneHotWorkpiece(ServerPlayer player, double x, double y, double z, WorkpieceData piece) {
        ItemStack item = new ItemStack(ModItems.HOT_WORKPIECE.get());
        WorkpieceCodec.setHeld(item, piece);
        Containers.dropItemStack(player.level(), x, y, z, item);
    }

    private static boolean validActor(ServerPlayer player) {
        return player != null && !player.level().isClientSide && player.isAlive() && !player.isSpectator();
    }

    /** Marks inventory and station dirty and broadcasts authoritative updates after a committed move. */
    public static void commitSync(ServerPlayer player, @Nullable BlockEntity station) {
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        syncStation(station);
    }

    /** Refreshes client hand/inventory slots and station BE state after a denied or stale transfer without mutating ownership. */
    public static void resync(ServerPlayer player, @Nullable BlockEntity station) {
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        syncStation(station);
    }

    private static void syncStation(@Nullable BlockEntity station) {
        if (station instanceof SmithsForgeBlockEntity forge) forge.sync();
        else if (station instanceof SmithsAnvilBlockEntity anvil) anvil.sync();
        else if (station instanceof SmithsTroughBlockEntity trough) trough.sync();
    }

    static void log(String op, WorkpieceData piece, String from, String to, String outcome) {
        UUID id = piece.id();
        int rev = piece.process().revision;
        if (ServerConfig.get(ServerConfig.DEBUG_LOGGING)) {
            ImmersiveSmithing.LOGGER.info("WorkpieceTransfer [{}] piece={} rev={} {} -> {}: {}", op, id, rev, from, to, outcome);
        } else {
            ImmersiveSmithing.LOGGER.debug("WorkpieceTransfer [{}] piece={} rev={} {} -> {}: {}", op, id, rev, from, to, outcome);
        }
    }

    private WorkpieceTransfer() {}
}
