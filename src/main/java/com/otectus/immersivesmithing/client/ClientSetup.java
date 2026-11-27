package com.otectus.immersivesmithing.client;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.client.particle.SparkParticle;
import com.otectus.immersivesmithing.client.renderer.SmithsAnvilRenderer;
import com.otectus.immersivesmithing.client.renderer.SmithsForgeRenderer;
import com.otectus.immersivesmithing.client.renderer.SmithsTroughRenderer;
import com.otectus.immersivesmithing.client.renderer.StationModels;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.registry.ModBlockEntities;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.registry.ModParticles;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only registration (mod bus, plus the server config's logout listener). Reached only through DistExecutor, so it never loads on a server. */
public final class ClientSetup {

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::onClientSetup);
        modBus.addListener(ClientSetup::onRegisterRenderers);
        modBus.addListener(StationNotices::register);
        modBus.addListener(ClientSetup::onRegisterParticles);
        modBus.addListener(ClientSetup::onRegisterModels);
        modBus.addListener(com.otectus.immersivesmithing.client.presentation.geo.SmithingToolRenderer::modifyModels);
        modBus.addListener(com.otectus.immersivesmithing.client.work.WorkKeys::register);
        modBus.addListener(ClientSetup::onRegisterReloadListeners);
        modBus.addListener(ClientSetup::onRegisterOverlays);
        MinecraftForge.EVENT_BUS.addListener(ClientConfigSync::onLoggingOut);
        MinecraftForge.EVENT_BUS.register(WorkClientEvents.class);
        // The stations' work views: Smithing's own close-up camera and screen.
        com.otectus.immersivesmithing.client.station.WorkViewClient.init(modBus);
        // The smith's body poses (optional playerAnimator): one layer per client player, registered before any player
        // exists. Without it ActorPoses keeps SmithPoseDriver.NONE and players show the vanilla swing.
        if (net.minecraftforge.fml.ModList.get().isLoaded("playeranimator")) PoseHook.init();
        // The tutorials are Ponder scenes; every Ponder call stays in client.compat.ponder, reached only when it is loaded.
        if (net.minecraftforge.fml.ModList.get().isLoaded("ponder")) PonderHook.init();
    }

    /** Keeps the playerAnimator classes out of class loading when playerAnimator is absent. */
    private static final class PoseHook {
        static void init() {
            com.otectus.immersivesmithing.client.presentation.anim.PlayerAnimatorPoseDriver.register();
            com.otectus.immersivesmithing.client.presentation.ActorPoses.setDriver(
                    new com.otectus.immersivesmithing.client.presentation.anim.PlayerAnimatorPoseDriver());
        }
    }

    /** Keeps the Ponder classes out of class loading when Ponder is absent. */
    private static final class PonderHook {
        static void init() {
            com.otectus.immersivesmithing.client.compat.ponder.SmithingPonder.init();
        }

        static void reload() {
            com.otectus.immersivesmithing.client.compat.ponder.SmithingPonder.reload();
        }
    }

    private static void onRegisterReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new com.otectus.immersivesmithing.client.work.WorkpieceVisuals());
        event.registerReloadListener(new com.otectus.immersivesmithing.client.guide.LessonMappings());
        // A resource reload replaces clips, models and animations: every pose and rig phase starts again from state.
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            com.otectus.immersivesmithing.client.presentation.ActorPoses.driver().reload();
            com.otectus.immersivesmithing.client.presentation.ActorPoses.reset();
            com.otectus.immersivesmithing.client.presentation.StationVisuals.reset();
            com.otectus.immersivesmithing.client.presentation.geo.SmithingToolModel.reset();
            com.otectus.immersivesmithing.client.presentation.geo.GeoClip.reloaded();
            // A resource pack may rewrite a guide entry: its page anchors are read again.
            com.otectus.immersivesmithing.client.guide.GuideAnchors.clear();
            if (net.minecraftforge.fml.ModList.get().isLoaded("ponder")) PonderHook.reload();
        });
    }

    /** The World-view work status, drawn under the crosshair while looking at a station with work on it. */
    private static void onRegisterOverlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id(), "work_status",
                (gui, graphics, partialTick, width, height) -> WorkClientEvents.renderWorldStatus(graphics, width, height));
    }

    private static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        StationModels.ALL.forEach(event::register);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (SmithingTier tier : SmithingTier.values()) {
                ItemProperties.register(ModItems.tongs(tier), ImmersiveSmithing.id("loaded"),
                        (stack, level, entity, seed) -> WorkpieceCodec.isHolding(stack) ? 1.0F : 0.0F);
            }
        });
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.SMITHS_FORGE.get(), SmithsForgeRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SMITHS_ANVIL.get(), SmithsAnvilRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SMITHS_TROUGH.get(), SmithsTroughRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SMITHS_GRINDSTONE.get(), com.otectus.immersivesmithing.client.renderer.SmithsGrindstoneRenderer::new);
    }

    private static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SPARK.get(), SparkParticle.Provider::new);
    }

    private ClientSetup() {}
}
