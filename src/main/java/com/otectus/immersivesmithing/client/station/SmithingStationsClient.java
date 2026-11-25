package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.screen.PatternBookScreen;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.pockyl.diegesis.api.client.DiegesisClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Predicate;

/**
 * The client half of the smithing stations on Diegesis: their behaviours and scenes, the open condition, the screens that
 * open over a work view without ending it (the pattern book, the Maker's Mark, a recipe viewer's page), the status of work
 * left while the smith is at another mod's station ({@link AwayFromWork}), and the input of the station screen while the
 * local player works at a smithing station. Keys and clicks reach this mod's behaviour before Diegesis, which then has
 * only what is its own (Escape, the inventory key, going over to a neighbouring station, its hotbar). A movement key that
 * Diegesis did not use to go over leaves the view, as walking off does.
 */
public final class SmithingStationsClient {
    private static final Set<Predicate<Screen>> OVERLAYS = new CopyOnWriteArraySet<>();
    private static RecipeKeys recipeKeys = (item, key) -> false;

    /** A recipe viewer's keys over an item in a work view; true when the key was one of them. */
    @FunctionalInterface
    public interface RecipeKeys {
        boolean press(ItemStack item, InputConstants.Key key);
    }

    public static void init(IEventBus modBus) {
        SmithingStations.setClientGate(StationFocus::gate);
        modBus.addListener(SmithingStationsClient::onClientSetup);
        modBus.addListener(SmithingStationsClient::onReloadListeners);
        modBus.addListener(SmithingStationsClient::onConfigReloading);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SmithingStationsClient::onKeyPressed);
        MinecraftForge.EVENT_BUS.addListener(SmithingStationsClient::onKeyPressedUnhandled);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SmithingStationsClient::onKeyReleased);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SmithingStationsClient::onMousePressed);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SmithingStationsClient::onMouseReleased);
        MinecraftForge.EVENT_BUS.addListener(SmithingStationsClient::onScreenRender);
        MinecraftForge.EVENT_BUS.addListener(ViewRay::capture);
        MinecraftForge.EVENT_BUS.addListener(SmithingStationsClient::onLoggingOut);
        MinecraftForge.EVENT_BUS.addListener(SmithingStationsClient::onClientTick);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) StationFocus.clearExpected();
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (WorkLeases.Station kind : WorkLeases.Station.values()) {
                var type = SmithingStations.type(kind);
                if (type != null) DiegesisClient.registerBehavior(type.id(), view -> new SmithingStationBehavior(view, kind));
            }
            DiegesisClient.addBehavior(AwayFromWork::beside);
            DiegesisClient.registerChildScreen(SmithingStationsClient::opensOverWorkView);
        });
    }

    private static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(StationScenes.INSTANCE);
    }

    /** Forge reloads a changed config file on its watcher thread; the scenes are registered again on the client thread. */
    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == ClientConfig.SPEC) Minecraft.getInstance().execute(StationScenes.INSTANCE::refresh);
    }

    /** Another screen that opens over a smithing station's work view and returns to it (a recipe viewer's page). */
    public static void registerOverlay(Predicate<Screen> test) {
        OVERLAYS.add(test);
    }

    public static void setRecipeKeys(RecipeKeys keys) {
        recipeKeys = keys;
    }

    static RecipeKeys recipeKeys() {
        return recipeKeys;
    }

    /** This mod's screens, and those registered, open over a smithing station's work view and return to it. */
    private static boolean opensOverWorkView(Screen screen) {
        return StationFocus.active() && (screen instanceof PatternBookScreen || screen instanceof MakersMarkScreen
                || OVERLAYS.stream().anyMatch(test -> test.test(screen)));
    }

    /** The behaviour the station screen's input goes to: the smithing station worked at, while its screen is on top. */
    private static SmithingStationBehavior target(Screen screen) {
        return DiegesisClient.isStationScreen(screen) ? StationFocus.focused() : null;
    }

    private static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        SmithingStationBehavior behavior = target(event.getScreen());
        if (behavior != null && behavior.keyPressed(event.getKeyCode(), event.getScanCode())) event.setCanceled(true);
    }

    /** A movement key the station screen did not use (no neighbouring station that way): the smith walks off. */
    private static void onKeyPressedUnhandled(ScreenEvent.KeyPressed.Post event) {
        if (target(event.getScreen()) == null) return;
        var options = Minecraft.getInstance().options;
        int key = event.getKeyCode(), scan = event.getScanCode();
        if (options.keyUp.matches(key, scan) || options.keyDown.matches(key, scan) || options.keyLeft.matches(key, scan)
                || options.keyRight.matches(key, scan) || options.keyJump.matches(key, scan)) {
            StationFocus.leave();
            event.setCanceled(true);
        }
    }

    private static void onKeyReleased(ScreenEvent.KeyReleased.Pre event) {
        SmithingStationBehavior behavior = target(event.getScreen());
        if (behavior != null) behavior.keyReleased(event.getKeyCode(), event.getScanCode());
    }

    private static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        SmithingStationBehavior behavior = target(event.getScreen());
        if (behavior != null && behavior.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) event.setCanceled(true);
    }

    private static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        SmithingStationBehavior behavior = target(event.getScreen());
        if (behavior != null && behavior.mouseReleased(event.getButton())) event.setCanceled(true);
    }

    /**
     * Over the station screen while it is on top: at a smithing station the work status, the key legend and the newest station
     * message; at another mod's, the readout of the work the smith left.
     */
    private static void onScreenRender(ScreenEvent.Render.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != event.getScreen() || !DiegesisClient.isStationScreen(mc.screen)) return;
        var g = event.getGuiGraphics();
        int width = event.getScreen().width, height = event.getScreen().height;
        SmithingStationBehavior behavior = StationFocus.focused();
        if (behavior == null) {
            AwayFromWork.render(g, width, height);
            return;
        }
        WorkHud.renderFocused(g, mc.font, behavior.pos(), behavior.kind(), behavior.current(), width, height);
        StationNotices.renderInWorkView(g, width, height);
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        StationFocus.reset();
        ViewRay.reset();
    }

    private SmithingStationsClient() {}
}
