package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.compat.mazusfurnaces.MazusFurnacesCompat;
import com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

/** Forge 1.20.1 Mazu's Furnaces progression, temperature, Mazu+Overgeared bridges, and durability recycling cycle. */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MazusFurnacesCompatGameTests {

    @GameTest(template = "empty")
    public static void mazuProgressionAndFuelTemperatureRules(GameTestHelper h) {
        if (!ModList.get().isLoaded("mazusfurnaces")) {
            h.succeed();
            return;
        }
        h.assertTrue(MazusFurnacesCompat.isActive(), "Mazu's Furnaces compat active");
        var rm = h.getLevel().getServer().getRecipeManager();
        h.assertTrue(rm.byKey(new ResourceLocation(ImmersiveSmithing.MOD_ID, "compat/mazusfurnaces/smiths_forge_from_bloomery")).isPresent(),
                "smiths_forge_from_bloomery route active when mazusfurnaces loaded");

        h.setBlock(new BlockPos(1, 1, 1), ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 1, 1)));
        SmithsForgeBlockEntity.Result[] err = new SmithsForgeBlockEntity.Result[1];
        h.assertTrue(MazusFurnacesCompat.isRawOreBlocked(new ItemStack(Items.RAW_IRON)), "Raw iron flagged blocked when Mazu loaded");
        h.assertTrue(forge.insertMetal(new ItemStack(Items.RAW_IRON), 1, false, err) == 0, "Forge rejects raw_iron with Mazu");
        h.assertTrue(forge.insertMetal(new ItemStack(Items.IRON_INGOT), 1, false, err) == 1, "Forge accepts cold iron_ingot with Mazu");

        h.assertTrue(!MazusFurnacesCompat.isForgeFuelAllowed(new ItemStack(Items.STICK)), "700C stick pit-kiln fuel blocked for smiths forge");
        h.assertTrue(forge.insertFuel(new ItemStack(Items.STICK), 1, false, err) == 0, "Forge insertFuel refuses stick when Mazu active");
        h.assertTrue(MazusFurnacesCompat.isForgeFuelAllowed(new ItemStack(Items.COAL)), "High-temp coal fuel accepted");
        h.assertTrue(forge.insertFuel(new ItemStack(Items.COAL), 1, false, err) == 1, "Forge accepts coal fuel");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mazuOvergearedFallbackAndCompatYielding(GameTestHelper h) {
        if (!ModList.get().isLoaded("mazusfurnaces") || !ModList.get().isLoaded("overgeared")) {
            h.succeed();
            return;
        }
        var rm = h.getLevel().getServer().getRecipeManager();
        boolean hasCompatAddon = ModList.get().isLoaded("mazusfurnaces_overgeared_compat");
        for (String name : java.util.List.of("clay_tool_cast_firing", "bloomery_crude_steel",
                "bloomery_heated_iron", "nether_forge_heated_netherite_alloy")) {
            var key = new ResourceLocation(ImmersiveSmithing.MOD_ID, "compat/mazusfurnaces_overgeared/" + name);
            h.assertTrue(rm.byKey(key).isPresent() == !hasCompatAddon,
                    key + " expected present=" + !hasCompatAddon + " (compat addon=" + hasCompatAddon + ")");
        }
        if (!hasCompatAddon) {
            var key = new ResourceLocation(ImmersiveSmithing.MOD_ID, "compat/mazusfurnaces_overgeared/clay_tool_cast_firing");
            @SuppressWarnings("unchecked")
            var kilnRecipe = (net.minecraft.world.item.crafting.Recipe<SimpleContainer>) rm.byKey(key).orElseThrow();
            Item unfired = BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "unfired_tool_cast"));
            Item fired = BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "clay_tool_cast"));
            ItemStack in = new ItemStack(unfired);
            in.getOrCreateTag().putString("ToolType", "sword");
            in.getOrCreateTag().putInt("Amount", 2);
            ItemStack out = kilnRecipe.assemble(new SimpleContainer(in), h.getLevel().registryAccess());
            h.assertTrue(out.is(fired), "Cast firing outputs clay_tool_cast");
            h.assertTrue(out.hasTag() && "sword".equals(out.getTag().getString("ToolType")) && out.getTag().getInt("Amount") == 2,
                    "MazuCastFiringRecipe preserves ToolType and Amount NBT across firing");
        }
        // Preheated ingot credit & cooling decay check.
        Item heatedIron = BuiltInRegistries.ITEM.get(new ResourceLocation("overgeared", "heated_iron_ingot"));
        ItemStack hot = new ItemStack(heatedIron);
        h.assertTrue(OvergearedCompat.resolvePreheatedIngot(hot).isPresent(), "Heated iron maps to ordinary iron family");
        h.assertTrue(OvergearedCompat.preheatFreshness(hot, h.getLevel()) == 0.0, "Timestamp-less heated item gives zero preheat bonus");
        hot.getOrCreateTag().putLong("HeatedSince", h.getLevel().getGameTime());
        h.assertTrue(OvergearedCompat.preheatFreshness(hot, h.getLevel()) > 0.9, "Freshly heated ingot retains >0.9 freshness");
        hot.getOrCreateTag().putLong("HeatedSince", h.getLevel().getGameTime() - 2000L);
        h.assertTrue(OvergearedCompat.preheatFreshness(hot, h.getLevel()) == 0.0, "Cooled ingot expires cleanly to zero");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void durabilityScaledRecyclingAndAutomationCycle(GameTestHelper h) {
        var player = TestSupport.player(h);
        Item swordItem = OvergearedCompat.ownsRecipeOutput(Items.IRON_SWORD) ? Items.NETHERITE_SWORD : Items.IRON_SWORD;
        Item shovelItem = OvergearedCompat.ownsRecipeOutput(Items.IRON_SHOVEL) ? Items.NETHERITE_SHOVEL : Items.IRON_SHOVEL;
        var swordRecipe = SmithingRun.recipe(swordItem);
        ItemStack sword = SmithingRun.smith(h, player, swordRecipe, ItemStack.EMPTY);

        var config = TestSupport.isolateServerConfig();
        try {
            ServerConfig.SCALE_RECYCLING_BY_DURABILITY.set(true);
            int fullUnits = MaterialResolver.resolve(sword).orElseThrow().unitsEach();
            h.assertTrue(fullUnits > 0 && fullUnits <= swordRecipe.metalUnits(),
                    "Full recycling never exceeds invested units: " + fullUnits + " vs " + swordRecipe.metalUnits());

            ItemStack halfWorn = sword.copy();
            halfWorn.setDamageValue(halfWorn.getMaxDamage() / 2);
            int halfUnits = MaterialResolver.resolve(halfWorn).orElseThrow().unitsEach();
            h.assertTrue(halfUnits > 0 && halfUnits < fullUnits,
                    "Half-worn sword scales return strictly down (" + halfUnits + " < " + fullUnits + ")");
            ServerConfig.SCALE_RECYCLING_BY_DURABILITY.set(false);
            h.assertTrue(MaterialResolver.resolve(halfWorn).orElseThrow().unitsEach() == fullUnits,
                    "Disabling scaleRecyclingByDurability restores full recycling yield");
            ServerConfig.SCALE_RECYCLING_BY_DURABILITY.set(true);

            // Complete recycle-and-reforge + capability insertion + unlit player extraction cycle on a fresh forge block.
            BlockPos recyclePos = new BlockPos(2, 1, 2);
            h.setBlock(recyclePos, ModBlocks.SMITHS_FORGE.get().defaultBlockState());
            SmithsForgeBlockEntity forge = (SmithsForgeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(recyclePos));

            IItemHandler side = forge.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
            if (ModList.get().isLoaded("mazusfurnaces")) {
                h.assertTrue(side.insertItem(0, new ItemStack(Items.RAW_IRON, 1), false).getCount() == 1,
                        "Capability path respects Mazu raw-ore gating");
            }
            ItemStack rem = side.insertItem(0, new ItemStack(Items.IRON_INGOT, 1), false);
            h.assertTrue(rem.isEmpty() && forge.totalUnits() == 9, "Capability insertion deposits cold iron ingot");
            h.assertTrue(side.extractItem(0, 1, false).isEmpty(), "Forge automation capability remains insert-only");
            ItemStack extracted = forge.extractLastDeposit();
            h.assertTrue(extracted.is(Items.IRON_INGOT) && extracted.getCount() == 1 && forge.totalUnits() == 0,
                    "Unmelted deposit extracted cleanly by smith");

            // Insert halfWorn before lighting so light(forge) picks appropriate fuel for its metal family, melt it, and reforge.
            ItemStack recycleRem = side.insertItem(0, halfWorn.copy(), false);
            h.assertTrue(recycleRem.isEmpty(), "Damaged gear inserted cleanly via automation capability");
            SmithingRun.light(forge);
            SmithingRun.tick(h, forge, 500);
            int recovered = forge.totalUnits();
            h.assertTrue(recovered == halfUnits && forge.moltenUnits() == halfUnits,
                    "Recycled units match durability-scaled return: " + recovered + " vs " + halfUnits);
            ItemStack reforged = SmithingRun.smith(h, player, SmithingRun.recipe(shovelItem), ItemStack.EMPTY);
            h.assertTrue(reforged.is(shovelItem), "Completed full recycle-and-reforge cycle");
        } finally {
            TestSupport.restoreServerConfig(config);
        }
        h.succeed();
    }

    private MazusFurnacesCompatGameTests() {}
}
