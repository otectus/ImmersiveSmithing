package com.otectus.immersivesmithing.client.work;

import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.client.guide.HelpTopics;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingHammerItem;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.WorkStage;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Station input without a work view. A physical input is resolved exactly once, before anything else happens: either it
 * becomes one station intent (and vanilla's attack or use is cancelled, so a hammer blow never also breaks the anvil or
 * hits a bystander), or it is left entirely to vanilla block use, which reaches the same server actions. In Cinematic mode,
 * using a station where hands-on work waits asks for its work view instead, and the block is not used
 * ({@link StationFocus}); where no view can be had there, the use goes on as in World view.
 */
public final class WorldViewInput {

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        BlockEntity be = mc.level.getBlockEntity(pos);
        WorkLeases.Station kind = SmithingActionService.stationOf(be);
        if (kind == null) return;
        Direction facing = WorkTargets.facing(mc.level, pos);
        Vec3 local = StationLayout.toLocal(pos, facing, hit.getLocation());
        if (event.isAttack()) {
            if (be instanceof SmithsAnvilBlockEntity anvil && anvil.workpiece() != null) {
                // A piece is on the anvil: a left click works it (with a hammer) or only explains; it never breaks the anvil.
                event.setCanceled(true);
                if (hand(player, SmithingHammerItem.class) != null && anvil.workpiece().stage().shapeable()) {
                    strike(mc, player, pos, facing, anvil, event);
                } else {
                    event.setSwingHand(false);
                    StationNotices.show(Component.translatable("message.immersive_smithing.use_hammer"), false);
                }
            } else if (be instanceof SmithsForgeBlockEntity && StationLayout.forgePart(local) == StationLayout.ForgePart.BELLOWS) {
                event.setCanceled(true);
                event.setSwingHand(true);
                WorkClient.send(pos, WorkAction.PUMP);
            }
            return;
        }
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (ClientConfig.get(ClientConfig.CAMERA_MODE) != ClientConfig.CameraMode.WORLD && focusWanted(player, be, local)
                && StationFocus.request(hit)) {
            // Hands-on work waits here: the work view is asked for, and the block is not used. Where no view can be had (no
            // room, no scene, no camera), the use goes on below as in World view.
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (be instanceof SmithsGrindstoneBlockEntity stone && !stone.piece().isEmpty() && player.getMainHandItem().isEmpty() && !player.isShiftKeyDown()) {
            // Holding use keeps the edge on the wheel: vanilla repeats this event while the button is held.
            event.setCanceled(true);
            event.setSwingHand(false);
            WorkClient.send(pos, WorkAction.GRIND_HOLD);
        }
    }

    private static void strike(Minecraft mc, LocalPlayer player, BlockPos pos, Direction facing, SmithsAnvilBlockEntity anvil,
                               InputEvent.InteractionKeyMappingTriggered event) {
        WorkpieceData piece = anvil.workpiece();
        ProcessState p = piece.process();
        Vec3 eye = player.getEyePosition();
        WorkTargets.Target target = WorkTargets.pick(mc.level, pos, WorkLeases.Station.ANVIL, eye, player.getViewVector(1F));
        float u, v;
        int op;
        if (target != null && target.kind() == WorkTargets.Kind.OPERATION) {
            u = target.u();
            v = target.v();
            op = target.index();
        } else {
            // Aimed off the piece: the next operation (the server explains if it cannot be worked).
            op = ShapingRules.nextOperation(p);
            if (op < 0) {
                event.setSwingHand(false);
                return;
            }
            u = p.profile.operations().get(op).centerU();
            v = p.profile.operations().get(op).centerV();
        }
        int flags = WorkKeys.held(WorkKeys.HEAVY) ? WorkAction.HEAVY : 0;
        WorkClient.send(pos, WorkAction.STRIKE, op, u, v, flags);
        event.setSwingHand(true);
    }

    /** Whether a right click should open the focused view here: hands-on work is waiting for the tool in hand. */
    public static boolean focusWanted(LocalPlayer player, BlockEntity be, Vec3 local) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof com.otectus.immersivesmithing.item.SmithingGuideItem) return false;
        if (player.isShiftKeyDown()) return false;
        if (be instanceof SmithsAnvilBlockEntity anvil) {
            WorkpieceData piece = anvil.workpiece();
            if (piece == null || anvil.hasOutput()) return false;
            if (piece.stage().shapeable() && hand(player, SmithingHammerItem.class) != null) return true;
            return piece.stage().quenched() && piece.process().needsFitting() && main.isEmpty();
        }
        if (be instanceof SmithsForgeBlockEntity forge) {
            StationLayout.ForgePart part = StationLayout.forgePart(local);
            if (part == StationLayout.ForgePart.BOOK) return false;
            InteractionHand tongsHand = hand(player, SmithingTongsItem.class);
            if (tongsHand == null || WorkpieceCodec.isHolding(player.getItemInHand(tongsHand))) return false;
            if (forge.job() != null) return true;
            WorkpieceData rest = forge.rest();
            return rest != null && !rest.process().thermal.workable(com.otectus.immersivesmithing.work.ThermalRules.coolest(rest.process().heat));
        }
        if (be instanceof SmithsTroughBlockEntity trough) {
            InteractionHand tongsHand = hand(player, SmithingTongsItem.class);
            if (tongsHand == null) return false;
            ItemStack tongs = player.getItemInHand(tongsHand);
            if (trough.occupied()) return !WorkpieceCodec.isHolding(tongs);
            WorkpieceData held = WorkpieceCodec.getHeld(tongs).orElse(null);
            return held != null && (held.stage() == WorkStage.QUENCHING || (held.stage().shapeable() && held.process().allComplete()));
        }
        if (be instanceof SmithsGrindstoneBlockEntity stone) {
            return !stone.piece().isEmpty() && main.isEmpty();
        }
        return false;
    }

    /** Keys outside any screen: the focus key, turning a piece over, the grindstone aspect, and the camera mode. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.screen != null) return;
        BlockPos looked = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
        BlockEntity be = looked != null ? mc.level.getBlockEntity(looked) : null;
        while (WorkKeys.CAMERA.consumeClick()) {
            ClientConfig.CameraMode mode = ClientConfig.get(ClientConfig.CAMERA_MODE);
            ClientConfig.CameraMode next = ClientConfig.CameraMode.values()[(mode.ordinal() + 1) % ClientConfig.CameraMode.values().length];
            ClientConfig.CAMERA_MODE.set(next);
            ClientConfig.SPEC.save();
            StationNotices.show(Component.translatable("message.immersive_smithing.camera_mode", Component.translatable("camera.immersive_smithing." + next.name().toLowerCase(java.util.Locale.ROOT))), false);
        }
        while (WorkKeys.FOCUS.consumeClick()) {
            if (be == null || SmithingActionService.stationOf(be) == null || !(mc.hitResult instanceof BlockHitResult hit)) continue;
            if (ClientConfig.get(ClientConfig.CAMERA_MODE) == ClientConfig.CameraMode.WORLD) {
                StationNotices.show(Component.translatable("message.immersive_smithing.world_view_selected", WorkKeys.name(WorkKeys.CAMERA)), false);
            } else {
                StationFocus.request(hit);
            }
        }
        while (WorkKeys.HELP.consumeClick()) help(mc, player, looked, be);
        while (WorkKeys.FLIP.consumeClick()) {
            if (be instanceof SmithsAnvilBlockEntity anvil && anvil.workpiece() != null) WorkClient.send(looked, WorkAction.FLIP);
        }
        while (WorkKeys.NEXT.consumeClick()) {
            if (be instanceof SmithsGrindstoneBlockEntity stone && !stone.piece().isEmpty()) {
                WorkClient.send(looked, WorkAction.GRIND_ASPECT, stone.efficacy() ? 0 : 1, 0F, 0F, 0);
            }
        }
        while (WorkKeys.PREVIOUS.consumeClick()) {
            if (be instanceof SmithsGrindstoneBlockEntity stone && !stone.piece().isEmpty()) {
                WorkClient.send(looked, WorkAction.GRIND_ASPECT, stone.efficacy() ? 0 : 1, 0F, 0F, 0);
            }
        }
    }

    /**
     * The help key in the World view: at a station, the page for the refusal on screen, the part aimed at or the station
     * (held: its demonstration); elsewhere, only a refusal still on screen is explained. An edge held to the wheel comes
     * off first, through the ordinary intent.
     */
    private static void help(Minecraft mc, LocalPlayer player, @Nullable BlockPos looked, @Nullable BlockEntity be) {
        WorkLeases.Station kind = SmithingActionService.stationOf(be);
        String failure = StationNotices.recentFailureKey();
        if (kind == null || looked == null) {
            HelpTopics.Topic topic = HelpTopics.forFailure(failure);
            if (topic != null) GuideNavigator.help(topic, () -> {}, GuideNavigator.HelpMode.KEY, null);
            return;
        }
        WorkTargets.Target target = WorkTargets.pick(mc.level, looked, kind, player.getEyePosition(), player.getViewVector(1F));
        HelpTopics.Topic topic = HelpTopics.forStation(kind, be, target != null ? target.kind() : null, failure);
        GuideNavigator.help(topic, () -> {
            if (be instanceof SmithsGrindstoneBlockEntity stone && !stone.piece().isEmpty() && mc.options.keyUse.isDown()) {
                WorkClient.send(looked, WorkAction.GRIND_STOP);
            }
        }, GuideNavigator.HelpMode.KEY, looked);
    }

    /** The station under the crosshair, for the World-view status readout. */
    @Nullable
    public static BlockPos lookedAtStation() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        return SmithingActionService.stationOf(mc.level.getBlockEntity(hit.getBlockPos())) != null ? hit.getBlockPos() : null;
    }

    @Nullable
    private static InteractionHand hand(LocalPlayer player, Class<?> type) {
        for (InteractionHand hand : InteractionHand.values()) if (type.isInstance(player.getItemInHand(hand).getItem())) return hand;
        return null;
    }

    private WorldViewInput() {}
}
