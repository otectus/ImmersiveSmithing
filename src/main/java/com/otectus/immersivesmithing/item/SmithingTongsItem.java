package com.otectus.immersivesmithing.item;

import com.otectus.immersivesmithing.client.TongsClientExtensions;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.registry.ModSounds;
import com.otectus.immersivesmithing.util.Feedback;
import com.otectus.immersivesmithing.work.WorkpieceTransfer;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import com.otectus.immersivesmithing.workpiece.HeldWorkpieces;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Commits, turns and draws billets at the forge and carries workpieces between forge, anvil, trough and the reheat rest.
 * A carried piece cools while the tongs are in a loaded inventory ({@link HeldWorkpieces}).
 */
public class SmithingTongsItem extends SmithingToolItem {

    public SmithingTongsItem(SmithingTier tier, Properties properties) {
        super(tier, properties);
    }

    /** Tongs stab instead of swinging (first and third person). Only called on the client. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(TongsClientExtensions.INSTANCE);
    }

    /**
     * Using empty tongs in the air picks up a Hot Workpiece from the inventory; sneak-using loaded tongs in the air
     * safely sets the held workpiece aside into the inventory as a single Hot Workpiece item without resetting heat or
     * dropping an uncontrolled ground copy.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack tongs = player.getItemInHand(hand);
        if (WorkpieceCodec.isHolding(tongs)) {
            if (!player.isSecondaryUseActive()) return InteractionResultHolder.pass(tongs);
            if (level.isClientSide) return InteractionResultHolder.sidedSuccess(tongs, true);
            if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(tongs);
            Component heldName = WorkpieceCodec.getHeld(tongs)
                    .map(w -> w.target().getHoverName())
                    .orElseGet(() -> Component.translatable("item.immersive_smithing.hot_workpiece"));
            WorkpieceTransfer.Status status = WorkpieceTransfer.unloadTongsToInventory(sp, hand);
            ItemStack nowHeld = sp.getItemInHand(hand);
            return switch (status) {
                case OK -> {
                    level.playSound(null, player.blockPosition(), ModSounds.TONGS_GRAB.get(), SoundSource.PLAYERS, 0.8F, 0.9F);
                    Feedback.info(sp, "tongs_unloaded", heldName);
                    yield InteractionResultHolder.consume(nowHeld);
                }
                case INVENTORY_FULL -> {
                    Feedback.fail(sp, "inventory_full_unload");
                    yield InteractionResultHolder.fail(nowHeld);
                }
                case STACKED_SOURCE -> {
                    Feedback.fail(sp, "stacked_tongs");
                    yield InteractionResultHolder.fail(nowHeld);
                }
                default -> {
                    Feedback.fail(sp, "workpiece_unreadable");
                    yield InteractionResultHolder.fail(nowHeld);
                }
            };
        }
        Inventory inv = player.getInventory();
        boolean hasReadableHotPiece = false;
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack candidate = inv.getItem(slot);
            if (candidate.is(ModItems.HOT_WORKPIECE.get()) && WorkpieceCodec.getHeld(candidate).isPresent()) {
                hasReadableHotPiece = true;
                break;
            }
        }
        if (!hasReadableHotPiece) return InteractionResultHolder.pass(tongs);
        if (level.isClientSide) return InteractionResultHolder.sidedSuccess(tongs, true);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(tongs);
        WorkpieceTransfer.Result moved = WorkpieceTransfer.pickupHotWorkpiece(sp, hand);
        ItemStack nowHeld = sp.getItemInHand(hand);
        if (moved.ok()) {
            level.playSound(null, player.blockPosition(), ModSounds.TONGS_GRAB.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            return InteractionResultHolder.consume(nowHeld);
        }
        if (moved.status() == WorkpieceTransfer.Status.INVENTORY_FULL) {
            Feedback.fail(sp, "inventory_full_collect");
            return InteractionResultHolder.fail(nowHeld);
        }
        return InteractionResultHolder.pass(nowHeld);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Optional<WorkpieceData> data = WorkpieceCodec.getHeld(stack);
        if (data.isPresent()) {
            appendWorkpiece(data.get(), tooltip);
            tooltip.add(Component.translatable("tooltip.immersive_smithing.tongs.unload").withStyle(ChatFormatting.DARK_GRAY));
        } else if (WorkpieceCodec.isHolding(stack)) {
            tooltip.add(Component.translatable("tooltip.immersive_smithing.workpiece.unreadable").withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("tooltip.immersive_smithing.tongs.unload").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.immersive_smithing.tongs.empty").withStyle(ChatFormatting.GRAY));
        }
    }

    public static void appendWorkpiece(WorkpieceData data, List<Component> tooltip) {
        HeldWorkpieces.appendTooltip(data, tooltip);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        HeldWorkpieces.tick(stack, level);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        HeldWorkpieces.tick(stack, entity.level());
        return false;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
