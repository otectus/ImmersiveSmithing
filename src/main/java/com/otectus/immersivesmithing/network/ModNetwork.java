package com.otectus.immersivesmithing.network;

import com.otectus.immersivesmithing.network.packet.CancelSessionPacket;
import com.otectus.immersivesmithing.network.packet.CastIngotsPacket;
import com.otectus.immersivesmithing.network.packet.CastResultPacket;
import com.otectus.immersivesmithing.network.packet.CloseSessionPacket;
import com.otectus.immersivesmithing.network.packet.ConfigSyncPacket;
import com.otectus.immersivesmithing.network.packet.FocusPacket;
import com.otectus.immersivesmithing.network.packet.GrindstonePreviewPacket;
import com.otectus.immersivesmithing.network.packet.KnowledgePacket;
import com.otectus.immersivesmithing.network.packet.OpenForgeScreenPacket;
import com.otectus.immersivesmithing.network.packet.OpenMakersMarkPacket;
import com.otectus.immersivesmithing.network.packet.SelectForgeRecipePacket;
import com.otectus.immersivesmithing.network.packet.SignWorkPacket;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.network.packet.StationEffectPacket;
import com.otectus.immersivesmithing.network.packet.StationNoticePacket;
import com.otectus.immersivesmithing.network.packet.WorkActionPacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Small, purpose-specific payloads. Clients report intents only; the server owns every outcome. Protocol 9 (1.3.2).
 */
public final class ModNetwork {
    public static final String VERSION = "9";

    private static final AtomicInteger CLIENT_SENT = new AtomicInteger();
    @Nullable
    private static volatile ClientPayloadHandler clientHandler;

    public static void registerClientHandler(ClientPayloadHandler handler) {
        clientHandler = handler;
    }

    /**
     * Every packet this mod sends from a client to the server goes through here, counted: the client pack test checks that
     * a tutorial (or reading the guide) sends nothing at all.
     */
    public static void toServer(CustomPacketPayload packet) {
        CLIENT_SENT.incrementAndGet();
        PacketDistributor.sendToServer(packet);
    }

    public static void toPlayer(ServerPlayer player, CustomPacketPayload packet) {
        if (!(player instanceof FakePlayer) && player.connection != null) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    public static void toTrackingChunk(ServerLevel level, BlockPos pos, CustomPacketPayload packet) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), packet);
    }

    public static void toTrackingEntityAndSelf(Entity entity, CustomPacketPayload packet) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, packet);
    }

    public static void toAllPlayers(CustomPacketPayload packet) {
        PacketDistributor.sendToAllPlayers(packet);
    }

    /** Packets this client has sent to the server since the game started. */
    public static int clientSent() {
        return CLIENT_SENT.get();
    }

    /** Whether a peer's protocol version is accepted (exactly this one). */
    public static boolean accepts(String version) {
        return VERSION.equals(version);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        // Server -> client
        registrar.playToClient(OpenForgeScreenPacket.TYPE, OpenForgeScreenPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.openForge(pkt)));
        registrar.playToClient(CloseSessionPacket.TYPE, CloseSessionPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.closeSession(pkt)));
        registrar.playToClient(StationEffectPacket.TYPE, StationEffectPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.stationEffect(pkt)));
        registrar.playToClient(OpenMakersMarkPacket.TYPE, OpenMakersMarkPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.openMakersMark(pkt)));
        registrar.playToClient(StationNoticePacket.TYPE, StationNoticePacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.stationNotice(pkt)));
        registrar.playToClient(GrindstonePreviewPacket.TYPE, GrindstonePreviewPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.grindstonePreview(pkt)));
        registrar.playToClient(ConfigSyncPacket.TYPE, ConfigSyncPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.configSync(pkt)));
        registrar.playToClient(CastResultPacket.TYPE, CastResultPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.castResult(pkt)));
        registrar.playToClient(WorkEventPacket.TYPE, WorkEventPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.workEvent(pkt)));
        registrar.playToClient(SmithPosePacket.TYPE, SmithPosePacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.smithPose(pkt)));
        registrar.playToClient(KnowledgePacket.TYPE, KnowledgePacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.knowledge(pkt)));
        registrar.playToClient(FocusPacket.TYPE, FocusPacket.STREAM_CODEC,
                (pkt, ctx) -> handleClient(ctx, h -> h.focus(pkt)));

        // Client -> server
        registrar.playToServer(SelectForgeRecipePacket.TYPE, SelectForgeRecipePacket.STREAM_CODEC,
                SelectForgeRecipePacket::handleServer);
        registrar.playToServer(CancelSessionPacket.TYPE, CancelSessionPacket.STREAM_CODEC,
                CancelSessionPacket::handleServer);
        registrar.playToServer(SignWorkPacket.TYPE, SignWorkPacket.STREAM_CODEC,
                SignWorkPacket::handleServer);
        registrar.playToServer(CastIngotsPacket.TYPE, CastIngotsPacket.STREAM_CODEC,
                CastIngotsPacket::handleServer);
        registrar.playToServer(WorkActionPacket.TYPE, WorkActionPacket.STREAM_CODEC,
                WorkActionPacket::handleServer);
    }

    private static void handleClient(IPayloadContext context, Consumer<ClientPayloadHandler> call) {
        if (!FMLEnvironment.dist.isClient()) return;
        context.enqueueWork(() -> {
            ClientPayloadHandler handler = clientHandler;
            if (handler != null) call.accept(handler);
        });
    }

    private ModNetwork() {}
}
