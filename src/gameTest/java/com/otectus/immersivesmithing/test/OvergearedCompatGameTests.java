package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import com.otectus.immersivesmithing.quality.QualityHooks;
import com.otectus.immersivesmithing.recipe.AuxInventory;
import com.otectus.immersivesmithing.recipe.AuxiliaryIngredient;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.GrindstoneActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** NeoForge 1.21.1 Overgeared, Overgeared Spartan, Overgeared x Simply Swords, and Epic Knights checks. */
@GameTestHolder("immersive_smithing_overgeared")
@PrefixGameTestTemplate(false)
public final class OvergearedCompatGameTests {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void markOvergearedQuality(ItemStack stack) {
        DataComponentType type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("overgeared", "forging_quality"));
        if (type != null) {
            try {
                Object[] values = BuiltInRegistries.ITEM.getClass().getClassLoader()
                        .loadClass("net.stirdrem.overgeared.ForgingQuality").getEnumConstants();
                if (values != null && values.length > 0) {
                    stack.set(type, values[values.length - 1]);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        DataComponentType<Boolean> polished = (DataComponentType<Boolean>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .get(ResourceLocation.fromNamespaceAndPath("overgeared", "polished"));
        if (polished != null) stack.set(polished, true);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void overgearedOwnershipAndHotPartProtection(GameTestHelper h) {
        if (!ModList.get().isLoaded("overgeared")) {
            h.succeed();
            return;
        }
        h.assertTrue(OvergearedCompat.isActive(), "Overgeared integration active");
        Item steelSword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", "steel_sword"));
        h.assertTrue(steelSword != Items.AIR, "overgeared:steel_sword registered");
        ItemStack ogSword = new ItemStack(steelSword);
        h.assertTrue(OvergearedCompat.ownsEquipment(ogSword), "Overgeared owns overgeared:steel_sword");
        h.assertTrue(SmithingData.current().recipesProducing(steelSword).isEmpty(), "No competing Immersive Smithing recipe");
        h.assertTrue(!QualityEligibility.canCarryQuality(ogSword), "Immersive Smithing quality disabled on Overgeared gear");
        h.assertTrue(MaterialResolver.recyclingValue(ogSword).isEmpty(), "No Immersive Smithing recycling bypass");

        ItemStack marked = ogSword.copy();
        markOvergearedQuality(marked);
        h.assertTrue(marked.getAttributeModifiers().modifiers().equals(ogSword.getAttributeModifiers().modifiers()),
                "No second attribute modifier on Overgeared gear");
        h.assertTrue(QualityHooks.adjustDamage(marked, 5) == 5, "No second durability multiplier");
        marked.setDamageValue(4);

        var player = TestSupport.player(h);
        BlockPos stonePos = new BlockPos(2, 1, 2);
        h.setBlock(stonePos, ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());
        var stone = (com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(stonePos));
        player.setItemInHand(InteractionHand.MAIN_HAND, marked);
        GrindstoneActions.use(player, stone, InteractionHand.MAIN_HAND, marked);
        h.assertTrue(stone.piece().isEmpty(), "Grindstone refuses Overgeared-owned gear");

        h.assertTrue(MaterialResolver.resolve(new ItemStack(Items.IRON_INGOT)).isPresent(), "Cold iron ingot remains meltable");
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 1, 1)));
        for (String blockedId : List.of("overgeared:crude_steel", "overgeared:clay_tool_cast",
                "overgeared:unfired_tool_cast", "overgeared:steel_sword_blade", "overgeared:heated_iron_ingot")) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(blockedId));
            h.assertTrue(item != Items.AIR, "Expected item: " + blockedId);
            ItemStack st = new ItemStack(item);
            h.assertTrue(OvergearedCompat.isHeatedOrUnfinishedPart(st), "Flagged heated/unfinished: " + blockedId);
            if (!blockedId.equals("overgeared:heated_iron_ingot")) {
                h.assertTrue(MaterialResolver.resolve(st).isEmpty(), "Unfinished/cast cannot resolve as cold metal: " + blockedId);
                SmithsForgeBlockEntity.Result[] err = new SmithsForgeBlockEntity.Result[1];
                h.assertTrue(forge.insertMetal(st, 1, false, err) == 0, "Forge refuses unfinished/cast: " + blockedId);
            }
        }
        player.getInventory().clearContent();
        Item steelSwordBlade = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", "steel_sword_blade"));
        player.getInventory().setItem(0, new ItemStack(steelSwordBlade));
        h.assertTrue(!AuxInventory.hasAll(player, List.of(new AuxiliaryIngredient(Ingredient.of(steelSwordBlade), 1)), -1),
                "Unfinished part rejected by AuxInventory");

        h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(Items.IRON_SWORD)), "Overgeared owns vanilla iron sword when active");
        h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(Items.IRON_HELMET)), "Overgeared owns vanilla iron helmet when active");
        ItemStack forgedNetherite = SmithingRun.smith(h, player, SmithingRun.recipe(Items.NETHERITE_SWORD), ItemStack.EMPTY);
        h.assertTrue(forgedNetherite.is(Items.NETHERITE_SWORD) && QualityData.has(forgedNetherite),
                "Unrelated eligible equipment (netherite_sword) stays forgeable through Immersive Smithing");

        var cfg = TestSupport.isolateServerConfig();
        try {
            ServerConfig.OVERGEARED_INTEGRATION.set(false);
            SmithingData.rebuild(h.getLevel().getServer());
            h.assertTrue(!OvergearedCompat.ownsEquipment(new ItemStack(Items.IRON_SWORD)),
                    "Disabling integrations.overgeared releases Overgeared equipment ownership");
            h.assertTrue(SmithingData.current().recipesProducing(Items.IRON_HELMET).size() == 1,
                    "Disabling integrations.overgeared restores Immersive Smithing iron helmet recipe");
        } finally {
            TestSupport.restoreServerConfig(cfg);
            SmithingData.rebuild(h.getLevel().getServer());
        }
        h.assertTrue(SmithingData.current().recipesProducing(Items.IRON_HELMET).isEmpty(),
                "Restoring integrations.overgeared yields iron helmet back to Overgeared");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void overgearedAddonsSpartanAndSimplySwords(GameTestHelper h) {
        if (!ModList.get().isLoaded("overgeared")) {
            h.succeed();
            return;
        }
        String spartanNs = ModList.get().isLoaded("spartanweaponry") ? "spartanweaponry"
                : ModList.get().isLoaded("spartan_weaponry_unofficial") ? "spartan_weaponry_unofficial" : null;
        if (spartanNs != null) {
            Item spartanIronDagger = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(spartanNs, "iron_dagger"));
            h.assertTrue(spartanIronDagger != Items.AIR, spartanNs + ":iron_dagger loaded");
            boolean hasOgs = ModList.get().isLoaded("overgearedspartan");
            h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(spartanIronDagger)) == hasOgs,
                    "Overgeared owns Spartan iron dagger iff overgearedspartan is loaded (" + hasOgs + ")");
            h.assertTrue(SmithingData.current().recipesProducing(spartanIronDagger).isEmpty() == hasOgs,
                    "Immersive Smithing defers to overgearedspartan when present");
        }
        if (ModList.get().isLoaded("simplyswords")) {
            Item ssIronLongsword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("simplyswords", "iron_longsword"));
            h.assertTrue(ssIronLongsword != Items.AIR, "simplyswords:iron_longsword loaded");
            boolean hasOgSs = ModList.get().isLoaded("overgearedxsimplyswords");
            h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(ssIronLongsword)) == hasOgSs,
                    "Overgeared owns Simply Swords iron longsword iff overgearedxsimplyswords is loaded (" + hasOgSs + ")");
            h.assertTrue(SmithingData.current().recipesProducing(ssIronLongsword).isEmpty() == hasOgSs,
                    "Immersive Smithing defers to overgearedxsimplyswords when present");
            if (hasOgSs) {
                Item ogSteelLongsword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgearedxsimplyswords", "steel_longsword"));
                h.assertTrue(ogSteelLongsword != Items.AIR && OvergearedCompat.ownsEquipment(new ItemStack(ogSteelLongsword)),
                        "Overgeared owns overgearedxsimplyswords:steel_longsword");
                Item ssNetLongsword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("simplyswords", "netherite_longsword"));
                h.assertTrue(!SmithingData.current().recipesProducing(ssNetLongsword).isEmpty(),
                        "Unclaimed simplyswords:netherite_longsword remains forgeable");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mazuProgressionUnderOvergeared(GameTestHelper h) {
        MazusFurnacesCompatGameTests.mazuProgressionAndFuelTemperatureRules(h);
    }

    @SuppressWarnings("unchecked")
    private static ItemStack heatedIronIngot(long heatedSince, boolean stampTime) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", "heated_iron_ingot"));
        ItemStack stack = new ItemStack(item);
        DataComponentType<Boolean> heated = (DataComponentType<Boolean>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .get(ResourceLocation.fromNamespaceAndPath("overgeared", "heated"));
        if (heated != null) stack.set(heated, true);
        if (stampTime) {
            DataComponentType<Long> heatedTime = (DataComponentType<Long>) BuiltInRegistries.DATA_COMPONENT_TYPE
                    .get(ResourceLocation.fromNamespaceAndPath("overgeared", "heated_time"));
            if (heatedTime != null) stack.set(heatedTime, heatedSince);
        }
        return stack;
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void preheatedIngotProgressNeverMovesBackwardOrManufacturesCredit(GameTestHelper h) {
        if (!ModList.get().isLoaded("overgeared")) {
            h.succeed();
            return;
        }
        var snapshot = TestSupport.isolateServerConfig();
        int origMelt = ServerConfig.BASE_MELT_TIME_TICKS.get();
        boolean origIntegration = ServerConfig.OVERGEARED_INTEGRATION.get();
        boolean origAutomation = ServerConfig.ENABLE_AUTOMATION.get();
        try {
            ServerConfig.BASE_MELT_TIME_TICKS.set(100);
            ServerConfig.OVERGEARED_INTEGRATION.set(true);
            ServerConfig.ENABLE_AUTOMATION.set(true);
            var level = h.getLevel();
            long now = level.getGameTime();
            SmithsForgeBlockEntity.Result[] err = new SmithsForgeBlockEntity.Result[1];

            // Verify real overgeared:heated component ID detection on an ordinary iron ingot
            ItemStack heatedVanilla = new ItemStack(Items.IRON_INGOT);
            DataComponentType<Boolean> heatedComp = (DataComponentType<Boolean>) BuiltInRegistries.DATA_COMPONENT_TYPE
                    .get(ResourceLocation.fromNamespaceAndPath("overgeared", "heated"));
            h.assertTrue(heatedComp != null, "overgeared:heated component is registered");
            heatedVanilla.set(heatedComp, true);
            h.assertTrue(OvergearedCompat.hasOvergearedState(heatedVanilla) && OvergearedCompat.isHeatedOrUnfinishedPart(heatedVanilla),
                    "overgeared:heated component detected on ordinary item");

            // 1. Empty forge + fresh heated ingot -> 65%
            BlockPos p1 = new BlockPos(1, 1, 1);
            h.setBlock(p1, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f1 = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p1));
            h.assertTrue(f1.insertMetal(heatedIronIngot(now, true), 1, false, err) == 1, "Empty forge accepts fresh heated ingot");
            h.assertTrue(Math.round(f1.meltProgress() * 100) == 65, "Fresh heated ingot grants 65/100 progress, got " + f1.meltProgress());

            // 2. Partly melted batch (40/100) + fresh heated ingot -> 53/100
            BlockPos p2 = new BlockPos(2, 1, 1);
            h.setBlock(p2, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f2 = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p2));
            h.assertTrue(f2.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err) == 1, "Cold iron accepted");
            f2.insertFuel(new ItemStack(Items.COAL, 8), 8, false, err);
            f2.ignite();
            SmithingRun.tick(h, f2, 40);
            h.assertTrue(Math.round(f2.meltProgress() * 100) == 40, "40 ticks earned 40/100");
            h.assertTrue(f2.insertMetal(heatedIronIngot(now, true), 1, false, err) == 1, "Hot addition accepted at 40%");
            int afterPartial = Math.round(f2.meltProgress() * 100);
            h.assertTrue(afterPartial == 53 && afterPartial > 40 && afterPartial <= 75,
                    "Partly melted batch advanced cleanly to 53/100, got " + afterPartial);

            // 3. Batch above credit cap (90/100 cold path & 90/100 hot path) + fresh heated ingot -> stays 90/100
            BlockPos p3 = new BlockPos(3, 1, 1);
            h.setBlock(p3, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f3 = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p3));
            f3.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err);
            f3.insertFuel(new ItemStack(Items.COAL, 8), 8, false, err);
            f3.ignite();
            SmithingRun.tick(h, f3, 90);
            h.assertTrue(Math.round(f3.meltProgress() * 100) == 90, "Cold batch reached 90/100");
            f3.insertMetal(heatedIronIngot(now, true), 1, false, err);
            h.assertTrue(Math.round(f3.meltProgress() * 100) == 90, "Hot addition must never pull 90/100 backward to 75/100");

            BlockPos p3b = new BlockPos(4, 1, 1);
            h.setBlock(p3b, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f3b = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p3b));
            f3b.insertMetal(heatedIronIngot(now, true), 1, false, err);
            f3b.insertFuel(new ItemStack(Items.COAL, 8), 8, false, err);
            f3b.ignite();
            SmithingRun.tick(h, f3b, 25);
            h.assertTrue(Math.round(f3b.meltProgress() * 100) == 90, "Preheated batch burned to 90/100");
            f3b.insertMetal(heatedIronIngot(now, true), 1, false, err);
            h.assertTrue(Math.round(f3b.meltProgress() * 100) == 90, "Second hot ingot never pulls 90/100 backward");

            // 4. Inventory order invariance: [cold, hot] == [hot, cold]
            BlockPos p4a = new BlockPos(1, 1, 2);
            BlockPos p4b = new BlockPos(2, 1, 2);
            h.setBlock(p4a, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            h.setBlock(p4b, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f4a = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p4a));
            SmithsForgeBlockEntity f4b = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p4b));
            f4a.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err);
            f4a.insertMetal(heatedIronIngot(now, true), 1, false, err);
            f4b.insertMetal(heatedIronIngot(now, true), 1, false, err);
            f4b.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err);
            h.assertTrue(Math.round(f4a.meltProgress() * 100) == 33 && Math.round(f4b.meltProgress() * 100) == 33,
                    "Order invariance: [cold, hot] and [hot, cold] yield 33/100");

            // 5. Split deposits match bulk deposit
            BlockPos p5a = new BlockPos(3, 1, 2);
            BlockPos p5b = new BlockPos(4, 1, 2);
            h.setBlock(p5a, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            h.setBlock(p5b, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f5a = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p5a));
            SmithsForgeBlockEntity f5b = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p5b));
            ItemStack twoHot = heatedIronIngot(now, true);
            twoHot.setCount(2);
            f5a.insertMetal(twoHot, 2, false, err);
            f5b.insertMetal(heatedIronIngot(now, true), 1, false, err);
            f5b.insertMetal(heatedIronIngot(now, true), 1, false, err);
            h.assertTrue(Math.round(f5a.meltProgress() * 100) == 65 && Math.round(f5b.meltProgress() * 100) == 65,
                    "Split deposits match single deposit");

            // 6. Extraction removes preheat bonus and never manufactures progress
            f4a.extractLastDeposit();
            h.assertTrue(Math.round(f4a.meltProgress() * 100) == 0, "Extracting hot deposit from unlit forge returns progress to 0");
            f4b.extractLastDeposit();
            h.assertTrue(Math.round(f4b.meltProgress() * 100) == 65, "Extracting cold deposit leaves hot deposit at 65/100");

            BlockPos p6 = new BlockPos(1, 1, 3);
            h.setBlock(p6, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f6 = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p6));
            f6.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err);
            f6.insertMetal(heatedIronIngot(now, true), 1, false, err);
            f6.insertFuel(new ItemStack(Items.COAL, 1), 1, false, err);
            f6.ignite();
            SmithingRun.tick(h, f6, 1);
            h.assertTrue(Math.round(f6.meltProgress() * 100) == 34, "1 fire tick advances [cold, hot] from 33 to 34");
            f6.extractLastDeposit();
            h.assertTrue(Math.round(f6.meltProgress() * 100) == 1,
                    "Extracting hot deposit drops bonus and leaves only 1 real fire tick, got " + f6.meltProgress());

            // 7. Simulated insertion (direct & hopper capability) must not advance progress or add deposits
            int beforeDeposits = f6.deposits().size();
            float beforeProg = f6.meltProgress();
            h.assertTrue(f6.insertMetal(heatedIronIngot(now, true), 1, true, err) == 1, "Simulate returns 1");
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, f6.getBlockPos(), f6.getBlockState(), f6, Direction.UP);
            h.assertTrue(handler != null && handler.insertItem(0, heatedIronIngot(now, true), true).isEmpty(), "Hopper simulate accepts");
            h.assertTrue(f6.deposits().size() == beforeDeposits && f6.meltProgress() == beforeProg,
                    "Simulated insertions never manufacture progress");

            // 8. Expired, future, and absent timestamps give 0 freshness; disabling integration blocks heated ingots
            BlockPos p8 = new BlockPos(2, 1, 3);
            h.setBlock(p8, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity f8 = (SmithsForgeBlockEntity) level.getBlockEntity(h.absolutePos(p8));
            ItemStack future = heatedIronIngot(level.getGameTime() + 500000L, true);
            ItemStack absent = heatedIronIngot(0L, false);
            h.assertTrue(OvergearedCompat.preheatFreshness(future, level) == 0.0, "Future timestamp gives 0 freshness");
            h.assertTrue(OvergearedCompat.preheatFreshness(absent, level) == 0.0, "Absent timestamp gives 0 freshness");
            f8.insertMetal(future, 1, false, err);
            f8.insertMetal(absent, 1, false, err);

            long savedGameTime = level.getGameTime();
            ItemStack expired = heatedIronIngot(savedGameTime, true);
            var levelData = (net.minecraft.world.level.storage.ServerLevelData) level.getServer().getWorldData().overworldData();
            levelData.setGameTime(savedGameTime + 100_000L);
            try {
                h.assertTrue(OvergearedCompat.preheatFreshness(expired, level) == 0.0, "Expired heat gives 0 freshness");
                f8.insertMetal(expired, 1, false, err);
            } finally {
                levelData.setGameTime(savedGameTime);
            }
            h.assertTrue(f8.meltProgress() == 0F, "Unverified/expired/future heated ingots grant zero progress");

            ServerConfig.OVERGEARED_INTEGRATION.set(false);
            h.assertTrue(OvergearedCompat.preheatFreshness(heatedIronIngot(now, true), level) == 0.0, "Disabled integration gives 0 freshness");
            h.assertTrue(OvergearedCompat.resolvePreheatedIngot(heatedIronIngot(now, true)).isEmpty(), "Disabled integration disables heated bridge");
            h.assertTrue(f8.insertMetal(heatedIronIngot(now, true), 1, false, err) == 0 && err[0] == SmithsForgeBlockEntity.Result.NOT_METAL,
                    "Disabled integration refuses heated ingot as NOT_METAL");

            // 9. Non-Overgeared equipment remains smithable alongside Overgeared-owned gear
            ServerConfig.OVERGEARED_INTEGRATION.set(true);
            h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(Items.IRON_SWORD)), "Overgeared owns vanilla iron sword");
            h.assertTrue(!SmithingData.current().recipesProducing(Items.NETHERITE_SWORD).isEmpty(),
                    "Unclaimed equipment recipe survives alongside Overgeared");
        } finally {
            ServerConfig.OVERGEARED_INTEGRATION.set(origIntegration);
            ServerConfig.BASE_MELT_TIME_TICKS.set(origMelt);
            ServerConfig.ENABLE_AUTOMATION.set(origAutomation);
            TestSupport.restoreServerConfig(snapshot);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mazuOvergearedBridges(GameTestHelper h) {
        MazusFurnacesCompatGameTests.mazuOvergearedFallbackAndCompatYielding(h);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void durabilityRecyclingUnderOvergeared(GameTestHelper h) {
        MazusFurnacesCompatGameTests.durabilityScaledRecyclingAndAutomationCycle(h);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    @SuppressWarnings("unchecked")
    public static void mazuIronFurnaceHeatedIronEndToEndAndOverridePrecedence(GameTestHelper h) {
        if (!ModList.get().isLoaded("mazusfurnaces") || !ModList.get().isLoaded("overgeared")
                || !ModList.get().isLoaded("mazusfurnaces_overgeared_compat")) {
            h.succeed();
            return;
        }
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        net.minecraft.world.level.block.Block furnaceBlock = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("mazusfurnaces", "iron_furnace"));
        h.assertTrue(furnaceBlock != net.minecraft.world.level.block.Blocks.AIR, "mazusfurnaces:iron_furnace registered");
        Item heatedIron = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", "heated_iron_ingot"));
        h.assertTrue(heatedIron != Items.AIR, "overgeared:heated_iron_ingot registered");

        BlockPos relFurnace = new BlockPos(1, 1, 2);
        BlockPos absFurnace = h.absolutePos(relFurnace);
        IronAndGuideRegressionGameTests.Smith smith = new IronAndGuideRegressionGameTests.Smith(h, relFurnace);
        smith.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        net.minecraft.world.level.block.state.BlockState furnaceState = furnaceBlock.defaultBlockState();
        h.setBlock(relFurnace, furnaceState);
        furnaceBlock.setPlacedBy(level, absFurnace, furnaceState, smith, new ItemStack(furnaceBlock));

        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(absFurnace);
        h.assertTrue(be instanceof net.minecraft.world.Container, "Mazu Iron Furnace BE is Container");
        net.minecraft.world.Container furnace = (net.minecraft.world.Container) be;
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 3));
        furnace.setItem(1, new ItemStack(Items.COAL, 4));

        net.minecraft.world.level.block.state.BlockState liveState = level.getBlockState(absFurnace);
        net.minecraft.world.level.block.entity.BlockEntityTicker<net.minecraft.world.level.block.entity.BlockEntity> ticker =
                liveState.getTicker(level, (net.minecraft.world.level.block.entity.BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity>) be.getType());
        h.assertTrue(ticker != null, "Mazu Iron Furnace exposes ticker");
        for (int i = 0; i < 1200 && furnace.getItem(9).isEmpty(); i++) {
            ticker.tick(level, absFurnace, level.getBlockState(absFurnace), be);
        }
        ItemStack produced = furnace.getItem(9);
        h.assertTrue(produced.is(heatedIron) && !produced.isEmpty(),
                "Mazu Iron Furnace produced overgeared:heated_iron_ingot, got " + produced);

        ItemStack heated = produced.copy();
        smith.getInventory().selected = 0;
        smith.getInventory().setItem(0, heated);

        BlockPos relForge = new BlockPos(4, 1, 2);
        BlockPos absForge = h.absolutePos(relForge);
        h.setBlock(relForge, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) level.getBlockEntity(absForge);
        h.assertTrue(forge != null, "Forge BE present");

        waitForPreheat(h, 25, () -> smith.getInventory().tick(),
                () -> OvergearedCompat.preheatFreshness(smith.getInventory().getItem(0), level) > 0.0,
                () -> {
                    ItemStack tickedHeated = smith.getInventory().getItem(0);
                    int startCount = tickedHeated.getCount();
                    IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, Direction.NORTH,
                            IronAndGuideRegressionGameTests.px(8.0, 12.0, 11.0), Direction.UP);
                    h.assertTrue(smith.getMainHandItem().getCount() == startCount - 1,
                            "Consumed 1 heated ingot in Survival (" + startCount + " -> " + smith.getMainHandItem().getCount() + ")");
                    h.assertTrue(forge.depositUnits() == 9
                            && ResourceLocation.fromNamespaceAndPath("minecraft", "iron").equals(forge.family())
                            && forge.meltProgress() > 0F,
                            "Heated ingot added 9 iron units with preheat progress (meltProgress=" + forge.meltProgress() + ")");

                    smith.clearMessages();
                    smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, Direction.NORTH,
                            IronAndGuideRegressionGameTests.px(3.0, 12.0, 6.0), Direction.UP);
                    h.assertTrue(smith.toldKeys.contains("needs_heat"),
                            "Unlit forge with preheated deposit reports needs_heat: " + smith.toldKeys);

                    smith.clearMessages();
                    smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_IRON, 2));
                    IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, Direction.NORTH,
                            IronAndGuideRegressionGameTests.px(8.0, 12.0, 11.0), Direction.UP);
                    h.assertTrue(smith.toldKeys.contains("smelt_raw_ore_first") && smith.getMainHandItem().getCount() == 2,
                            "Raw iron blocked with targeted hint: " + smith.toldKeys);

                    ResourceLocation heatedId = BuiltInRegistries.ITEM.getKey(heatedIron);
                    com.otectus.immersivesmithing.api.ISmithingMaterialProvider overrideProvider = () -> List.of(
                            new com.otectus.immersivesmithing.material.MaterialDefinition(
                                    ResourceLocation.fromNamespaceAndPath("minecraft", "iron"),
                                    null,
                                    List.of(new com.otectus.immersivesmithing.material.MaterialDefinition.SourceDefinition(null, heatedId, 18)),
                                    1.0F,
                                    true,
                                    null,
                                    com.otectus.immersivesmithing.material.MaterialFamily.DEFAULT_TINT,
                                    com.otectus.immersivesmithing.material.UpgradePolicy.SHAPE,
                                    true
                            )
                    );
                    com.otectus.immersivesmithing.api.ImmersiveSmithingAPI.registerMaterialProvider(overrideProvider);
                    try {
                        SmithingData.rebuild(level.getServer());
                        var resolved = MaterialResolver.resolve(tickedHeated.copyWithCount(1));
                        h.assertTrue(resolved.isPresent() && resolved.get().unitsEach() == 18,
                                "Explicit material override takes precedence over Overgeared compat (got "
                                        + resolved.map(MaterialResolver.Resolved::unitsEach).orElse(-1) + ")");
                    } finally {
                        com.otectus.immersivesmithing.api.ImmersiveSmithingAPI.materialProviders().remove(overrideProvider);
                        SmithingData.rebuild(level.getServer());
                    }
                    h.succeed();
                });
    }

    private static void waitForPreheat(GameTestHelper h, int attemptsLeft, Runnable tickOnce,
                                       java.util.function.BooleanSupplier ready, Runnable afterReady) {
        tickOnce.run();
        if (ready.getAsBoolean()) {
            afterReady.run();
        } else if (attemptsLeft <= 1) {
            h.fail("Timed out waiting for Overgeared heated timestamp");
        } else {
            h.runAfterDelay(1, () -> waitForPreheat(h, attemptsLeft - 1, tickOnce, ready, afterReady));
        }
    }

    private OvergearedCompatGameTests() {}
}
