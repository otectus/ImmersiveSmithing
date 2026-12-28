package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.compat.modular.ModularGearCompat;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.recipe.UpgradeStackData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** NeoForge 1.21.1 extended compatibility coverage: Twilight Forest, Advanced Netherite, Cataclysm, ISB, and Silent Gear. */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExtendedEquipmentAndModularGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void twilightForestAdvancedNetheriteAndCataclysm(GameTestHelper h) {
        var player = TestSupport.player(h);
        var rm = h.getLevel().getServer().getRecipeManager();

        if (ModList.get().isLoaded("twilightforest")) {
            Item ironwoodSword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "ironwood_sword"));
            ItemStack forgedIw = SmithingRun.smith(h, player, SmithingRun.recipe(ironwoodSword), ItemStack.EMPTY);
            var kbHolder = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.KNOCKBACK);
            h.assertTrue(forgedIw.getEnchantmentLevel(kbHolder) >= 1, "Forged TF ironwood sword preserves Knockback I");

            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("twilightforest", "equipment/fiery_sword")).isEmpty(), "fiery_sword suppressed");
            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("twilightforest", "equipment/fiery_iron_sword")).isEmpty(), "fiery_iron_sword suppressed");
            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("twilightforest", "equipment/fiery_chestplate")).isEmpty(), "fiery_chestplate suppressed");
            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("twilightforest", "equipment/fiery_fiery_chestplate")).isEmpty(), "fiery_fiery_chestplate suppressed");

            Item steeleafSword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "steeleaf_sword"));
            h.assertTrue(SmithingData.current().recipesProducing(steeleafSword).isEmpty(), "steeleaf excluded from forging");
            h.assertTrue(MaterialResolver.recyclingValue(new ItemStack(steeleafSword)).isEmpty(), "steeleaf non-recyclable");
        }

        if (ModList.get().isLoaded("advancednetherite")) {
            Item advSword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("advancednetherite", "netherite_iron_sword"));
            List<SmithingRecipe> recs = SmithingData.current().recipesProducing(advSword);
            h.assertTrue(recs.size() == 1 && recs.get(0).auxiliary().stream().anyMatch(a -> a.consumesEquipment()),
                    "netherite_iron_sword forged via base equipment upgrade");
            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("advancednetherite", "netherite_iron_sword_smithing")).isEmpty(),
                    "Native advancednetherite smithing suppressed");
        }

        if (ModList.get().isLoaded("cataclysm")) {
            Item ignHelm = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "ignitium_helmet"));
            h.assertTrue(SmithingData.current().recipesProducing(ignHelm).size() == 1, "ignitium_helmet upgrade active");
            h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath("cataclysm", "smithing/ignitium_helmet")).isEmpty(), "Native ignitium smithing suppressed");
            Item incin = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "the_incinerator"));
            h.assertTrue(QualityEligibility.canCarryQuality(new ItemStack(incin)), "Boss weapon the_incinerator carries quality");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void ironsSpellbooksAndModularSafety(GameTestHelper h) {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            Item spellbreaker = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "spellbreaker"));
            h.assertTrue(SmithingData.current().recipesProducing(spellbreaker).size() == 1, "spellbreaker smithing route active");
            Item mageHelm = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "netherite_mage_helmet"));
            h.assertTrue(SmithingData.current().recipesProducing(mageHelm).size() == 1, "netherite_mage_helmet upgrade route active");

            ItemStack base = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "wizard_helmet")));
            if (!base.isEmpty()) {
                base.set(DataComponents.CUSTOM_NAME, Component.literal("Archmage"));
                net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> {
                    tag.putBoolean("phantomInk", true);
                    tag.putBoolean("AncientWill_ahrim", true);
                    tag.putInt("ironsbotany_mana", 25000);
                    tag.putString("UntrustedNoise", "drop");
                });
                ItemStack upgraded = new ItemStack(mageHelm);
                UpgradeStackData.transfer(base, upgraded);
                net.minecraft.nbt.CompoundTag custom = upgraded.getOrDefault(DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                h.assertTrue(upgraded.is(mageHelm)
                                && upgraded.has(DataComponents.CUSTOM_NAME)
                                && custom.getBoolean("phantomInk")
                                && custom.getBoolean("AncientWill_ahrim")
                                && custom.getInt("ironsbotany_mana") == 25000
                                && !custom.contains("UntrustedNoise"),
                        "UpgradeStackData.transfer preserves ISB, Botania and Iron's Botany metadata while dropping untrusted keys");
            }
        }

        if (ModList.get().isLoaded("silentgear")) {
            Item crimsonIngot = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("silentgear", "crimson_iron_ingot"));
            h.assertTrue(MaterialResolver.resolve(new ItemStack(crimsonIngot)).isPresent(), "Silent Gear crimson_iron ingot meltable");
            Item sgSword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("silentgear", "sword"));
            h.assertTrue(ModularGearCompat.isModularEquipment(new ItemStack(sgSword)), "Silent Gear modular sword isolated");
            h.assertTrue(SmithingData.current().recipesProducing(sgSword).isEmpty(), "Silent Gear modular sword not overwritten");
            h.assertTrue(!QualityEligibility.canCarryQuality(new ItemStack(sgSword)), "Silent Gear modular sword skips Immersive Smithing quality");
        }
        h.succeed();
    }

    private ExtendedEquipmentAndModularGameTests() {}
}
