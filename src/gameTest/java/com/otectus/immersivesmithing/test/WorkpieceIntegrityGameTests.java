package com.otectus.immersivesmithing.test;

import com.mojang.authlib.GameProfile;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.block.SmithsForgeBlock;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.network.packet.WorkActionPacket;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.AnvilActions;
import com.otectus.immersivesmithing.work.ForgeActions;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ProcessState;
import com.otectus.immersivesmithing.work.ShapingRules;
import com.otectus.immersivesmithing.work.SmithingActionService;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.ThermalRules;
import com.otectus.immersivesmithing.work.TroughActions;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.workpiece.HeldWorkpieces;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.otectus.immersivesmithing.workpiece.WorkpieceData;
import com.otectus.immersivesmithing.workpiece.WorkpieceState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * End-to-end workpiece ownership, reheating reliability, hand resolution, stacked-holder conservation, and
 * client-sync regressions for GitHub issue #1 and workshop state clarity.
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorkpieceIntegrityGameTests {
    private static final ResourceLocation IRON = new ResourceLocation("minecraft", "iron");
    private static final AtomicInteger SEQ = new AtomicInteger(5000);

    private static final class Smith extends FakePlayer {
        final List<String> toldKeys = new ArrayList<>();

        Smith(GameTestHelper h, BlockPos relStation) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "IntegritySmith"));
            BlockPos abs = h.absolutePos(relStation);
            setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 1.5);
            lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(abs));
        }

        @Override
        public boolean hasDisconnected() {
            return false;
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            if (message.getContents() instanceof TranslatableContents contents) {
                String key = contents.getKey();
                toldKeys.add(key.startsWith("message.immersive_smithing.")
                        ? key.substring("message.immersive_smithing.".length()) : key);
            }
        }

        void clearMessages() {
            toldKeys.clear();
        }
    }

    /**
     * Counts every live writable owner of {@code id} across all players' inventories, the forge job/rest,
     * the anvil workpiece, the trough quench slot, and nearby world item entities. Stack counts multiply
     * item-held payloads so a {@code count == 2} stack carrying {@code id} reports {@code 2}.
     */
    private static int countLiveProcessId(ServerLevel level, UUID id, List<? extends Player> players,
                                          @Nullable SmithsForgeBlockEntity forge,
                                          @Nullable SmithsAnvilBlockEntity anvil,
                                          @Nullable SmithsTroughBlockEntity trough,
                                          BlockPos arenaCenter) {
        int count = 0;
        for (Player player : players) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty() && WorkpieceCodec.getHeld(stack).map(w -> id.equals(w.id())).orElse(false)) {
                    count += stack.getCount();
                }
            }
        }
        if (forge != null) {
            if (forge.job() != null && id.equals(forge.job().id)) count++;
            if (forge.rest() != null && id.equals(forge.rest().id())) count++;
        }
        if (anvil != null && anvil.workpiece() != null && id.equals(anvil.workpiece().id())) count++;
        if (trough != null && trough.quenchPiece() != null && id.equals(trough.quenchPiece().id())) count++;
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(arenaCenter).inflate(5))) {
            ItemStack item = entity.getItem();
            if (!item.isEmpty() && WorkpieceCodec.getHeld(item).map(w -> id.equals(w.id())).orElse(false)) {
                count += item.getCount();
            }
        }
        return count;
    }

    private static void useForgeAt(ServerLevel level, BlockPos forgePos, Player player, Vec3 localHit) {
        BlockState state = level.getBlockState(forgePos);
        Direction facing = state.getValue(SmithsForgeBlock.FACING);
        Vec3 worldHit = StationLayout.toWorld(forgePos, facing, localHit);
        state.use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(worldHit, Direction.UP, forgePos, false));
    }

    private static void deliverSync(BlockEntity server, BlockEntity client) {
        ClientboundBlockEntityDataPacket packet = (ClientboundBlockEntityDataPacket) server.getUpdatePacket();
        client.onDataPacket(null, packet);
    }

    /**
     * Reproduces GitHub issue #1 and CurseForge reheating confusion:
     * 1. Smith melts iron for 2 swords (36 units), pins & commits Sword #1, heats, draws, shapes partially on anvil,
     *    lets it cool below workable, picks it up in tongs, and returns to the forge.
     * 2. Clicking BOOK or BELLOWS with loaded tongs must NOT dump the workpiece onto the reheat rest.
     * 3. Clicking the forge top TRAY (or REHEAT) with loaded tongs places Piece #1 onto the reheat rest (live count = 1).
     * 4. An immediate second right-click on TRAY with now-empty tongs while the rest holds Piece #1 must NOT silently
     *    commit a second billet from the sticky pinned plan.
     * 5. When molten metal is 0 and Piece #1 is on the rest, empty-hand right-clicking the forge must report the piece
     *    reheating on the rest rather than "forge_status_empty" ("The forge is empty").
     * 6. Permitted block removal drops exactly one Hot Workpiece with all progress intact, which reloads into tongs and
     *    finishes cleanly with exact resource conservation.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void worldViewReheatDoesNotAutoCommitSecondBilletOrHideRest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos anvilPos = h.absolutePos(SmithingRun.ANVIL);
        BlockPos troughPos = h.absolutePos(SmithingRun.TROUGH);
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.ANVIL, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        h.setBlock(SmithingRun.TROUGH, ModBlocks.SMITHS_TROUGH.get().defaultBlockState());

        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);
        SmithsTroughBlockEntity trough = (SmithsTroughBlockEntity) level.getBlockEntity(troughPos);

        Smith smith = new Smith(h, SmithingRun.FORGE);
        smith.setGameMode(GameType.SURVIVAL);
        SmithingRecipe sword = SmithingRun.recipe(Items.IRON_SWORD);

        forge.refundCast(sword.metalUnits() * 2, IRON); // 36 units (enough for 2 swords)
        SmithingRun.light(forge);
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON)));
        smith.getInventory().setItem(9, new ItemStack(Items.STICK, 2));

        forge.setPlan(sword.getId());
        ForgeActions.commit(smith, forge, InteractionHand.MAIN_HAND);
        h.assertTrue(forge.job() != null && smith.getInventory().countItem(Items.STICK) == 1, "Committed first sword billet");
        UUID pieceId = forge.job().id;
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Exactly 1 owner while committed on tray");

        SmithingRun.heatEvenly(h, smith, forge);
        ForgeActions.draw(smith, forge, InteractionHand.MAIN_HAND, -1);
        h.assertTrue(forge.job() == null && forge.moltenUnits() == sword.metalUnits(),
                "Draw consumed exactly 18 reserved units, leaving 18 free molten units");
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Exactly 1 owner in tongs after draw");

        // Work two blows on the anvil, then let the piece cool below workable.
        AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Exactly 1 owner on anvil");
        ItemStack emptyTongs = smith.getMainHandItem();
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.hammer(SmithingTier.IRON)));
        smith.setItemInHand(InteractionHand.OFF_HAND, emptyTongs);
        WorkLeases.Lease lease = WorkLeases.acquire(smith, anvilPos, WorkLeases.Station.ANVIL, false);
        ProcessState stateOnAnvil = anvil.workpiece().process();
        int firstOp = ShapingRules.nextOperation(stateOnAnvil);
        ProcessProfile.Operation opDef = stateOnAnvil.profile.operations().get(firstOp);
        SmithingRun.tick(h, anvil, 15);
        AnvilActions.strike(smith, anvil, lease, firstOp, opDef.centerU(), opDef.centerV(), false, 1);
        int savedProgress = anvil.workpiece().process().progress();
        int savedPrep = anvil.workpiece().process().heatPrep;
        h.assertTrue(savedProgress > 0 && !anvil.workpiece().process().allComplete(), "Partial shaping progress recorded");

        // Cool below workable on the anvil, then lift into main-hand tongs.
        SmithingRun.tick(h, anvil, 1200);
        h.assertTrue(!anvil.workpiece().process().thermal.workable(ThermalRules.coolest(anvil.currentHeat())),
                "Piece cooled below workable heat on anvil");
        smith.setItemInHand(InteractionHand.MAIN_HAND, smith.getOffhandItem());
        smith.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        AnvilActions.take(smith, anvil, InteractionHand.MAIN_HAND);
        h.assertTrue(WorkpieceCodec.isHolding(smith.getMainHandItem()) && !anvil.hasWorkpiece(),
                "Cooled half-shaped piece lifted into tongs");
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Exactly 1 owner in tongs before returning to forge");

        // Clicking BOOK or BELLOWS with loaded tongs must NOT dump the workpiece into the reheat rest.
        useForgeAt(level, forgePos, smith, StationLayout.BOOK_CENTER);
        useForgeAt(level, forgePos, smith, StationLayout.BELLOWS_HANDLE);
        h.assertTrue(!forge.restOccupied() && WorkpieceCodec.isHolding(smith.getMainHandItem()),
                "Clicking pattern book or bellows with loaded tongs must not dump workpiece onto rest");

        // Clicking the top TRAY with loaded tongs places Piece #1 onto the reheat rest.
        useForgeAt(level, forgePos, smith, StationLayout.TRAY_CENTER);
        h.assertTrue(forge.restOccupied() && !WorkpieceCodec.isHolding(smith.getMainHandItem()),
                "Tray click with loaded tongs placed cooled piece onto reheat rest");
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Exactly 1 owner on forge reheat rest");

        // Immediate second right-click on TRAY with now-empty tongs must NOT auto-commit a second billet!
        smith.clearMessages();
        useForgeAt(level, forgePos, smith, StationLayout.TRAY_CENTER);
        h.assertTrue(forge.job() == null && smith.getInventory().countItem(Items.STICK) == 1 && forge.availableUnits() == sword.metalUnits(),
                "Second click on tray while rest is occupied must NEVER silently commit a second billet");
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                "Single ownership of Piece #1 preserved after second tray click");

        // Ensure piece is on the rest, drain remaining free molten metal via castUnits, and verify empty-hand describe().
        if (!forge.restOccupied()) {
            useForgeAt(level, forgePos, smith, StationLayout.REST_CENTER);
        }
        h.assertTrue(forge.castUnits(forge.moltenUnits()) && forge.moltenUnits() == 0, "Remaining molten metal cast out");
        ItemStack heldTongs = smith.getMainHandItem();
        smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        smith.clearMessages();
        useForgeAt(level, forgePos, smith, StationLayout.TRAY_CENTER);
        h.assertTrue(!smith.toldKeys.contains("forge_status_empty"),
                "Forge holding a piece on the reheat rest must never say forge_status_empty: " + smith.toldKeys);

        // Permitted removal of forge (moltenUnits == 0, job == null) drops exactly one Hot Workpiece with progress intact.
        h.setBlock(SmithingRun.FORGE, Blocks.AIR.defaultBlockState());
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), null, anvil, trough, forgePos) == 1,
                "Breaking occupied rest forge drops exactly 1 Hot Workpiece");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(forgePos).inflate(3)).stream()
                .filter(e -> e.getItem().is(ModItems.HOT_WORKPIECE.get())).toList();
        h.assertTrue(drops.size() == 1, "Exactly one Hot Workpiece entity dropped");
        smith.setItemInHand(InteractionHand.MAIN_HAND, heldTongs);
        smith.getInventory().add(drops.get(0).getItem().copy());
        drops.forEach(ItemEntity::discard);

        // Reload Hot Workpiece into empty tongs in air, tick HeldWorkpieces, reheat, finish shaping, quench, fit, collect.
        heldTongs.use(level, smith, InteractionHand.MAIN_HAND);
        HeldWorkpieces.tick(smith.getMainHandItem(), level);
        WorkpieceData recovered = WorkpieceCodec.getHeld(smith.getMainHandItem()).orElseThrow();
        h.assertTrue(recovered.id().equals(pieceId) && recovered.process().progress() == savedProgress
                        && recovered.process().heatPrep == savedPrep,
                "Recovered piece kept exact UUID, shaping progress, and heat preparation");

        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithingRun.light(forge);
        AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
        SmithingRun.shape(h, smith, forge, anvil);
        smith.setItemInHand(InteractionHand.MAIN_HAND, smith.getOffhandItem());
        smith.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        AnvilActions.take(smith, anvil, InteractionHand.MAIN_HAND);
        trough.addBucket();
        SmithingRun.quench(h, smith, trough);
        AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
        AnvilActions.fit(smith, anvil, -1, 0);
        AnvilActions.collect(smith, anvil);

        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), forge, anvil, trough, forgePos) == 0,
                "Completed workpiece has 0 live unfinished copies after collection");
        ItemStack finishedSword = findFirst(smith, Items.IRON_SWORD);
        h.assertTrue(smith.getInventory().countItem(Items.IRON_SWORD) == 1
                        && smith.getInventory().countItem(Items.STICK) == 1
                        && !finishedSword.isEmpty()
                        && QualityData.get(finishedSword).isPresent(),
                "Finished exactly 1 graded iron sword and conserved the unused second stick");
        WorkLeases.release(smith, null);
        h.succeed();
    }

    private static ItemStack findFirst(Player player, net.minecraft.world.item.Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) return s;
        }
        return ItemStack.EMPTY;
    }

    /**
     * Explicit preferred-hand calls across all four tongs tiers must never silently consume or overwrite a different
     * workpiece held in the opposite hand after a hotbar swap.
     */
    @GameTest(template = "empty")
    public static void explicitPreferredHandNeverStealsOppositeHandWorkpiece(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos anvilPos = h.absolutePos(SmithingRun.ANVIL);
        BlockPos troughPos = h.absolutePos(SmithingRun.TROUGH);
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.ANVIL, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        h.setBlock(SmithingRun.TROUGH, ModBlocks.SMITHS_TROUGH.get().defaultBlockState());

        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);
        SmithsTroughBlockEntity trough = (SmithsTroughBlockEntity) level.getBlockEntity(troughPos);
        trough.addBucket();

        for (SmithingTier tier : SmithingTier.values()) {
            Smith smith = new Smith(h, SmithingRun.FORGE);
            WorkpieceData offhandPiece = TestSupport.workpiece(new ItemStack(Items.IRON_AXE), 75, -1, false, WorkpieceState.SHAPED);
            UUID offId = offhandPiece.id();

            // Main hand holds EMPTY tongs (e.g. player swapped hotbar slot); offhand holds LOADED tongs.
            ItemStack mainEmpty = new ItemStack(ModItems.tongs(tier));
            ItemStack offLoaded = new ItemStack(ModItems.tongs(tier));
            WorkpieceCodec.setHeld(offLoaded, offhandPiece);
            smith.setItemInHand(InteractionHand.MAIN_HAND, mainEmpty);
            smith.setItemInHand(InteractionHand.OFF_HAND, offLoaded);

            ForgeActions.restPlace(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(!forge.restOccupied() && WorkpieceCodec.isHolding(smith.getOffhandItem()),
                    tier + ": explicit MAIN_HAND restPlace must not steal OFF_HAND workpiece");

            AnvilActions.place(smith, anvil, InteractionHand.MAIN_HAND);
            h.assertTrue(!anvil.isOccupied() && WorkpieceCodec.isHolding(smith.getOffhandItem()),
                    tier + ": explicit MAIN_HAND anvil place must not steal OFF_HAND workpiece");

            TroughActions.lower(smith, trough, InteractionHand.MAIN_HAND);
            h.assertTrue(!trough.occupied() && WorkpieceCodec.isHolding(smith.getOffhandItem()),
                    tier + ": explicit MAIN_HAND trough lower must not steal OFF_HAND workpiece");

            h.assertTrue(countLiveProcessId(level, offId, List.of(smith), forge, anvil, trough, forgePos) == 1,
                    tier + ": offhand workpiece remained single-owned throughout");

            // Reverse: station holds a piece, main hand holds LOADED tongs, offhand holds EMPTY tongs.
            // Explicit MAIN_HAND take/lift must refuse instead of silently writing into OFF_HAND.
            WorkpieceData restPiece = TestSupport.workpiece(new ItemStack(Items.IRON_PICKAXE), 80, -1, false, WorkpieceState.FORGED);
            forge.placeOnRest(restPiece);
            smith.setItemInHand(InteractionHand.MAIN_HAND, offLoaded);
            smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.tongs(tier)));

            ForgeActions.restTake(smith, forge, InteractionHand.MAIN_HAND);
            h.assertTrue(forge.restOccupied() && !WorkpieceCodec.isHolding(smith.getOffhandItem()),
                    tier + ": explicit MAIN_HAND restTake with loaded main tongs must not silently write to OFF_HAND");
            forge.takeFromRest();
            WorkLeases.release(smith, null);
        }
        h.succeed();
    }

    /**
     * Station transfers must reject overwriting occupied slots, reject or split stacked tongs (count > 1) so one
     * process ID never multiplies across a stack, and prevent two players or timed cooling ticks from duplicating
     * a piece across transfers and save/reload.
     */
    @GameTest(template = "empty")
    public static void transfersPreventStationOverwriteStackedTongsDuplicationAndRace(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos anvilPos = h.absolutePos(SmithingRun.ANVIL);
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.ANVIL, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());

        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);

        WorkpieceData pieceA = TestSupport.workpiece(new ItemStack(Items.IRON_SWORD), 75, -1, false, WorkpieceState.FORGED);
        WorkpieceData pieceB = TestSupport.workpiece(new ItemStack(Items.IRON_AXE), 80, -1, false, WorkpieceState.FORGED);

        // 1. Direct station overwrite guards: occupied rest and occupied anvil (including finished output) must refuse overwrite.
        forge.placeOnRest(pieceA);
        forge.placeOnRest(pieceB);
        h.assertTrue(forge.rest() != null && forge.rest().id().equals(pieceA.id()),
                "Forge rest must not silently overwrite an existing reheating workpiece");

        anvil.setOutput(new ItemStack(Items.IRON_SWORD));
        anvil.setWorkpiece(pieceB);
        h.assertTrue(anvil.hasOutput() && anvil.workpiece() == null,
                "Anvil holding finished output must not accept an overlapping workpiece");
        anvil.takeOutput();

        // 2. Admin/command-stacked empty tongs (count == 2) taking from rest must NEVER produce 2 copies of pieceA!
        Smith smithA = new Smith(h, SmithingRun.FORGE);
        Smith smithB = new Smith(h, SmithingRun.FORGE);
        smithA.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON), 2));
        ForgeActions.restTake(smithA, forge, InteractionHand.MAIN_HAND);
        int copiesAfterStackedTake = countLiveProcessId(level, pieceA.id(), List.of(smithA, smithB), forge, anvil, null, forgePos);
        h.assertTrue(copiesAfterStackedTake == 1,
                "Stacked empty tongs (count=2) must never duplicate a workpiece into 2 copies, got " + copiesAfterStackedTake);

        // Ensure pieceA is back on rest for two-player race check.
        if (!forge.restOccupied()) {
            smithA.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON)));
            WorkpieceCodec.setHeld(smithA.getMainHandItem(), pieceA);
            ForgeActions.restPlace(smithA, forge, InteractionHand.MAIN_HAND);
        }
        smithA.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON)));
        smithB.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON)));

        int instance = forge.instanceId();
        SmithingActionService.handle(smithA, new WorkActionPacket(forgePos, instance, WorkAction.REST_TAKE,
                SEQ.incrementAndGet(), -1, 0F, 0F, 0));
        SmithingActionService.handle(smithB, new WorkActionPacket(forgePos, instance, WorkAction.REST_TAKE,
                SEQ.incrementAndGet(), -1, 0F, 0F, 0));
        h.assertTrue(countLiveProcessId(level, pieceA.id(), List.of(smithA, smithB), forge, anvil, null, forgePos) == 1,
                "Concurrent REST_TAKE by two smiths yields exactly 1 owner");

        // Timed tick after placing onto anvil must not resurrect piece in tongs, and save/reload preserves exact ID.
        ItemStack tongsA = smithA.getMainHandItem();
        AnvilActions.place(smithA, anvil, InteractionHand.MAIN_HAND);
        HeldWorkpieces.tick(tongsA, level);
        h.assertTrue(!WorkpieceCodec.isHolding(tongsA) && anvil.workpiece() != null && anvil.workpiece().id().equals(pieceA.id()),
                "HeldWorkpieces.tick after transfer never writes transferred piece back to tongs");

        CompoundTag savedAnvil = anvil.saveWithFullMetadata();
        level.removeBlockEntity(anvilPos);
        anvil = (SmithsAnvilBlockEntity) BlockEntity.loadStatic(anvilPos, level.getBlockState(anvilPos), savedAnvil);
        level.setBlockEntity(anvil);
        h.assertTrue(countLiveProcessId(level, pieceA.id(), List.of(smithA, smithB), forge, anvil, null, forgePos) == 1,
                "Single ownership preserved across anvil save/reload");

        WorkLeases.release(smithA, null);
        WorkLeases.release(smithB, null);
        h.succeed();
    }

    /**
     * Unreadable raw payloads in the forge (Rest and Job) and trough (Quench) must sync their occupancy to detached
     * client block entities so client HUDs and controls never treat occupied unreadable slots as empty.
     */
    @GameTest(template = "empty")
    public static void unreadableForgeAndTroughPayloadsSyncOccupancyToClients(GameTestHelper h) {
        h.setBlock(SmithingRun.FORGE, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(SmithingRun.TROUGH, ModBlocks.SMITHS_TROUGH.get().defaultBlockState());
        BlockPos forgePos = h.absolutePos(SmithingRun.FORGE);
        BlockPos troughPos = h.absolutePos(SmithingRun.TROUGH);

        SmithsForgeBlockEntity serverForge = (SmithsForgeBlockEntity) h.getLevel().getBlockEntity(forgePos);
        SmithsTroughBlockEntity serverTrough = (SmithsTroughBlockEntity) h.getLevel().getBlockEntity(troughPos);

        CompoundTag futurePiece = WorkMigrationGameTests.oldPayload(2, "FORGED", 50, 0, "minecraft:iron_sword");
        futurePiece.putInt("Version", 99);

        CompoundTag missingItem = new CompoundTag();
        missingItem.putString("id", "missingmod:phantom_halberd");
        missingItem.putByte("Count", (byte) 1);
        CompoundTag badJob = new CompoundTag();
        badJob.putUUID("Id", UUID.randomUUID());
        badJob.putUUID("Owner", UUID.randomUUID());
        badJob.putString("Recipe", "missingmod:phantom");
        badJob.putString("Family", "minecraft:iron");
        badJob.putString("Pattern", "immersive_smithing:sword");
        badJob.put("Target", missingItem);

        CompoundTag forgeTag = serverForge.saveWithFullMetadata();
        forgeTag.put("Rest", futurePiece.copy());
        forgeTag.put("Job", badJob);
        serverForge.load(forgeTag);
        h.assertTrue(serverForge.restOccupied() && serverForge.hasUnreadableJob(), "Server forge holds unreadable rest and job");

        CompoundTag troughTag = serverTrough.saveWithFullMetadata();
        troughTag.put("Quench", futurePiece.copy());
        serverTrough.load(troughTag);
        h.assertTrue(serverTrough.occupied(), "Server trough holds unreadable quench piece");

        SmithsForgeBlockEntity clientForge = new SmithsForgeBlockEntity(forgePos, serverForge.getBlockState());
        SmithsTroughBlockEntity clientTrough = new SmithsTroughBlockEntity(troughPos, serverTrough.getBlockState());
        deliverSync(serverForge, clientForge);
        deliverSync(serverTrough, clientTrough);

        h.assertTrue(clientForge.restOccupied(), "Client forge sees unreadable rest occupancy after update packet");
        h.assertTrue(clientForge.hasUnreadableJob(), "Client forge sees unreadable job occupancy after update packet");
        h.assertTrue(clientTrough.occupied(), "Client trough sees unreadable quench occupancy after update packet");
        h.succeed();
    }

    /**
     * Sneak-using loaded tongs in the air safely unloads the workpiece into a single Hot Workpiece item in inventory
     * (refusing cleanly when inventory is full), preserving exact process ID, heat, progress, and tongs durability/enchantments.
     */
    @GameTest(template = "empty")
    public static void sneakUseUnloadsTongsSafelyWithoutLossOrDuplication(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(SmithingRun.FORGE);
        Smith smith = new Smith(h, SmithingRun.FORGE);

        ItemStack tongs = new ItemStack(ModItems.tongs(SmithingTier.DIAMOND));
        tongs.setDamageValue(17);
        tongs.enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 2);
        WorkpieceData piece = TestSupport.workpiece(new ItemStack(Items.IRON_SWORD), 78, -1, false, WorkpieceState.FORGED);
        ProcessState shaped = piece.process().copy();
        shaped.work[0] = 65;
        piece = piece.withProcess(shaped);
        UUID pieceId = piece.id();
        int[] beforeHeat = piece.process().heat.clone();
        WorkpieceCodec.setHeld(tongs, piece);
        smith.setItemInHand(InteractionHand.MAIN_HAND, tongs);

        // Fill every remaining main-inventory slot (1..35) so inventory is full: sneak-use must refuse with zero loss.
        for (int i = 1; i < smith.getInventory().items.size(); i++) {
            smith.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        smith.setShiftKeyDown(true);
        smith.getMainHandItem().use(level, smith, InteractionHand.MAIN_HAND);
        h.assertTrue(WorkpieceCodec.isHolding(smith.getMainHandItem()) && smith.toldKeys.contains("inventory_full_unload"),
                "Full inventory refuses tongs unload without losing the workpiece: " + smith.toldKeys);
        h.assertTrue(countLiveProcessId(level, pieceId, List.of(smith), null, null, null, center) == 1,
                "Single ownership preserved when full-inventory unload is refused");

        // Free one slot and sneak-use again: unloads into 1 Hot Workpiece while preserving tongs damage & enchantments.
        smith.getInventory().items.set(1, ItemStack.EMPTY);
        smith.clearMessages();
        smith.getMainHandItem().use(level, smith, InteractionHand.MAIN_HAND);
        h.assertTrue(!WorkpieceCodec.isHolding(smith.getMainHandItem())
                        && smith.getMainHandItem().getDamageValue() == 17
                        && smith.getMainHandItem().getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING) == 2,
                "Tongs unloaded cleanly while keeping exact durability and Unbreaking enchantment");
        h.assertTrue(smith.getInventory().getItem(1).is(ModItems.HOT_WORKPIECE.get())
                        && countLiveProcessId(level, pieceId, List.of(smith), null, null, null, center) == 1,
                "Exactly 1 Hot Workpiece in inventory and 0 ground duplicates");

        WorkpieceData unloaded = WorkpieceCodec.getHeld(smith.getInventory().getItem(1)).orElseThrow();
        h.assertTrue(unloaded.id().equals(pieceId) && unloaded.process().work[0] == 65
                        && Arrays.equals(unloaded.process().heat, beforeHeat),
                "Unloaded Hot Workpiece preserved exact UUID, shaping progress, and heat");

        // Normal (non-sneak) use in air with empty tongs grips the Hot Workpiece back into the tongs.
        smith.setShiftKeyDown(false);
        smith.getMainHandItem().use(level, smith, InteractionHand.MAIN_HAND);
        h.assertTrue(WorkpieceCodec.isHolding(smith.getMainHandItem()) && smith.getInventory().getItem(1).isEmpty()
                        && countLiveProcessId(level, pieceId, List.of(smith), null, null, null, center) == 1,
                "Empty tongs in air gripped the Hot Workpiece back with single ownership");
        h.succeed();
    }

    /**
     * Grindstone refinement preserves nominal max durability, existing damage (no free repair), enchantments, custom names,
     * and external Durability Rarity NBT tags across passes, charges XP only on completed passes, enforces the 100 cap and
     * Faulty refusal, and UpgradeStackData preserves and rescales Durability Rarity tags across structural upgrades.
     */
    @GameTest(template = "empty")
    public static void grindstoneRefinementAndDurabilityRarityCoexistence(GameTestHelper h) {
        BlockPos stoneRel = new BlockPos(2, 1, 2);
        h.setBlock(stoneRel, ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());
        BlockPos stonePos = h.absolutePos(stoneRel);
        var stone = (com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity) h.getLevel().getBlockEntity(stonePos);

        Smith smith = new Smith(h, stoneRel);
        smith.setGameMode(GameType.SURVIVAL);
        smith.giveExperienceLevels(20);

        // 1. Looted/ungraded damaged sword carrying Durability Rarity tags + enchantment + custom name.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(45);
        sword.setHoverName(Component.literal(" heirloom "));
        sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 3);
        sword.getOrCreateTag().putString(com.otectus.immersivesmithing.compat.DurabilityRarityCompat.RARITY_CLASS_TAG, "EPIC");
        sword.getOrCreateTag().putInt(com.otectus.immersivesmithing.compat.DurabilityRarityCompat.RARITY_MAX_TAG, 325);
        int nominalMax = sword.getMaxDamage();

        smith.setItemInHand(InteractionHand.MAIN_HAND, sword);
        com.otectus.immersivesmithing.work.GrindstoneActions.place(smith, stone, InteractionHand.MAIN_HAND);
        h.assertTrue(!stone.piece().isEmpty() && smith.getMainHandItem().isEmpty(), "Sword placed on grindstone");

        // Interrupted pass must charge 0 XP and leave quality unapplied.
        int xpBefore = smith.experienceLevel;
        com.otectus.immersivesmithing.work.GrindstoneActions.hold(smith, stone);
        for (int i = 0; i < 5; i++) com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity.serverTick(
                h.getLevel(), stonePos, stone.getBlockState(), stone);
        com.otectus.immersivesmithing.work.GrindstoneActions.stop(smith, stone);
        h.assertTrue(smith.experienceLevel == xpBefore && QualityData.get(stone.piece()).isEmpty(),
                "Interrupted grindstone pass charges 0 XP and applies no score");

        // Complete one durability pass from ungraded Standard (50 -> 55).
        int expectedCost = com.otectus.immersivesmithing.block.SmithsGrindstoneBlock.levelCost(smith, stone.piece(), 50);
        com.otectus.immersivesmithing.work.GrindstoneActions.hold(smith, stone);
        int ticksNeeded = stone.passTicks() + 2;
        for (int i = 0; i < ticksNeeded; i++) {
            if (i % 5 == 0 && stone.contact() != null) com.otectus.immersivesmithing.work.GrindstoneActions.hold(smith, stone);
            com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity.serverTick(
                    h.getLevel(), stonePos, stone.getBlockState(), stone);
        }
        QualityData afterPass = QualityData.get(stone.piece()).orElseThrow();
        h.assertTrue(afterPass.forgeScore() == 55 && afterPass.anvilScore() == 50,
                "Neutral ungraded sword refined durability 50 -> 55 while keeping anvil 50: " + afterPass);
        h.assertTrue(smith.experienceLevel == xpBefore - expectedCost,
                "Exact XP cost charged once upon completed pass");
        h.assertTrue(stone.piece().getDamageValue() == 45 && stone.piece().getMaxDamage() == nominalMax,
                "Refinement neither repaired existing damage nor altered nominal max durability");
        h.assertTrue("EPIC".equals(stone.piece().getTag().getString("rarity_class"))
                        && stone.piece().getTag().getInt("rarity_max_durability") == 325
                        && stone.piece().getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS) == 3,
                "Durability Rarity tags and Sharpness III preserved untouched across grindstone pass");

        // Cap enforcement at 100 and Faulty refusal.
        new QualityData(100, 82, false).apply(stone.piece());
        int xpAtCap = smith.experienceLevel;
        smith.clearMessages();
        com.otectus.immersivesmithing.work.GrindstoneActions.hold(smith, stone);
        h.assertTrue(stone.contact() == null && smith.experienceLevel == xpAtCap && smith.toldKeys.contains("grindstone_maxed"),
                "100/100 aspect refused cleanly with 0 XP spent");

        com.otectus.immersivesmithing.work.GrindstoneActions.take(smith, stone);
        ItemStack refinedSword = smith.getMainHandItem().copy();
        h.assertTrue(refinedSword.is(Items.IRON_SWORD), "Refined sword returned to smith inventory");
        ItemStack faulty = new ItemStack(Items.IRON_AXE);
        new QualityData(40, 40, true).apply(faulty);
        smith.setItemInHand(InteractionHand.MAIN_HAND, faulty);
        smith.clearMessages();
        com.otectus.immersivesmithing.work.GrindstoneActions.place(smith, stone, InteractionHand.MAIN_HAND);
        h.assertTrue(stone.piece().isEmpty() && smith.toldKeys.contains("grindstone_faulty"),
                "Faulty item refused at grindstone placement");

        // Structural upgrade preserves rarity_class and rescales rarity_max_durability to target's nominal base durability.
        ItemStack upgraded = new ItemStack(Items.DIAMOND_SWORD);
        com.otectus.immersivesmithing.recipe.UpgradeStackData.transfer(refinedSword, upgraded);
        int expectedScaledMax = (int) Math.round(325.0 * new ItemStack(Items.DIAMOND_SWORD).getMaxDamage()
                / (double) new ItemStack(Items.IRON_SWORD).getMaxDamage());
        h.assertTrue("EPIC".equals(upgraded.getTag().getString("rarity_class"))
                        && upgraded.getTag().getInt("rarity_max_durability") == expectedScaledMax,
                "Structural upgrade preserved rarity_class EPIC and scaled rarity_max_durability to " + expectedScaledMax);

        WorkLeases.release(smith, null);
        h.succeed();
    }

    /**
     * Verifies vanilla Gold, Copper, and Netherite coverage, workshop tool-tier separation, and nonmetal isolation:
     * Gold and Netherite equipment are forgeable out of the box (Netherite direct lava-only without template/diamond base),
     * Copper melts/casts without fabricating nonexistent vanilla copper tools, Smithing Tongs/Hammers are workshop tools
     * (never forged as molten equipment), and Stone/Diamond equipment keeps native nonmetal crafting.
     */
    @GameTest(template = "empty")
    public static void vanillaMetalCoverageAndNonmetalSeparationVerified(GameTestHelper h) {
        var data = com.otectus.immersivesmithing.recipe.SmithingData.current();
        ResourceLocation gold = new ResourceLocation("minecraft", "gold");
        ResourceLocation copper = new ResourceLocation("minecraft", "copper");
        ResourceLocation netherite = new ResourceLocation("minecraft", "netherite");

        h.assertTrue(data.materials().family(IRON).isPresent()
                        && data.materials().family(gold).isPresent()
                        && data.materials().family(copper).isPresent()
                        && data.materials().family(netherite).isPresent(),
                "Built-in Iron, Gold, Copper, and Netherite material families are active");

        var netheriteFam = data.materials().family(netherite).orElseThrow();
        h.assertTrue(!netheriteFam.requiresIgnition() && netheriteFam.requiredFuelTag() != null,
                "Netherite requires high-heat lava fuel tag without flint ignition");

        for (net.minecraft.world.item.Item goldItem : List.of(
                Items.GOLDEN_SWORD, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE,
                Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS)) {
            h.assertTrue(!data.recipesProducing(goldItem).isEmpty()
                            && data.recipesProducing(goldItem).get(0).family().equals(gold),
                    "Gold equipment is forgeable under minecraft:gold: " + goldItem);
        }

        for (net.minecraft.world.item.Item nethItem : List.of(
                Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE,
                Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS)) {
            var recipes = data.recipesProducing(nethItem);
            h.assertTrue(!recipes.isEmpty() && recipes.get(0).family().equals(netherite)
                            && recipes.get(0).auxiliary().stream().noneMatch(com.otectus.immersivesmithing.recipe.AuxiliaryIngredient::consumesEquipment),
                    "Netherite equipment uses direct lava-only forging without diamond base item: " + nethItem);
        }

        var copperEntry = data.materials().lookup(Items.COPPER_INGOT);
        h.assertTrue(copperEntry != null && copperEntry.family().equals(copper) && copperEntry.units() == 9,
                "Copper ingot resolves to 9 units of minecraft:copper");
        h.assertTrue(data.recipesFor(copper).stream().noneMatch(r -> "minecraft".equals(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.resultItem()).getNamespace())),
                "No fabricated vanilla copper tools exist");

        for (SmithingTier tier : SmithingTier.values()) {
            h.assertTrue(data.recipesProducing(ModItems.tongs(tier)).isEmpty()
                            && data.recipesProducing(ModItems.hammer(tier)).isEmpty(),
                    "Workshop tools (" + tier + ") are crafted tools, not forged molten equipment");
        }

        for (net.minecraft.world.item.Item nonMetal : List.of(
                Items.STONE_SWORD, Items.STONE_PICKAXE, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_CHESTPLATE)) {
            h.assertTrue(data.recipesProducing(nonMetal).isEmpty(),
                    "Nonmetal Stone/Diamond equipment is never treated as molten metal: " + nonMetal);
        }
        h.succeed();
    }

    private WorkpieceIntegrityGameTests() {}
}
