package com.otectus.immersivesmithing.work;

import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.network.packet.FocusPacket;
import com.otectus.immersivesmithing.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * The server's side of a station's work view, the close-up camera a client draws by itself. A client asks with
 * {@link WorkAction#FOCUS}: the smith is admitted ({@link WorkLeases#admits}: reach, sight, one smith a station, protection,
 * told why when refused) before anything is taken, then the work lease is taken as a focused one and the client is told the
 * view is open. Asking again for the station worked at keeps the lease alive. Asking for another station goes over to it:
 * the station left is free at once, whether the next one admits the smith or not (the client's camera has gone on, and a
 * refusal ends its view). {@link WorkAction#RELEASE} gives the lease back quietly, and a focused lease the server ends
 * (damage, moving away, the station gone, idling) closes the client's view ({@link #ended}).
 */
public final class WorkViews {
    /** Where the answers go: the smith's client, or the GameTests' record of them. */
    public interface Answers {
        void opened(ServerPlayer player, BlockPos pos);

        void closed(ServerPlayer player, BlockPos pos);
    }

    /** The answers of a real server: a {@link FocusPacket} to the smith's client (fake players have none). */
    public static final Answers NETWORK = new Answers() {
        @Override
        public void opened(ServerPlayer player, BlockPos pos) {
            send(player, new FocusPacket(true, pos));
        }

        @Override
        public void closed(ServerPlayer player, BlockPos pos) {
            send(player, new FocusPacket(false, pos));
        }

        private void send(ServerPlayer player, FocusPacket packet) {
            if (!(player instanceof FakePlayer) && player.connection != null) ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    };

    private static volatile Answers answers = NETWORK;

    /** Test seam: the GameTests record the answers instead of sending them; null puts the network back. */
    public static void answerWith(Answers recorder) {
        answers = recorder == null ? NETWORK : recorder;
    }

    /** A request for the work view at {@code pos} (a {@link WorkAction#FOCUS}); {@code instance} is the station the client aimed at. */
    static void focus(ServerPlayer player, BlockPos pos, WorkLeases.Station kind, BlockEntity be, int instance) {
        WorkLeases.Lease lease = WorkLeases.of(player);
        GlobalPos key = GlobalPos.of(player.level().dimension(), pos.immutable());
        if (lease != null && lease.focused() && lease.station.equals(key)) {
            // The view stays open: the client says so every two seconds, and the lease lives on.
            WorkLeases.keepAlive(player, pos);
            return;
        }
        // Going over from the station worked at: it is free for another smith at once.
        if (lease != null && lease.focused()) WorkLeases.endFocus(player, lease.station.pos());
        if (SmithingActionService.instanceOf(be) != instance) {
            Feedback.fail(player, "station_changed");
            refused(player, pos);
            return;
        }
        if (player.isSpectator() || !WorkLeases.admits(player, pos, kind)) {
            refused(player, pos);
            return;
        }
        if (WorkLeases.acquire(player, pos, kind, true) == null) refused(player, pos);
        else answers.opened(player, pos);
    }

    /** The smith left the work view at {@code pos} (a {@link WorkAction#RELEASE}); the lease there goes, nothing is told. */
    static void release(ServerPlayer player, BlockPos pos) {
        WorkLeases.endFocus(player, pos);
    }

    /** A request that cannot be answered with a view: the client stops waiting for it. */
    static void refused(ServerPlayer player, BlockPos pos) {
        answers.closed(player, pos);
    }

    /** A focused lease the server ended: the client's view closes (the reason is a station message of its own). */
    static void ended(ServerPlayer player, BlockPos pos) {
        answers.closed(player, pos);
    }

    private WorkViews() {}
}
