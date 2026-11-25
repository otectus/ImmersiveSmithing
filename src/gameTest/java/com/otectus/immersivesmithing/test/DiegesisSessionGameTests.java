package com.otectus.immersivesmithing.test;

import com.mojang.authlib.GameProfile;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.work.station.SmithingStations;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.ItemPose;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationListener;
import com.pockyl.diegesis.impl.action.StationAction;
import com.pockyl.diegesis.impl.network.Packets;
import com.pockyl.diegesis.impl.server.StationManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.otectus.immersivesmithing.test.TestSupport.STATION;

/**
 * Real Diegesis sessions at the smithing stations, opened as the library opens them for a client's request: who is let in and
 * what the others are told, the lease a session holds and ends with, what other mods listening to the stations hear, and that
 * nothing a client can say through the library reaches the work. (The library's own session manager is used here only because
 * a test player has no network channel to ask through; the mod itself uses the library's API alone.)
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiegesisSessionGameTests {
    /** Another mod's station, on a vanilla block no other test places. */
    private static final ResourceLocation ELSEWHERE = new ResourceLocation("immersive_smithing_test", "elsewhere");
    /** What a listener on every station heard, as "event station player". */
    private static final List<String> HEARD = new CopyOnWriteArrayList<>();
    private static final Set<BlockPos> PROTECTED = ConcurrentHashMap.newKeySet();
    /** Blocks whose use event was posted on the server, once per event. */
    private static final List<BlockPos> ASKED = new CopyOnWriteArrayList<>();

    static {
        Diegesis.station(ELSEWHERE).blocks(Blocks.CARTOGRAPHY_TABLE).register();
        Diegesis.addListener(new StationListener() {
            @Override
            public void onOpen(StationContext station, Player player) {
                HEARD.add(heard("open", station.type().id(), player));
            }

            @Override
            public void onClose(StationContext station, Player player) {
                HEARD.add(heard("close", station.type().id(), player));
            }

            @Override
            public boolean mayPlace(StationContext station, Player player, SlotRef slot, ItemStack stack) {
                HEARD.add(heard("place", station.type().id(), player));
                return true;
            }

            @Override
            public boolean mayTake(StationContext station, Player player, SlotRef slot) {
                HEARD.add(heard("take", station.type().id(), player));
                return true;
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getLevel().isClientSide()) return;
            ASKED.add(event.getPos().immutable());
            if (PROTECTED.contains(event.getPos())) event.setCanceled(true);
        });
    }

    private static String heard(String event, ResourceLocation station, Player player) {
        return event + " " + station.getPath() + " " + player.getUUID();
    }

    private static List<String> heardOf(Player player) {
        return HEARD.stream().filter(line -> line.endsWith(player.getUUID().toString())).map(line -> line.substring(0, line.lastIndexOf(' '))).toList();
    }

    /** A test smith beside the station who remembers what the server tells them. */
    private static final class Smith extends FakePlayer {
        final List<String> told = new ArrayList<>();

        Smith(GameTestHelper h) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "SmithTest"));
            BlockPos pos = h.absolutePos(STATION);
            setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        }

        @Override
        public boolean hasDisconnected() {
            return false;
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            if (message.getContents() instanceof TranslatableContents contents) told.add(contents.getKey().replace("message.immersive_smithing.", ""));
        }
    }

    /** What the library does with a client's request to open the station; false is a refusal. */
    private static boolean open(ServerPlayer player, BlockPos pos) {
        return StationManager.get(player.server).openWithoutChannelCheck(player, pos);
    }

    private static boolean working(ServerLevel level, BlockPos pos, Player player) {
        return Diegesis.activeStation(level, pos).map(station -> station.users().contains(player)).orElse(false);
    }

    private static BlockPos place(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        return h.absolutePos(at);
    }

    @GameTest(template = "empty")
    public static void aWorkViewIsOneSessionWithOneLease(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        Smith smith = new Smith(h);
        int asked = ASKED.size();
        h.assertTrue(open(smith, forge), "The smith's work view opens");
        WorkLeases.Lease lease = WorkLeases.of(smith);
        h.assertTrue(working(h.getLevel(), forge, smith) && lease != null && lease.focused() && lease.station.pos().equals(forge),
                "The session holds the smith's lease on the forge");
        long events = ASKED.subList(asked, ASKED.size()).stream().filter(forge::equals).count();
        h.assertTrue(events == 2, "Protection mods are asked once by Smithing's admission and once by the library, not again for the lease: " + events);
        h.assertTrue(open(smith, forge), "Asking again for the station worked at is no second session");
        h.assertTrue(Diegesis.activeStation(h.getLevel(), forge).orElseThrow().users().size() == 1, "One session, one smith");
        Diegesis.close(smith);
        h.assertTrue(WorkLeases.of(smith) == null && Diegesis.activeStation(h.getLevel(), forge).isEmpty(), "Leaving ends both");
        h.assertTrue(heardOf(smith).equals(List.of("open smiths_forge", "close smiths_forge")), "Another mod hears the view open and close: " + heardOf(smith));
        h.assertTrue(smith.told.isEmpty(), "Nothing to complain about: " + smith.told);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aProtectedStationSaysSoAndNeverOpens(GameTestHelper h) {
        BlockPos anvil = place(h, STATION, ModBlocks.SMITHS_ANVIL.get());
        Smith smith = new Smith(h);
        PROTECTED.add(anvil);
        try {
            h.assertFalse(open(smith, anvil), "A claim or spawn protection keeps the view shut");
            h.assertTrue(smith.told.equals(List.of("station_protected")), "The smith is told why, once: " + smith.told);
            h.assertTrue(WorkLeases.of(smith) == null && Diegesis.activeStation(h.getLevel(), anvil).isEmpty(), "No lease and no session were begun");
            h.assertTrue(heardOf(smith).isEmpty(), "A mod listening to the anvil never hears of a smith who was turned away: " + heardOf(smith));
        } finally {
            PROTECTED.remove(anvil);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBusyStationSaysSoAndNeverOpens(GameTestHelper h) {
        BlockPos anvil = place(h, STATION, ModBlocks.SMITHS_ANVIL.get());
        Smith first = new Smith(h), second = new Smith(h);
        try {
            h.assertTrue(open(first, anvil), "The first smith works at the anvil");
            WorkLeases.Lease held = WorkLeases.of(first);
            h.assertFalse(open(second, anvil), "The second is refused before anything opens");
            h.assertTrue(second.told.equals(List.of("station_in_use")), "and told why, once: " + second.told);
            h.assertTrue(WorkLeases.of(second) == null && !working(h.getLevel(), anvil, second) && heardOf(second).isEmpty(), "Nothing was begun for them");
            h.assertTrue(WorkLeases.of(first) == held && working(h.getLevel(), anvil, first), "The first smith's work is left alone");
        } finally {
            Diegesis.close(first);
        }
        h.assertTrue(open(second, anvil), "The anvil is free again once the first smith has left");
        Diegesis.close(second);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void goingOverMovesTheLease(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        BlockPos anvil = place(h, STATION.east(), ModBlocks.SMITHS_ANVIL.get());
        Smith smith = new Smith(h);
        h.assertTrue(open(smith, forge) && open(smith, anvil), "From the forge over to the anvil beside it");
        WorkLeases.Lease lease = WorkLeases.of(smith);
        h.assertTrue(lease != null && lease.focused() && lease.station.pos().equals(anvil), "The lease went along");
        h.assertTrue(Diegesis.activeStation(h.getLevel(), forge).isEmpty() && working(h.getLevel(), anvil, smith), "and so did the session");
        h.assertTrue(WorkLeases.holder(h.getLevel(), forge) == null, "The forge is free for another smith at once");
        Diegesis.close(smith);
        h.assertTrue(WorkLeases.of(smith) == null, "Leaving the anvil ends the last lease");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theServerEndingALeaseEndsItsSession(GameTestHelper h) {
        BlockPos trough = place(h, STATION, ModBlocks.SMITHS_TROUGH.get());
        // A player of the ordinary kind (a fake player has no view to end), without a client at the other end.
        ServerPlayer smith = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), "SmithTest"));
        new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), smith);
        smith.setPos(trough.getX() + 0.5, trough.getY(), trough.getZ() + 1.5);
        h.assertTrue(open(smith, trough) && WorkLeases.of(smith) != null, "The smith works at the trough");
        WorkLeases.release(smith, Component.translatable("message.immersive_smithing.session_interrupted"));
        h.assertTrue(WorkLeases.of(smith) == null && Diegesis.activeStation(h.getLevel(), trough).isEmpty(), "Interrupted: the lease and its view end together");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void workingAtAnotherModsStationEndsAWorldViewHold(GameTestHelper h) {
        BlockPos forge = place(h, STATION, ModBlocks.SMITHS_FORGE.get());
        BlockPos table = place(h, STATION.east(), Blocks.CARTOGRAPHY_TABLE);
        Smith smith = new Smith(h), other = new Smith(h);
        h.assertTrue(SmithingStations.kindOf(Diegesis.stationFor(h.getLevel().getBlockState(table)).orElseThrow().id()) == null, "A station of another mod");
        h.assertTrue(WorkLeases.acquire(smith, forge, WorkLeases.Station.FORGE, false) != null, "Pumping the bellows in World view holds the forge");
        try {
            h.assertTrue(open(smith, table), "The smith turns to another mod's station beside it");
            h.assertTrue(WorkLeases.of(smith) == null, "and has left the forge");
            h.assertTrue(WorkLeases.acquire(other, forge, WorkLeases.Station.FORGE, false) != null, "which another smith may work at once");
            h.assertTrue(working(h.getLevel(), table, smith) && smith.told.isEmpty(), "What they do there is that mod's own business");
        } finally {
            Diegesis.close(smith);
            WorkLeases.release(smith, null);
            WorkLeases.release(other, null);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingAClientSaysThroughTheLibraryReachesTheWork(GameTestHelper h) {
        BlockPos pos = place(h, STATION, ModBlocks.SMITHS_ANVIL.get());
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) h.getLevel().getBlockEntity(pos);
        anvil.setWorkpiece(TestSupport.workpiece(new ItemStack(Items.IRON_SWORD), 90, 0, false, com.otectus.immersivesmithing.workpiece.WorkpieceState.FORGED));
        Smith smith = new Smith(h);
        smith.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        h.assertTrue(open(smith, pos), "The smith works at the anvil");
        try {
            CompoundTag before = anvil.saveWithoutMetadata();
            CompoundTag data = new CompoundTag();
            data.putInt("score", 100);
            SlotRef slot = SlotRef.of("any", 0);
            ItemPose pose = new ItemPose(8F, 16F, 8F, 0F, new org.joml.Quaternionf(), 1F, -1);
            List<StationAction> said = List.of(
                    new StationAction.Click(new StationAction.Target.Station(slot), 0, StationAction.ClickKind.PICKUP),
                    new StationAction.Click(new StationAction.Target.Output("any"), 0, StationAction.ClickKind.PICKUP),
                    new StationAction.Click(new StationAction.Target.Inventory(0), 0, StationAction.ClickKind.QUICK_MOVE),
                    new StationAction.SetControl("any", 1F), new StationAction.Press("any"), new StationAction.Custom("strike", data),
                    new StationAction.Pour("any", "other", 100), new StationAction.Place(slot, pose, 1), new StationAction.Pose(slot, pose),
                    new StationAction.Effect(new ResourceLocation("diegesis", "spark"), "item", data));
            for (StationAction action : said) StationManager.get(smith.server).handle(smith, new Packets.Action(pos, action));
            h.assertTrue(before.equals(anvil.saveWithoutMetadata()), "The piece on the anvil is as it was");
            h.assertTrue(smith.getInventory().getItem(0).getCount() == 5 && smith.inventoryMenu.getCarried().isEmpty(), "and so is what the smith carries");
            h.assertTrue(heardOf(smith).equals(List.of("open smiths_anvil")), "No slot was ever asked about: " + heardOf(smith));
            h.assertTrue(working(h.getLevel(), pos, smith) && WorkLeases.of(smith) != null, "The view goes on");
        } finally {
            Diegesis.close(smith);
        }
        h.succeed();
    }

    private DiegesisSessionGameTests() {}
}
