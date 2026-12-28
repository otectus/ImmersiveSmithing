package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.screen.PatternBookScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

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
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onComputeFov);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, WorkViewClient::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onHighlight);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onOverlay);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onRenderPlayer);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, WorkViewClient::onRenderLiving);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onLevelStage);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onLoggingOut);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onLevelUnload);
        MinecraftForge.EVENT_BUS.addListener(WorkViewClient::onPlayerClone);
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

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) WorkView.tick();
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
    private static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (FocusCoordinatorBridge.hasOtherOwner(WorkView.OWNER_ID)) return;
        if (WorkView.overridesView() && !event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) event.setCanceled(true);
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
