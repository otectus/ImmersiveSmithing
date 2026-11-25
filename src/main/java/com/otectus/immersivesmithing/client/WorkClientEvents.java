package com.otectus.immersivesmithing.client;

import com.otectus.immersivesmithing.client.work.WorkEffects;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.client.work.WorldViewInput;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.client.station.StationFocus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Forge-bus client hooks of station work outside the work view: World-view input and effects each tick, and the World-view
 * status readout. While the player works at a station, the work view is a Diegesis station: Diegesis owns the camera, the
 * field of view and the hidden hands, crosshair and block outline, and {@code client.station} owns the input. Registered
 * from {@link ClientSetup}, so it only ever loads on a client.
 */
public final class WorkClientEvents {

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        WorldViewInput.onInteraction(event);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        WorldViewInput.tick();
        com.otectus.immersivesmithing.client.guide.GuideNavigator.tick();
        com.otectus.immersivesmithing.client.presentation.SmithingPresentation.tick();
        WorkEffects.tick();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        WorkEffects.stopAll();
        com.otectus.immersivesmithing.client.presentation.SmithingPresentation.reset();
        com.otectus.immersivesmithing.client.presentation.StationVisuals.reset();
        com.otectus.immersivesmithing.client.presentation.geo.SmithingToolModel.reset();
        com.otectus.immersivesmithing.client.guide.KnowledgeView.clear();
        com.otectus.immersivesmithing.client.guide.GuideNavigator.reset();
    }

    /** Who holds the tools drawn during this entity's render (the 3D tongs' grip timing). */
    @SubscribeEvent
    public static void onRenderLivingPre(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        com.otectus.immersivesmithing.client.presentation.geo.ToolRenderContext.beginEntity(event.getEntity());
    }

    @SubscribeEvent
    public static void onRenderLivingPost(net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?> event) {
        com.otectus.immersivesmithing.client.presentation.geo.ToolRenderContext.endEntity(event.getEntity());
    }

    /** First person: the local player holds what the hand renderer draws. */
    @SubscribeEvent
    public static void onRenderHand(net.minecraftforge.client.event.RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) com.otectus.immersivesmithing.client.presentation.geo.ToolRenderContext.beginEntity(mc.player);
    }

    /** A respawn or a dimension change replaces the local player: their pose ends at once. */
    @SubscribeEvent
    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        com.otectus.immersivesmithing.client.presentation.ActorPoses.clearNow(event.getOldPlayer());
    }

    /** The World-view status readout (the work view draws its own, larger one). */
    static void renderWorldStatus(GuiGraphics graphics, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui || mc.screen != null || StationFocus.anyStation()) return;
        BlockPos pos = WorldViewInput.lookedAtStation();
        if (pos == null) return;
        WorkLeases.Station kind = SmithingActionService.stationOf(mc.level.getBlockEntity(pos));
        if (kind == null) return;
        WorkHud.renderWorld(graphics, mc.font, mc.level, pos, kind, width, height);
    }

    private WorkClientEvents() {}
}
