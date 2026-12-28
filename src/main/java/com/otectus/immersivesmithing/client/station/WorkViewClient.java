package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.screen.PatternBookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Predicate;

/**
 * The client hooks of the work view ({@link WorkView}): its scenes, its life each tick, and, while it owns the camera, the
 * field of view (the saved option is never written), the smith's own body, hands, crosshair and block outline left out, the
 * HUD stepping aside but for the hotbar, and players or mobs standing between the camera and the work left undrawn. The
 * camera itself is placed by {@code mixin.client.CameraMixin}. Also the screens that open over the view and return to it
 * (the pattern book, the Maker's Mark, a recipe viewer's page) and a recipe viewer's keys over the items in it.
 */
public final class WorkViewClient {
    private static final Set<Predicate<Screen>> OVERLAYS = new CopyOnWriteArraySet<>();
    private static RecipeKeys recipeKeys = (item, key) -> false;

    /** A recipe viewer's keys over an item in a work view; true when the key was one of them. */
    @FunctionalInterface
    public interface RecipeKeys {
        boolean press(ItemStack item, InputConstants.Key key);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(WorkViewClient::onReloadListeners);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onComputeFov);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorkViewClient::onRenderHand);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onHighlight);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onOverlay);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onRenderPlayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WorkViewClient::onRenderLiving);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onLevelStage);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(WorkViewClient::onPlayerClone);
    }

    /** Another screen that opens over a work view and returns to it (a recipe viewer's page). */
    public static void registerOverlay(Predicate<Screen> test) {
        OVERLAYS.add(test);
    }

    public static void setRecipeKeys(RecipeKeys keys) {
        recipeKeys = keys;
    }

    static RecipeKeys recipeKeys() {
        return recipeKeys;
    }

    /** This mod's screens, and those registered, open over a work view and return to it. */
    static boolean opensOverWorkView(Screen screen) {
        return screen instanceof PatternBookScreen || screen instanceof MakersMarkScreen || OVERLAYS.stream().anyMatch(test -> test.test(screen));
    }

    private static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(WorkViewScenes.INSTANCE);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        WorkView.tick();
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (event.usedConfiguredFov() && WorkView.overridesView()) event.setFOV(WorkView.fov(event.getFOV()));
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (WorkView.overridesView()) event.setCanceled(true);
    }

    private static void onHighlight(RenderHighlightEvent.Block event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (WorkView.overridesView()) event.setCanceled(true);
    }

    /** The HUD steps aside while the view owns the camera, all but the hotbar the view works with. */
    private static void onOverlay(RenderGuiLayerEvent.Pre event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (WorkView.overridesView() && !event.getName().equals(VanillaGuiLayers.HOTBAR)) event.setCanceled(true);
    }

    /** The smith's own body is not drawn in the view (in third person it would stand in the shot): one hammer on screen. */
    private static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (event.getEntity() == Minecraft.getInstance().player && WorkView.overridesView()) event.setCanceled(true);
    }

    private static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player && WorkView.inTheWay(event.getEntity(), mc.gameRenderer.getMainCamera().getPosition())) {
            event.setCanceled(true);
        }
    }

    /**
     * Once a frame, after the camera was set up for it: the matrices the view aims with ({@link ViewRay}), and the frames its
     * camera hook should have placed.
     */
    private static void onLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        ViewRay.capture(event);
        WorkView.frameDrawn();
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        WorkView.reset();
        ViewRay.reset();
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            WorkView.reset();
            ViewRay.reset();
        }
    }

    private static void onPlayerClone(ClientPlayerNetworkEvent.Clone event) {
        WorkView.reset();
        ViewRay.reset();
    }

    private WorkViewClient() {}
}
