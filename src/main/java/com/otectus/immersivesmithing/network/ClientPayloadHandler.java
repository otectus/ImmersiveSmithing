package com.otectus.immersivesmithing.network;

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

/** Client-only dispatch interface so networking registration never classloads client classes on dedicated servers. */
public interface ClientPayloadHandler {
    void openForge(OpenForgeScreenPacket packet);
    void castResult(CastResultPacket packet);
    void closeSession(CloseSessionPacket packet);
    void stationEffect(StationEffectPacket packet);
    void openMakersMark(OpenMakersMarkPacket packet);
    void stationNotice(StationNoticePacket packet);
    void grindstonePreview(GrindstonePreviewPacket packet);
    void configSync(ConfigSyncPacket packet);
    void workEvent(WorkEventPacket packet);
    void smithPose(SmithPosePacket packet);
    void knowledge(KnowledgePacket packet);
    void focus(FocusPacket packet);
}
