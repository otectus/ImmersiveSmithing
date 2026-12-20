package com.otectus.immersivesmithing.test;

import com.mojang.authlib.GameProfile;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.block.SmithsForgeBlock;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.item.SmithingTier;
import com.otectus.immersivesmithing.minigame.SessionManager;
import com.otectus.immersivesmithing.minigame.SmithingSession;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.StationLayout;
import com.otectus.immersivesmithing.work.StationLayout.ForgePart;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IronAndGuideRegressionGameTests {
    private static final ResourceLocation IRON_FAMILY = ResourceLocation.fromNamespaceAndPath("minecraft", "iron");
    private static final double EPS = 1.0E-6;

    static final class Smith extends FakePlayer {
        final List<String> toldKeys = new ArrayList<>();

        Smith(GameTestHelper h, BlockPos relStation) {
            super(h.getLevel(), new GameProfile(UUID.randomUUID(), "RegressionSmith"));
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

    static Vec3 px(double x, double y, double z) {
        return new Vec3(x / 16.0, y / 16.0, z / 16.0);
    }

    static InteractionResult useForgeLocal(ServerLevel level, Smith smith, BlockPos absPos, Direction facing, Vec3 localPx, Direction hitFace) {
        Vec3 world = StationLayout.toWorld(absPos, facing, localPx);
        BlockHitResult hit = new BlockHitResult(world, hitFace, absPos, false);
        BlockState state = level.getBlockState(absPos);
        ItemInteractionResult itemRes = state.useItemOn(smith.getMainHandItem(), level, smith, InteractionHand.MAIN_HAND, hit);
        if (itemRes == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return state.useWithoutItem(level, smith, hit);
        }
        return itemRes.result();
    }

    static InteractionResult useStationCenter(ServerLevel level, Smith smith, BlockPos absPos) {
        Vec3 world = Vec3.atCenterOf(absPos);
        BlockHitResult hit = new BlockHitResult(world, Direction.UP, absPos, false);
        BlockState state = level.getBlockState(absPos);
        ItemInteractionResult itemRes = state.useItemOn(smith.getMainHandItem(), level, smith, InteractionHand.MAIN_HAND, hit);
        if (itemRes == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return state.useWithoutItem(level, smith, hit);
        }
        return itemRes.result();
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> boolean tickEntityOnce(ServerLevel level, BlockPos pos, T be) {
        BlockState state = level.getBlockState(pos);
        BlockEntityTicker<T> ticker = state.getTicker(level, (BlockEntityType<T>) be.getType());
        if (ticker == null) return false;
        ticker.tick(level, pos, state, be);
        return true;
    }

    @GameTest(template = "empty")
    public static void stationLayoutBookBoundariesMatchAcrossFacings(GameTestHelper h) {
        BlockPos abs = h.absolutePos(TestSupport.STATION);
        List<Vec3> locals = List.of(
                px(1.5, 14.0, 6.0),
                px(3.0, 12.0, 6.0),
                px(3.0 - 1.0E-4, 12.0, 6.0),
                px(3.0 + 1.0E-4, 12.0, 6.0),
                px(1.5, 14.0, 10.75),
                px(2.75, 14.0, 12.5),
                px(3.0, 10.0, 10.0),
                px(3.0, 10.0, 5.0),
                px(1.5, 14.0, 14.5),
                px(8.0, 14.0, 14.5),
                px(13.0, 12.0, 8.0)
        );
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (Vec3 local : locals) {
                Vec3 world = StationLayout.toWorld(abs, facing, local);
                Vec3 back = StationLayout.toLocal(abs, facing, world);
                h.assertTrue(Math.abs(back.x - local.x) < EPS && Math.abs(back.y - local.y) < EPS && Math.abs(back.z - local.z) < EPS,
                        "World/local round-trip failed for facing=" + facing + " local=" + local);
                h.assertTrue(StationLayout.forgePart(local) == StationLayout.forgePart(back),
                        "Part round-trip mismatch for facing=" + facing + " local=" + local);
            }
        }
        h.assertTrue(StationLayout.forgePart(px(1.5, 14.0, 6.0)) == ForgePart.BOOK, "Book center");
        h.assertTrue(StationLayout.forgePart(px(3.0, 12.0, 6.0)) == ForgePart.BOOK, "Book inner wall");
        h.assertTrue(StationLayout.forgePart(px(3.0 - 1.0E-4, 12.0, 6.0)) == ForgePart.BOOK, "Book inner wall -eps");
        h.assertTrue(StationLayout.forgePart(px(3.0 + 1.0E-4, 12.0, 6.0)) == ForgePart.BOOK, "Book inner wall +eps");
        h.assertTrue(StationLayout.forgePart(px(1.5, 14.0, 10.75)) == ForgePart.BOOK, "Pinned drawing center");
        h.assertTrue(StationLayout.forgePart(px(2.75, 14.0, 12.5)) == ForgePart.BOOK, "Pinned drawing corner");
        h.assertTrue(StationLayout.forgePart(px(3.0, 10.0, 10.0)) == ForgePart.BASIN, "Basin floor");
        h.assertTrue(StationLayout.forgePart(px(3.0, 10.0, 5.0)) == ForgePart.TRAY, "Tray floor");
        h.assertTrue(StationLayout.forgePart(px(1.5, 14.0, 14.5)) == ForgePart.BASIN, "Back rim left");
        h.assertTrue(StationLayout.forgePart(px(8.0, 14.0, 14.5)) == ForgePart.BASIN, "Back rim center");
        h.assertTrue(StationLayout.forgePart(px(13.0, 12.0, 8.0)) == ForgePart.SUPPLY, "Supply inner wall");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void forgeRimBookAndPinnedDrawingAcrossFacings(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = TestSupport.STATION;
        BlockPos abs = h.absolutePos(rel);
        SmithingRecipe ironSword = SmithingRun.recipe(Items.IRON_SWORD);

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            h.setBlock(rel, Blocks.AIR.defaultBlockState());
            h.setBlock(rel, ModBlocks.SMITHS_FORGE.get().defaultBlockState().setValue(SmithsForgeBlock.FACING, facing));
            SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(abs);
            h.assertTrue(forge != null, "Forge BE missing for facing " + facing);

            Smith smith = new Smith(h, rel);
            smith.setGameMode(GameType.SURVIVAL);
            smith.getInventory().setItem(9, new ItemStack(Items.STICK, 8));

            smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useForgeLocal(level, smith, abs, facing, px(3.0, 12.0, 6.0), Direction.UP);
            h.assertTrue(smith.toldKeys.contains("forge_empty"), facing + " empty hand book click gives forge_empty: " + smith.toldKeys);
            h.assertTrue(SessionManager.byPlayer(smith.getUUID()).isEmpty(), facing + " empty forge does not open session");

            smith.clearMessages();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 2));
            useForgeLocal(level, smith, abs, facing, px(3.0, 12.0, 6.0), Direction.UP);
            h.assertTrue(smith.toldKeys.contains("forge_empty"), facing + " ingot book click on empty forge gives forge_empty: " + smith.toldKeys);
            h.assertTrue(smith.getMainHandItem().getCount() == 2 && forge.deposits().isEmpty(),
                    facing + " book click does not consume ingot");

            smith.clearMessages();
            useForgeLocal(level, smith, abs, facing, px(8.0, 12.0, 11.0), Direction.UP);
            useForgeLocal(level, smith, abs, facing, px(8.0, 12.0, 11.0), Direction.UP);
            h.assertTrue(smith.getMainHandItem().isEmpty() && forge.depositUnits() == 18,
                    facing + " inserted 18 units of iron");

            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 4));
            useForgeLocal(level, smith, abs, facing, px(8.0, 3.0, 2.0), facing);
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            useForgeLocal(level, smith, abs, facing, px(8.0, 3.0, 2.0), facing);

            for (int t = 0; t < 600 && !forge.isReady(); t++) {
                h.assertTrue(tickEntityOnce(level, abs, forge), "Forge ticker missing");
            }
            h.assertTrue(forge.isReady() && forge.moltenUnits() == 18,
                    facing + " forge melted 18 units (molten=" + forge.moltenUnits() + ")");

            smith.clearMessages();
            smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useForgeLocal(level, smith, abs, facing, px(3.0, 12.0, 6.0), Direction.UP);
            Optional<SmithingSession> session = SessionManager.byPlayer(smith.getUUID());
            h.assertTrue(session.isPresent() && session.get().kind() == SmithingSession.Kind.FORGE,
                    facing + " inner book wall opened ForgeSession");

            SessionManager.selectRecipe(smith, session.get().id, ironSword.getId());
            h.assertTrue(ironSword.getId().equals(forge.plan()), facing + " plan pinned: " + forge.plan());
            SessionManager.byPlayer(smith.getUUID()).ifPresent(s -> SessionManager.cancelFromClient(smith, s.id));
            h.assertTrue(SessionManager.byPlayer(smith.getUUID()).isEmpty(), facing + " session closed cleanly");

            smith.clearMessages();
            smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 2));
            useForgeLocal(level, smith, abs, facing, px(1.5, 14.0, 10.75), Direction.UP);
            Optional<SmithingSession> reopened = SessionManager.byPlayer(smith.getUUID());
            h.assertTrue(reopened.isPresent() && reopened.get().kind() == SmithingSession.Kind.FORGE,
                    facing + " pinned drawing reopened ForgeSession while holding ingot");
            h.assertTrue(smith.getMainHandItem().getCount() == 2 && forge.deposits().isEmpty(),
                    facing + " pinned drawing left held ingot intact");
            SessionManager.cancelFromClient(smith, reopened.get().id);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smithingGuidePassesThroughAllStations(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos forgePos = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos anvilPos = h.absolutePos(new BlockPos(2, 1, 1));
        BlockPos troughPos = h.absolutePos(new BlockPos(3, 1, 1));
        BlockPos grindPos = h.absolutePos(new BlockPos(4, 1, 1));
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(new BlockPos(2, 1, 1), ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        h.setBlock(new BlockPos(3, 1, 1), ModBlocks.SMITHS_TROUGH.get().defaultBlockState());
        h.setBlock(new BlockPos(4, 1, 1), ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());

        Smith smith = new Smith(h, new BlockPos(1, 1, 1));
        smith.setGameMode(GameType.SURVIVAL);
        ItemStack guide = new ItemStack(ModItems.SMITHING_GUIDE.get());
        smith.setItemInHand(InteractionHand.MAIN_HAND, guide.copy());

        for (BlockPos pos : List.of(forgePos, anvilPos, troughPos, grindPos)) {
            BlockState state = level.getBlockState(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            ItemInteractionResult res = state.useItemOn(smith.getMainHandItem(), level, smith, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(res == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION,
                    "Expected pass-through for Smithing Guide on " + state.getBlock() + ", got " + res);
        }
        h.assertTrue(ItemStack.isSameItemSameComponents(smith.getMainHandItem(), guide)
                && smith.getMainHandItem().getCount() == 1, "Guide stack stayed intact");
        h.assertTrue(smith.toldKeys.isEmpty(), "Expected no station refusal messages, got " + smith.toldKeys);
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(forgePos);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(anvilPos);
        h.assertTrue(forge != null && forge.isEmpty() && !forge.isLocked(), "Forge stayed unmutated");
        h.assertTrue(anvil != null && !anvil.isOccupied(), "Anvil stayed unmutated");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void survivalIronInsertionAnvilHintReloadAndPersistence(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos relForge = new BlockPos(1, 1, 2);
        BlockPos relAnvil = new BlockPos(3, 1, 2);
        BlockPos absForge = h.absolutePos(relForge);
        BlockPos absAnvil = h.absolutePos(relAnvil);
        h.setBlock(relForge, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        h.setBlock(relAnvil, ModBlocks.SMITHS_ANVIL.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(absForge);
        SmithsAnvilBlockEntity anvil = (SmithsAnvilBlockEntity) level.getBlockEntity(absAnvil);
        h.assertTrue(forge != null && anvil != null, "Stations present");

        Smith smith = new Smith(h, relForge);
        smith.setGameMode(GameType.SURVIVAL);

        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 3));
        useForgeLocal(level, smith, absForge, Direction.NORTH, px(8.0, 12.0, 11.0), Direction.UP);
        h.assertTrue(smith.getMainHandItem().getCount() == 2 && forge.depositUnits() == 9
                && IRON_FAMILY.equals(forge.family()), "Inserted 1 iron ingot (9 units) in Survival");

        smith.clearMessages();
        ItemStack ironInHand = smith.getMainHandItem();
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 3));
        useForgeLocal(level, smith, absForge, Direction.NORTH, px(8.0, 12.0, 11.0), Direction.UP);
        h.assertTrue(smith.toldKeys.contains("not_metal") && smith.getMainHandItem().getCount() == 3,
                "Cobblestone rejected cleanly: " + smith.toldKeys);

        smith.clearMessages();
        smith.setItemInHand(InteractionHand.MAIN_HAND, ironInHand);
        useStationCenter(level, smith, absAnvil);
        h.assertTrue(smith.toldKeys.contains("anvil_needs_forge") && smith.getMainHandItem().getCount() == 2
                && !anvil.isOccupied(), "Anvil empty hand iron hint: " + smith.toldKeys);

        smith.clearMessages();
        smith.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.tongs(SmithingTier.IRON)));
        useStationCenter(level, smith, absAnvil);
        h.assertTrue(smith.toldKeys.contains("anvil_needs_forge") && smith.getMainHandItem().getCount() == 2
                && !anvil.isOccupied(), "Anvil empty tongs + iron hint: " + smith.toldKeys);

        ItemStack loadedTongs = new ItemStack(ModItems.tongs(SmithingTier.IRON));
        WorkpieceData wp = TestSupport.workpiece(new ItemStack(Items.IRON_SWORD), 90, -1, false, WorkpieceState.FORGED);
        WorkpieceCodec.setHeld(loadedTongs, wp);
        smith.setItemInHand(InteractionHand.OFF_HAND, loadedTongs);
        useStationCenter(level, smith, absAnvil);
        h.assertTrue(anvil.isOccupied() && !WorkpieceCodec.isHolding(smith.getOffhandItem())
                && smith.getMainHandItem().getCount() == 2, "Loaded offhand tongs still place workpiece");
        smith.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        SmithingData.rebuild(level.getServer());
        useForgeLocal(level, smith, absForge, Direction.NORTH, px(8.0, 12.0, 11.0), Direction.UP);
        h.assertTrue(smith.getMainHandItem().getCount() == 1 && forge.depositUnits() == 18,
                "Iron stays meltable after data rebuild");

        ResourceLocation swordId = SmithingRun.recipe(Items.IRON_SWORD).getId();
        forge.setPlan(swordId);
        CompoundTag saved = forge.saveWithFullMetadata(level.registryAccess());
        BlockEntity reloadedBe = BlockEntity.loadStatic(absForge, level.getBlockState(absForge), saved, level.registryAccess());
        h.assertTrue(reloadedBe instanceof SmithsForgeBlockEntity, "Reloaded SmithsForgeBlockEntity");
        SmithsForgeBlockEntity reloaded = (SmithsForgeBlockEntity) reloadedBe;
        h.assertTrue(reloaded.depositUnits() == 18 && swordId.equals(reloaded.plan())
                && IRON_FAMILY.equals(reloaded.family()), "Persistence preserves deposits, plan, and family");
        h.succeed();
    }

    private IronAndGuideRegressionGameTests() {}
}
