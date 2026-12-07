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
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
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

    @GameTest(template = "empty")
    public static void mazuOvergearedBridges(GameTestHelper h) {
        MazusFurnacesCompatGameTests.mazuOvergearedFallbackAndCompatYielding(h);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void durabilityRecyclingUnderOvergeared(GameTestHelper h) {
        MazusFurnacesCompatGameTests.durabilityScaledRecyclingAndAutomationCycle(h);
    }

    private OvergearedCompatGameTests() {}
}
