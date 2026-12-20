package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.api.ISmithingRecipeProvider;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.minigame.ForgePattern;
import com.otectus.immersivesmithing.quality.*;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.util.List;

/** NeoForge 1.21.1 coexistence checks for Overgeared + Epic Knights. */
@GameTestHolder("immersive_smithing_coexistence")
@PrefixGameTestTemplate(false)
public final class ExternalWorkflowGameTests {
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void nativeManufacturingRetainsEverySourceAcrossReload(GameTestHelper h) throws IOException {
        h.assertTrue(!ExternalWorkflow.namespaces().isEmpty(), "A real manufacturing bridge is loaded");
        var server = h.getLevel().getServer();
        var before = SmithingData.current().sourceRecipes().stream()
                .filter(holder -> !(holder.value() instanceof SmithingRecipe)).toList();
        h.assertTrue(before.stream().anyMatch(holder -> ExternalWorkflow.owns(holder.id().getNamespace())),
                "Native manufacturing recipes are present");
        SmithingData.rebuild(server);
        SmithingData.rebuild(server);
        for (var source : before) {
            h.assertTrue(server.getRecipeManager().byKey(source.id()).map(holder -> holder.value() == source.value()).orElse(false),
                    "Native recipe preserved exactly: " + source.id());
        }
        h.assertTrue(SmithingData.current().suppressedRecipes().isEmpty(), "No native route suppressed by our workflow");
        for (var item : BuiltInRegistries.ITEM) {
            var stack = new ItemStack(item);
            if (!ExternalWorkflow.owns(stack)) continue;
            h.assertTrue(SmithingData.current().recipesProducing(item).isEmpty(), "No bypass for " + BuiltInRegistries.ITEM.getKey(item));
            h.assertTrue(MaterialResolver.resolve(stack).isEmpty(), "Native heat/metallurgy retained for " + BuiltInRegistries.ITEM.getKey(item));
        }
        for (String mod : CoverageGameTests.loadedMods()) {
            com.otectus.immersivesmithing.recipe.WeaponCatalog.write(java.nio.file.Path.of("logs"), mod, h.getLevel().registryAccess());
        }
        RegistryDumpGameTests.dumpRegistriesWhenAsked(h);
    }

    @GameTest(template = "empty")
    public static void importedQualityCannotStackWithTheOwnersQuality(GameTestHelper h) {
        for (String id : List.of("minecraft:iron_sword", "magistuarmory:steel_bastardsword", "magistuarmory:knight_chestplate")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)), "Real owner fixture exists: " + id);
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            ItemStack nativeStack = new ItemStack(item);
            var nativeModifiers = nativeStack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers();
            ItemStack imported = nativeStack.copy();
            new QualityData(100, 100, false).apply(imported);
            imported.set(ModDataComponents.DURABILITY_CARRY.get(), 0.375);
            imported.setDamageValue(7);
            var saved = imported.copy();
            h.assertTrue(imported.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().equals(nativeModifiers),
                    "No added damage modifier: " + id);
            h.assertTrue(QualityHooks.adjustDamage(imported, 7) == 7 && ProjectileEfficacy.efficacy(imported) == 1,
                    "Native durability and ranged damage: " + id);
            h.assertTrue(ItemStack.matches(imported, saved), "Read-only coexistence preserves imported metadata");
            h.assertTrue(MaterialResolver.recyclingValue(imported).isEmpty(), "No imported recycling shortcut");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void recipeProviderCannotBypassTheNativeOwner(GameTestHelper h) {
        var id = ResourceLocation.fromNamespaceAndPath("immersive_smithing", "test/external_owner");
        ISmithingRecipeProvider provider = (materials, access) -> List.of(new SmithingRecipe(id,
                ResourceLocation.fromNamespaceAndPath("minecraft", "iron"), 1, List.of(), new ItemStack(Items.IRON_SWORD),
                ForgePattern.STANDARD, ResourceLocation.fromNamespaceAndPath("immersive_smithing", "sword"), false, null));
        try {
            ImmersiveSmithingAPI.registerRecipeProvider(provider);
            SmithingData.rebuild(h.getLevel().getServer());
            h.assertTrue(SmithingData.current().recipe(id) == null
                    && h.getLevel().getRecipeManager().byKey(id).isEmpty(), "Provider cannot reintroduce an owned route");
        } finally {
            ImmersiveSmithingAPI.recipeProviders().remove(provider);
            SmithingData.rebuild(h.getLevel().getServer());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void externalWorkflowMaterialRefusalAndUnrelatedRejection(GameTestHelper h) {
        if (!com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(new ItemStack(Items.IRON_INGOT))) {
            h.succeed();
            return;
        }
        h.assertTrue(com.otectus.immersivesmithing.material.MaterialResolver.isExternalWorkflowMaterial(new ItemStack(Items.IRON_INGOT)),
                "isExternalWorkflowMaterial true for vanilla iron_ingot");
        h.assertTrue(!com.otectus.immersivesmithing.material.MaterialResolver.isExternalWorkflowMaterial(new ItemStack(Items.COBBLESTONE)),
                "isExternalWorkflowMaterial false for cobblestone");

        net.minecraft.world.item.Item heatedIron = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("overgeared", "heated_iron_ingot"));
        if (heatedIron != Items.AIR) {
            h.assertTrue(com.otectus.immersivesmithing.material.MaterialResolver.isExternalWorkflowMaterial(new ItemStack(heatedIron)),
                    "isExternalWorkflowMaterial true for heated_iron_ingot when Overgeared loaded");
        }

        net.minecraft.server.level.ServerLevel level = h.getLevel();
        net.minecraft.core.BlockPos relForge = new net.minecraft.core.BlockPos(2, 1, 2);
        net.minecraft.core.BlockPos absForge = h.absolutePos(relForge);
        h.setBlock(relForge, com.otectus.immersivesmithing.registry.ModBlocks.SMITHS_FORGE.get().defaultBlockState());
        IronAndGuideRegressionGameTests.Smith smith = new IronAndGuideRegressionGameTests.Smith(h, relForge);
        smith.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 2));
        IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, net.minecraft.core.Direction.NORTH,
                IronAndGuideRegressionGameTests.px(8.0, 12.0, 11.0), net.minecraft.core.Direction.UP);
        h.assertTrue(smith.toldKeys.contains("external_workflow_metal") && smith.getMainHandItem().getCount() == 2,
                "Iron ingot emits external_workflow_metal and stays in hand: " + smith.toldKeys);

        if (heatedIron != Items.AIR) {
            smith.clearMessages();
            smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(heatedIron, 2));
            IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, net.minecraft.core.Direction.NORTH,
                    IronAndGuideRegressionGameTests.px(8.0, 12.0, 11.0), net.minecraft.core.Direction.UP);
            h.assertTrue(smith.toldKeys.contains("external_workflow_metal") && smith.getMainHandItem().getCount() == 2,
                    "Heated iron emits external_workflow_metal and stays in hand: " + smith.toldKeys);
        }

        smith.clearMessages();
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 2));
        IronAndGuideRegressionGameTests.useForgeLocal(level, smith, absForge, net.minecraft.core.Direction.NORTH,
                IronAndGuideRegressionGameTests.px(8.0, 12.0, 11.0), net.minecraft.core.Direction.UP);
        h.assertTrue(smith.toldKeys.contains("not_metal") && smith.getMainHandItem().getCount() == 2,
                "Unrelated item emits not_metal and stays in hand: " + smith.toldKeys);
        h.succeed();
    }

    private ExternalWorkflowGameTests() {}
}
