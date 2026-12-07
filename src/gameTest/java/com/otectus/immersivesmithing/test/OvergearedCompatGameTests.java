package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import com.otectus.immersivesmithing.quality.QualityHooks;
import com.otectus.immersivesmithing.recipe.AuxiliaryIngredient;
import com.otectus.immersivesmithing.recipe.AuxInventory;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.work.GrindstoneActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.Tags;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Forge 1.20.1 Overgeared, Overgeared Spartan, and Overgeared x Simply Swords compatibility tests. */
@GameTestHolder("immersive_smithing_overgeared")
@PrefixGameTestTemplate(false)
public final class OvergearedCompatGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void overgearedOwnershipAndHotPartProtection(GameTestHelper h) {
        if (!ModList.get().isLoaded("overgeared")) {
            h.succeed();
            return;
        }
        h.assertTrue(OvergearedCompat.isActive(), "Overgeared integration active");
        Item steelSword = BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "steel_sword"));
        h.assertTrue(steelSword != Items.AIR, "overgeared:steel_sword registered");
        ItemStack ogSword = new ItemStack(steelSword);
        h.assertTrue(OvergearedCompat.ownsEquipment(ogSword), "Overgeared owns overgeared:steel_sword");
        h.assertTrue(SmithingData.current().recipesProducing(steelSword).isEmpty(), "No competing Immersive Smithing recipe for Overgeared gear");
        h.assertTrue(!QualityEligibility.canCarryQuality(ogSword), "Immersive Smithing quality disabled on Overgeared gear");
        h.assertTrue(MaterialResolver.recyclingValue(ogSword).isEmpty(), "No Immersive Smithing recycling bypass on Overgeared gear");

        // Overgeared metadata on an owned stack must not double-scale attributes or allow free grindstone repair.
        ItemStack marked = ogSword.copy();
        marked.getOrCreateTag().putString("ForgingQuality", "masterwork");
        double baseDmg = ogSword.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).stream()
                .mapToDouble(m -> m.getAmount()).sum();
        double markedDmg = marked.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).stream()
                .mapToDouble(m -> m.getAmount()).sum();
        h.assertTrue(Math.abs(baseDmg - markedDmg) < 1e-6, "No second damage multiplier on Overgeared quality");
        h.assertTrue(QualityHooks.adjustDamage(marked, 5) == 5, "No second durability multiplier");
        marked.setDamageValue(4);

        var player = TestSupport.player(h);
        BlockPos stonePos = new BlockPos(2, 1, 2);
        h.setBlock(stonePos, ModBlocks.SMITHS_GRINDSTONE.get().defaultBlockState());
        var stone = (com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(stonePos));
        player.setItemInHand(InteractionHand.MAIN_HAND, marked);
        GrindstoneActions.use(player, stone, InteractionHand.MAIN_HAND, marked);
        h.assertTrue(stone.piece().isEmpty(), "Grindstone refuses Overgeared-owned gear (no free restoration/re-roll)");

        // Cold ingots stay meltable; hot/unfinished parts/casts do not.
        h.assertTrue(MaterialResolver.resolve(new ItemStack(Items.IRON_INGOT)).isPresent(), "Cold iron ingot remains meltable");
        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 1, 1)));
        for (String blockedId : List.of("overgeared:crude_steel", "overgeared:clay_tool_cast",
                "overgeared:unfired_tool_cast", "overgeared:steel_sword_blade", "overgeared:heated_iron_ingot")) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(blockedId));
            h.assertTrue(item != Items.AIR, "Expected item: " + blockedId);
            ItemStack st = new ItemStack(item);
            h.assertTrue(OvergearedCompat.isHeatedOrUnfinishedPart(st), "Flagged heated/unfinished: " + blockedId);
            if (!blockedId.equals("overgeared:heated_iron_ingot")) {
                h.assertTrue(MaterialResolver.resolve(st).isEmpty(), "Unfinished/cast cannot resolve as cold metal: " + blockedId);
                SmithsForgeBlockEntity.Result[] err = new SmithsForgeBlockEntity.Result[1];
                h.assertTrue(forge.insertMetal(st, 1, false, err) == 0, "Forge refuses unfinished/cast: " + blockedId);
            }
        }
        // Unfinished head or heated ingot must never satisfy a shared tag auxiliary slot.
        player.getInventory().clearContent();
        Item steelSwordBlade = BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "steel_sword_blade"));
        player.getInventory().setItem(0, new ItemStack(steelSwordBlade));
        List<AuxiliaryIngredient> tagReq = List.of(new AuxiliaryIngredient(Ingredient.of(Tags.Items.INGOTS_IRON), 1));
        player.getInventory().setItem(1, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "heated_iron_ingot"))));
        h.assertTrue(!AuxInventory.hasAll(player, List.of(new AuxiliaryIngredient(Ingredient.of(steelSwordBlade), 1)), -1),
                "Unfinished part rejected by AuxInventory even when explicitly requested");

        // Vanilla Overgeared-replaced item yields, while unclaimed equipment (Netherite sword) stays forgeable.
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
        if (ModList.get().isLoaded("spartanweaponry")) {
            Item spartanIronDagger = BuiltInRegistries.ITEM.get(new ResourceLocation("spartanweaponry", "iron_dagger"));
            h.assertTrue(spartanIronDagger != Items.AIR, "spartanweaponry:iron_dagger loaded");
            boolean hasOgs = ModList.get().isLoaded("overgearedspartan");
            h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(spartanIronDagger)) == hasOgs,
                    "Overgeared owns Spartan iron dagger strictly when overgearedspartan is loaded (" + hasOgs + ")");
            h.assertTrue(SmithingData.current().recipesProducing(spartanIronDagger).isEmpty() == hasOgs,
                    "Immersive Smithing defers to overgearedspartan and keeps standalone Spartan intact");
        }
        if (ModList.get().isLoaded("simplyswords")) {
            Item ssIronLongsword = BuiltInRegistries.ITEM.get(new ResourceLocation("simplyswords", "iron_longsword"));
            h.assertTrue(ssIronLongsword != Items.AIR, "simplyswords:iron_longsword loaded");
            boolean hasOgSs = ModList.get().isLoaded("overgearedxsimplyswords");
            h.assertTrue(OvergearedCompat.ownsEquipment(new ItemStack(ssIronLongsword)) == hasOgSs,
                    "Overgeared owns Simply Swords iron longsword strictly when overgearedxsimplyswords is loaded (" + hasOgSs + ")");
            h.assertTrue(SmithingData.current().recipesProducing(ssIronLongsword).isEmpty() == hasOgSs,
                    "Immersive Smithing defers to overgearedxsimplyswords and keeps standalone Simply Swords intact");
            if (hasOgSs) {
                Item ogSteelLongsword = BuiltInRegistries.ITEM.get(new ResourceLocation("overgearedxsimplyswords", "steel_longsword"));
                h.assertTrue(ogSteelLongsword != Items.AIR && OvergearedCompat.ownsEquipment(new ItemStack(ogSteelLongsword)),
                        "Overgeared owns overgearedxsimplyswords:steel_longsword");
                Item ssNetLongsword = BuiltInRegistries.ITEM.get(new ResourceLocation("simplyswords", "netherite_longsword"));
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
