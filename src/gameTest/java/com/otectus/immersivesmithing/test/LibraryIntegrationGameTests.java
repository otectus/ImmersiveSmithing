package com.otectus.immersivesmithing.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.guide.GuideData;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.network.packet.SmithPosePacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessProfiles;
import com.otectus.immersivesmithing.work.WorkEvents;
import com.otectus.immersivesmithing.work.presentation.EventLedger;
import com.otectus.immersivesmithing.work.presentation.SmithClip;
import com.otectus.immersivesmithing.work.presentation.SmithPresence;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The library integration's contracts that a server can check: protocol 8 (events with their identity, hands and piece,
 * decoded within bounds; exactly version 8), the client's duplicate ledger, the events a real smithing run emits, the
 * Smithing Guide's coverage (25 chapters, every lesson's entry, the book and its templates), the Process Atlas and its
 * coverage of every bundled profile and anvil pattern, and the shipped assets each library loads (body clips, rigs,
 * tutorial benches).
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LibraryIntegrationGameTests {

    private static WorkEventPacket event(long serial, int type, int piece) {
        return new WorkEventPacket(ResourceLocation.fromNamespaceAndPath("minecraft", "overworld"), new BlockPos(4, 64, -2), 7, serial, type, 42,
                UUID.nameUUIDFromBytes(new byte[]{1}), WorkEvents.HAND_OFF, 3, 0.5F, 1.0F, 0.25F, 0.8F, WorkEvents.HEAVY_BIT | 2, piece, 1234L);
    }

    @GameTest(template = "empty")
    public static void workEventsRoundTripAndRefuseOutOfRange(GameTestHelper h) {
        WorkEventPacket sent = event(99L, WorkEvents.STRIKE, 17);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        sent.encode(buf);
        WorkEventPacket read = WorkEventPacket.decode(buf);
        if (!sent.equals(read) || !read.valid()) h.fail("a work event did not survive encoding: " + read);
        if (buf.readableBytes() != 0) h.fail("bytes left after a work event");
        List<WorkEventPacket> bad = List.of(
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 99L, WorkEvents.TYPE_COUNT, 42, null, 0, 0, 0, 0, 0, 1, 0, 0, 0),
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 0L, WorkEvents.STRIKE, 42, null, 0, 0, 0, 0, 0, 1, 0, 0, 0),
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 9L, WorkEvents.STRIKE, 42, null, 3, 0, 0, 0, 0, 1, 0, 0, 0),
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 9L, WorkEvents.STRIKE, 42, null, 0, 0, 99F, 0, 0, 1, 0, 0, 0),
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 9L, WorkEvents.STRIKE, 42, null, 0, 0, Float.NaN, 0, 0, 1, 0, 0, 0),
                new WorkEventPacket(sent.dimension(), sent.pos(), 7, 9L, WorkEvents.STRIKE, 42, null, 0, -1, 0, 0, 0, 1, 0, 0, 0));
        for (WorkEventPacket packet : bad) if (packet.valid()) h.fail("an out-of-range work event was accepted: " + packet);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smithPosesRoundTrip(GameTestHelper h) {
        SmithPosePacket sent = new SmithPosePacket(5, UUID.randomUUID(), ResourceLocation.fromNamespaceAndPath("minecraft", "the_nether"), new BlockPos(-3, 70, 9), 2,
                1, 4000L);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        sent.encode(buf);
        SmithPosePacket read = SmithPosePacket.decode(buf);
        if (!sent.equals(read) || !read.valid()) h.fail("a smith pose did not survive encoding: " + read);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void protocolIsExactlyNine(GameTestHelper h) {
        if (!"9".equals(ModNetwork.VERSION)) h.fail("protocol " + ModNetwork.VERSION + ", expected 9");
        if (!ModNetwork.accepts("9")) h.fail("protocol 9 refused");
        for (String other : new String[]{"7", "8", "10", "", "ABSENT🤔"}) if (ModNetwork.accepts(other)) h.fail("protocol " + other + " accepted");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theLedgerShowsEachEventOnce(GameTestHelper h) {
        EventLedger ledger = new EventLedger(16);
        WorkEventPacket strike = event(10, WorkEvents.STRIKE, 5);
        WorkEventPacket shaped = event(11, WorkEvents.SHAPED, 5);
        if (!ledger.accept(strike) || !ledger.accept(shaped)) h.fail("two different events of one blow were not both accepted");
        if (ledger.accept(strike) || ledger.accept(event(10, WorkEvents.STRIKE, 5))) h.fail("a repeated event was accepted again");
        // Same serial on another station instance (a replaced block) is a different event.
        WorkEventPacket other = new WorkEventPacket(strike.dimension(), strike.pos(), 8, 10, WorkEvents.STRIKE, 42, null, 0, 0, 0, 0, 0, 1, 0, 5, 1);
        if (!ledger.accept(other)) h.fail("the same serial on another station instance was refused");
        for (long serial = 100; serial < 140; serial++) ledger.accept(event(serial, WorkEvents.PUMP, 0));
        if (ledger.size() > ledger.capacity()) h.fail("the ledger grew past its bound: " + ledger.size());
        if (ledger.contains(strike)) h.fail("the oldest record was not forgotten first");
        h.succeed();
    }

    /** A real iron sword, by the actions players use: every event valid, ordered, of this smith, with its hand and piece. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRealSwordEmitsCoherentEvents(GameTestHelper h) {
        FakePlayer player = TestSupport.player(h);
        List<WorkEventPacket> events = new ArrayList<>();
        WorkEvents.setTestSink(events::add);
        try {
            SmithingRun.smith(h, player, SmithingRun.recipe(Items.IRON_SWORD), net.minecraft.world.item.ItemStack.EMPTY);
        } finally {
            WorkEvents.setTestSink(null);
        }
        if (events.isEmpty()) h.fail("a whole sword emitted no events");
        Set<Long> serials = new HashSet<>();
        long last = 0;
        int completes = 0, shaped = 0, strikes = 0;
        Set<Integer> pieceKeys = new HashSet<>();
        boolean drawn = false;
        for (WorkEventPacket e : events) {
            if (!e.valid()) h.fail("invalid event " + e);
            if (!serials.add(e.serial()) || e.serial() <= last) h.fail("serials not unique and rising at " + e);
            last = e.serial();
            if (!player.getUUID().equals(e.actor()) || e.actorId() != player.getId()) h.fail("event without its smith: " + e);
            switch (e.eventType()) {
                case WorkEvents.STRIKE -> {
                    strikes++;
                    if (e.hand() != WorkEvents.HAND_MAIN) h.fail("a blow with the hammer in the main hand reported hand " + e.hand());
                }
                case WorkEvents.SHAPED -> shaped++;
                case WorkEvents.COMPLETE -> completes++;
                case WorkEvents.DRAW -> drawn = true;
                default -> {
                }
            }
            if (drawn && e.eventType() != WorkEvents.PUMP && e.eventType() != WorkEvents.TURN && e.piece() != 0) pieceKeys.add(e.piece());
            if (e.eventType() != WorkEvents.PUMP && e.hand() == WorkEvents.HAND_NONE && e.eventType() != WorkEvents.COMPLETE && e.eventType() != WorkEvents.SHAPED) {
                h.fail("a hand action without a hand: " + e);
            }
        }
        if (strikes == 0) h.fail("no blows reported");
        if (shaped != 1) h.fail("shaping finished " + shaped + " times");
        if (completes != 1) h.fail("the sword completed " + completes + " times");
        if (pieceKeys.size() != 1) h.fail("the drawn piece changed identity: " + pieceKeys);
        // The client's ledger takes each once and refuses a full replay of the run.
        EventLedger ledger = new EventLedger(events.size());
        for (WorkEventPacket e : events) if (!ledger.accept(e)) h.fail("a fresh event was refused: " + e);
        for (WorkEventPacket e : events) if (ledger.accept(e)) h.fail("a replayed event was accepted: " + e);
        if (SmithPresence.sent(player.getUUID()) != null) h.fail("the smith's hold was not cleared after the work ended");
        h.succeed();
    }

    // ------------------------------------------------------------------ the Smithing Guide and the tutorials

    private static Path resource(String... path) {
        return ModList.get().getModFileById(ImmersiveSmithing.MOD_ID).getFile().findResource(path);
    }

    private static JsonObject json(Path path) throws java.io.IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @GameTest(template = "empty")
    public static void theGuideCoversEveryChapterAndLesson(GameTestHelper h) throws Exception {
        if (GuideData.chapterCount() != 25) h.fail(GuideData.chapterCount() + " chapters, expected the 25 of 1.3.0");
        Path book = resource("data", ImmersiveSmithing.MOD_ID, "patchouli_books", "smithing_guide", "book.json");
        if (!Files.exists(book)) h.fail("no book.json");
        JsonObject bookJson = json(book);
        if (!bookJson.get("use_resource_pack").getAsBoolean() || !bookJson.get("i18n").getAsBoolean()) h.fail("the book is not a translatable resource-pack book");
        Set<String> entries = new HashSet<>();
        for (String chapter : GuideData.CHAPTERS) entries.add(GuideData.ENTRIES.get(chapter));
        for (Lessons lesson : Lessons.values()) entries.add(lesson.entry);
        Set<String> pageTypes = new HashSet<>();
        for (String entry : entries) {
            Path file = resource("assets", ImmersiveSmithing.MOD_ID, "patchouli_books", "smithing_guide", "en_us", "entries", entry + ".json");
            if (!Files.exists(file)) h.fail("the guide has no entry " + entry);
            for (var page : json(file).getAsJsonArray("pages")) pageTypes.add(page.getAsJsonObject().get("type").getAsString());
        }
        for (String type : pageTypes) {
            if (!type.startsWith(ImmersiveSmithing.MOD_ID + ":")) continue;
            String template = type.substring(type.indexOf(':') + 1);
            if (!Files.exists(resource("assets", ImmersiveSmithing.MOD_ID, "patchouli_books", "smithing_guide", "en_us", "templates", template + ".json"))) {
                h.fail("page type " + type + " has no template");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theAtlasCoversEveryProfileAndPattern(GameTestHelper h) {
        if (Lessons.catalog().size() != 26) h.fail(Lessons.catalog().size() + " catalog lessons, expected 26");
        if (Lessons.atlas().size() != 15) h.fail(Lessons.atlas().size() + " atlas lessons, expected 15");
        Set<String> ids = new HashSet<>();
        for (Lessons lesson : Lessons.values()) if (!ids.add(lesson.id())) h.fail("duplicate lesson id " + lesson.id());
        int bundled = 0;
        for (Map.Entry<ResourceLocation, ProcessProfile> profile : ProcessProfiles.all().entrySet()) {
            if (!profile.getKey().getNamespace().equals(ImmersiveSmithing.MOD_ID)) continue;
            bundled++;
            if (Lessons.forProfile(profile.getKey()) == null) h.fail("bundled profile " + profile.getKey() + " has no atlas lesson");
        }
        if (bundled != 15) h.fail(bundled + " bundled profiles, expected 15");
        int patterns = 0;
        for (Map.Entry<ResourceLocation, ResourceLocation> mapping : ProcessProfiles.patternMap().entrySet()) {
            if (!mapping.getKey().getNamespace().equals(ImmersiveSmithing.MOD_ID)) continue;
            patterns++;
            if (Lessons.forProfile(mapping.getValue()) == null) h.fail("pattern " + mapping.getKey() + " resolves to " + mapping.getValue() + " without a lesson");
        }
        if (patterns != 46) h.fail(patterns + " bundled anvil patterns mapped, expected 46");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyBodyClipShipsInBothMotions(GameTestHelper h) throws Exception {
        for (SmithClip clip : SmithClip.values()) {
            for (boolean reduced : new boolean[]{false, true}) {
                ResourceLocation id = clip.id(reduced);
                Path file = resource("assets", id.getNamespace(), "player_animation", id.getPath() + ".json");
                if (!Files.exists(file)) h.fail("no body clip " + id);
                JsonObject emote = json(file).getAsJsonObject("emote");
                if (emote.get("isLoop").getAsBoolean() != clip.loop) h.fail(id + " loops " + emote.get("isLoop") + ", the clip says " + clip.loop);
                if (!reduced && emote.get("endTick").getAsInt() != clip.length) h.fail(id + " ends at " + emote.get("endTick") + ", the clip is " + clip.length);
                for (var move : emote.getAsJsonArray("moves")) {
                    JsonObject m = move.getAsJsonObject();
                    if (m.has("leftLeg") || m.has("rightLeg")) h.fail(id + " keys the legs, which stay with the game");
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyRigHasTheBonesItsRendererDrives(GameTestHelper h) throws Exception {
        Map<String, List<String>> bones = Map.of(
                "forge_bellows", List.of("root", "bellows_body", "bellows_board", "bellows_handle"),
                "grindstone_wheel", List.of("root", "wheel"),
                "smithing_tongs", List.of("workpiece_anchor"));
        for (var rig : bones.entrySet()) {
            Path file = resource("assets", ImmersiveSmithing.MOD_ID, "geo", rig.getKey() + ".geo.json");
            if (!Files.exists(file)) h.fail("no rig " + rig.getKey());
            Set<String> names = new HashSet<>();
            for (var geometry : json(file).getAsJsonArray("minecraft:geometry")) {
                for (var bone : geometry.getAsJsonObject().getAsJsonArray("bones")) names.add(bone.getAsJsonObject().get("name").getAsString());
            }
            for (String bone : rig.getValue()) if (!names.contains(bone)) h.fail(rig.getKey() + " has no bone " + bone);
        }
        Path pump = resource("assets", ImmersiveSmithing.MOD_ID, "animations", "forge_bellows.animation.json");
        if (!Files.exists(pump) || !json(pump).getAsJsonObject("animations").keySet().stream().anyMatch(k -> k.endsWith("pump"))) {
            h.fail("the bellows rig has no pump clip");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyTutorialBenchIsAStructure(GameTestHelper h) throws Exception {
        for (String bench : new String[]{"workshop", "forge", "forge_anvil", "anvil_trough", "grindstone", "automation"}) {
            Path file = resource("assets", ImmersiveSmithing.MOD_ID, "ponder", bench + ".nbt");
            if (!Files.exists(file)) h.fail("no tutorial bench " + bench);
            CompoundTag tag;
            try (InputStream in = Files.newInputStream(file)) {
                tag = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            }
            if (tag.getList("size", 3).size() != 3 || tag.getList("blocks", 10).isEmpty()) h.fail(bench + " is not a structure template");
            boolean station = false;
            for (var palette : tag.getList("palette", 10)) {
                station |= ((CompoundTag) palette).getString("Name").startsWith(ImmersiveSmithing.MOD_ID + ":smiths_");
            }
            if (!station) h.fail(bench + " has no station");
        }
        h.succeed();
    }

    private LibraryIntegrationGameTests() {}
}
