package com.otectus.immersivesmithing.client;

import com.otectus.immersivesmithing.client.screen.MakersMarkScreen;
import com.otectus.immersivesmithing.client.screen.PatternBookScreen;
import com.otectus.immersivesmithing.client.station.StationFocus;
import com.otectus.immersivesmithing.network.ClientPayloadHandler;
import com.otectus.immersivesmithing.network.packet.CastResultPacket;
import com.otectus.immersivesmithing.network.packet.CloseSessionPacket;
import com.otectus.immersivesmithing.network.packet.ConfigSyncPacket;
import com.otectus.immersivesmithing.network.packet.FocusPacket;
import com.otectus.immersivesmithing.network.packet.GrindstonePreviewPacket;
import com.otectus.immersivesmithing.network.packet.KnowledgePacket;
import com.otectus.immersivesmithing.network.packet.OpenForgeScreenPacket;
import com.otectus.immersivesmithing.network.packet.OpenMakersMarkPacket;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.network.packet.StationEffectPacket;
import com.otectus.immersivesmithing.network.packet.StationNoticePacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Client handlers for server packets. Runs on the client main thread. */
public final class ClientPacketHandler {

    public static final ClientPayloadHandler BRIDGE = new ClientPayloadHandler() {
        @Override public void openForge(OpenForgeScreenPacket packet) { ClientPacketHandler.openForge(packet); }
        @Override public void castResult(CastResultPacket packet) { ClientPacketHandler.castResult(packet); }
        @Override public void closeSession(CloseSessionPacket packet) { ClientPacketHandler.closeSession(packet); }
        @Override public void stationEffect(StationEffectPacket packet) { ClientPacketHandler.stationEffect(packet); }
        @Override public void openMakersMark(OpenMakersMarkPacket packet) { ClientPacketHandler.openMakersMark(packet); }
        @Override public void stationNotice(StationNoticePacket packet) { ClientPacketHandler.stationNotice(packet); }
        @Override public void grindstonePreview(GrindstonePreviewPacket packet) { GrindstonePreviews.receive(packet.preview()); }
        @Override public void configSync(ConfigSyncPacket packet) { ClientConfigSync.apply(packet.toml()); }
        @Override public void workEvent(WorkEventPacket packet) { ClientPacketHandler.workEvent(packet); }
        @Override public void smithPose(SmithPosePacket packet) { ClientPacketHandler.smithPose(packet); }
        @Override public void knowledge(KnowledgePacket packet) { ClientPacketHandler.knowledge(packet); }
        @Override public void focus(FocusPacket packet) { ClientPacketHandler.focus(packet); }
    };

    /** The pattern book opens over a work view (and returns to it) or on its own. */
    public static void openForge(OpenForgeScreenPacket packet) {
        show(new PatternBookScreen(packet));
    }

    public static void castResult(CastResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof PatternBookScreen screen && screen.sessionId() == packet.sessionId()) {
            screen.onCastResult(packet);
        }
    }

    public static void closeSession(CloseSessionPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PatternBookScreen book && book.sessionId() == packet.sessionId()) book.closeByServer();
        if (mc.player != null && !packet.reason().getString().isEmpty()) StationNotices.show(packet.reason(), true);
    }

    public static void stationNotice(StationNoticePacket packet) {
        StationNotices.show(packet.message(), packet.failure());
    }

    public static void openMakersMark(OpenMakersMarkPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || mc.screen instanceof MakersMarkScreen || StationFocus.isStationScreen(mc.screen)) {
            show(new MakersMarkScreen(packet.slot(), packet.piece()));
        }
    }

    public static void stationEffect(StationEffectPacket packet) {
        ClientEffects.spawn(packet.pos(), packet.eventType(), packet.strength());
    }

    public static void workEvent(WorkEventPacket packet) {
        com.otectus.immersivesmithing.client.presentation.SmithingPresentation.onWorkEvent(packet);
    }

    public static void smithPose(com.otectus.immersivesmithing.network.packet.SmithPosePacket packet) {
        com.otectus.immersivesmithing.client.presentation.SmithingPresentation.onSmithPose(packet);
    }

    /** The server's answer about a work view: open, or closed (refused, or ended by the server). */
    public static void focus(com.otectus.immersivesmithing.network.packet.FocusPacket packet) {
        StationFocus.answer(packet.open(), packet.pos());
    }

    public static void knowledge(com.otectus.immersivesmithing.network.packet.KnowledgePacket packet) {
        com.otectus.immersivesmithing.client.guide.KnowledgeView.install(packet);
    }

    /** Over a smithing station's work view a screen opens as a layer, and closing it returns to the view. */
    private static void show(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        if (StationFocus.active() && StationFocus.isStationScreen(mc.screen)) mc.pushGuiLayer(screen);
        else mc.setScreen(screen);
    }

    private ClientPacketHandler() {}
}
