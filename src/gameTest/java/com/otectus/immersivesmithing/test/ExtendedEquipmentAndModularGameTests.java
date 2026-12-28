package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.compat.modular.ModularGearCompat;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.recipe.UpgradeStackData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Forge 1.20.1 extended compatibility coverage: Twilight Forest, Advanced Netherite, Cataclysm, ISB, IaF, and Modular gear. */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExtendedEquipmentAndModularGameTests {

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void twilightForestAdvancedNetheriteAndCataclysm(GameTestHelper h) {
        var player = TestSupport.player(h);
        var rm = h.getLevel().getServer().getRecipeManager();

        if (ModList.get().isLoaded("twilightforest")) {
            Item ironwoodSword = BuiltInRegistries.ITEM.get(new ResourceLocation("twilightforest", "ironwood_sword"));
            ItemStack forgedIw = SmithingRun.smith(h, player, SmithingRun.recipe(ironwoodSword), ItemStack.EMPTY);
            h.assertTrue(forgedIw.getEnchantmentLevel(Enchantments.KNOCKBACK) >= 1, "Forged TF ironwood sword preserves Knockback I");

            // Dual fiery bypasses disabled
            h.assertTrue(rm.byKey(new ResourceLocation("twilightforest", "equipment/fiery_sword")).isEmpty(), "fiery_sword native suppressed");
            h.assertTrue(rm.byKey(new ResourceLocation("twilightforest", "equipment/fiery_iron_sword")).isEmpty(), "fiery_iron_sword tear bypass suppressed");
            h.assertTrue(rm.byKey(new ResourceLocation("twilightforest", "equipment/fiery_chestplate")).isEmpty(), "fiery_chestplate native suppressed");
            h.assertTrue(rm.byKey(new ResourceLocation("twilightforest", "equipment/fiery_fiery_chestplate")).isEmpty(), "fiery_fiery_chestplate tear bypass suppressed");

            Item steeleafSword = BuiltInRegistries.ITEM.get(new ResourceLocation("twilightforest", "steeleaf_sword"));
            h.assertTrue(SmithingData.current().recipesProducing(steeleafSword).isEmpty(), "steeleaf excluded from forging");
            h.assertTrue(MaterialResolver.recyclingValue(new ItemStack(steeleafSword)).isEmpty(), "steeleaf non-recyclable");
        }

        if (ModList.get().isLoaded("advancednetherite")) {
            Item advSword = BuiltInRegistries.ITEM.get(new ResourceLocation("advancednetherite", "netherite_iron_sword"));
            List<SmithingRecipe> recs = SmithingData.current().recipesProducing(advSword);
            h.assertTrue(recs.size() == 1 && recs.get(0).auxiliary().stream().anyMatch(a -> a.consumesEquipment()),
                    "netherite_iron_sword forged via base equipment upgrade");
            h.assertTrue(rm.byKey(new ResourceLocation("advancednetherite", "netherite_iron_sword_smithing")).isEmpty(),
                    "Native advancednetherite smithing suppressed");
        }

        if (ModList.get().isLoaded("cataclysm")) {
            Item ignHelm = BuiltInRegistries.ITEM.get(new ResourceLocation("cataclysm", "ignitium_helmet"));
            h.assertTrue(SmithingData.current().recipesProducing(ignHelm).size() == 1, "ignitium_helmet upgrade active");
            h.assertTrue(rm.byKey(new ResourceLocation("cataclysm", "smithing/ignitium_helmet")).isEmpty(), "Native ignitium smithing suppressed");
            Item incin = BuiltInRegistries.ITEM.get(new ResourceLocation("cataclysm", "the_incinerator"));
            h.assertTrue(QualityEligibility.canCarryQuality(new ItemStack(incin)), "Boss weapon the_incinerator carries quality");
            if (ModList.get().isLoaded("spartancataclysm")) {
                Item ignDagger = BuiltInRegistries.ITEM.get(new ResourceLocation("spartancataclysm", "ignitium_dagger"));
                h.assertTrue(SmithingData.current().recipesProducing(ignDagger).size() == 1, "spartancataclysm ignitium_dagger active");
                h.assertTrue(rm.byKey(new ResourceLocation("spartancataclysm", "ignitium_dagger_smithing")).isEmpty(), "Native spartancataclysm smithing suppressed");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ironsSpellbooksIceAndFireAndModularSafety(GameTestHelper h) {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            Item spellbreaker = BuiltInRegistries.ITEM.get(new ResourceLocation("irons_spellbooks", "spellbreaker"));
            h.assertTrue(SmithingData.current().recipesProducing(spellbreaker).size() == 1, "spellbreaker smithing route active");
            Item mageHelm = BuiltInRegistries.ITEM.get(new ResourceLocation("irons_spellbooks", "netherite_mage_helmet"));
            h.assertTrue(SmithingData.current().recipesProducing(mageHelm).size() == 1, "netherite_mage_helmet upgrade route active");
            // Verify UpgradeStackData preserves Iron's Spells custom NBT keys when upgrading.
            ItemStack base = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("irons_spellbooks", "wizard_helmet")));
            CompoundTag spells = new CompoundTag();
            spells.putInt("maxSpells", 2);
            base.getOrCreateTag().put("ISB_Spells", spells);
            base.getOrCreateTag().putBoolean("phantomInk", true);
            base.getOrCreateTag().putBoolean("AncientWill_ahrim", true);
            base.getOrCreateTag().putInt("ironsbotany_mana", 25000);
            base.getOrCreateTag().putString("UntrustedNoise", "drop");
            ItemStack upgraded = new ItemStack(mageHelm);
            UpgradeStackData.transfer(base, upgraded);
            h.assertTrue(upgraded.hasTag()
                            && upgraded.getTag().contains("ISB_Spells")
                            && upgraded.getTag().getBoolean("phantomInk")
                            && upgraded.getTag().getBoolean("AncientWill_ahrim")
                            && upgraded.getTag().getInt("ironsbotany_mana") == 25000
                            && !upgraded.getTag().contains("UntrustedNoise"),
                    "UpgradeStackData preserves ISB_Spells, Botania armor upgrades and Iron's Botany mana while dropping untrusted keys");
        }

        if (ModList.get().isLoaded("iceandfire")) {
            Item metalCuHelm = BuiltInRegistries.ITEM.get(new ResourceLocation("iceandfire", "armor_copper_metal_helmet"));
            Item dragonCuHelm = BuiltInRegistries.ITEM.get(new ResourceLocation("iceandfire", "armor_copper_helmet"));
            h.assertTrue(SmithingData.current().recipesProducing(metalCuHelm).size() == 1, "armor_copper_metal_helmet forged with copper");
            h.assertTrue(SmithingData.current().recipesProducing(dragonCuHelm).isEmpty(), "Dragonscale copper helmet kept native");
            Item fireSword = BuiltInRegistries.ITEM.get(new ResourceLocation("iceandfire", "dragonsteel_fire_sword"));
            h.assertTrue(SmithingData.current().recipesProducing(fireSword).size() == 1, "dragonsteel_fire_sword forged");
            Item tideTrident = BuiltInRegistries.ITEM.get(new ResourceLocation("iceandfire", "tide_trident"));
            h.assertTrue(QualityEligibility.canCarryQuality(new ItemStack(tideTrident)), "tide_trident carries quality");
        }

        if (ModList.get().isLoaded("silentgear")) {
            Item crimsonIngot = BuiltInRegistries.ITEM.get(new ResourceLocation("silentgear", "crimson_iron_ingot"));
            h.assertTrue(MaterialResolver.resolve(new ItemStack(crimsonIngot)).isPresent(), "Silent Gear crimson_iron ingot meltable");
            Item sgSword = BuiltInRegistries.ITEM.get(new ResourceLocation("silentgear", "sword"));
            h.assertTrue(ModularGearCompat.isModularEquipment(new ItemStack(sgSword)), "Silent Gear modular sword isolated");
            h.assertTrue(SmithingData.current().recipesProducing(sgSword).isEmpty(), "Silent Gear modular sword not overwritten");
            h.assertTrue(!QualityEligibility.canCarryQuality(new ItemStack(sgSword)), "Silent Gear modular sword skips Immersive Smithing quality");
        }

        if (ModList.get().isLoaded("tconstruct")) {
            Item cobaltIngot = BuiltInRegistries.ITEM.get(new ResourceLocation("tconstruct", "cobalt_ingot"));
            h.assertTrue(MaterialResolver.resolve(new ItemStack(cobaltIngot)).isPresent(), "Tinkers cobalt ingot meltable");
            Item cleaver = BuiltInRegistries.ITEM.get(new ResourceLocation("tconstruct", "cleaver"));
            h.assertTrue(ModularGearCompat.isModularEquipment(new ItemStack(cleaver)), "Tinkers cleaver isolated");
            h.assertTrue(SmithingData.current().recipesProducing(cleaver).isEmpty(), "Tinkers cleaver not overwritten");
        }

        if (ModList.get().isLoaded("tetra")) {
            Item modSword = BuiltInRegistries.ITEM.get(new ResourceLocation("tetra", "modular_sword"));
            h.assertTrue(ModularGearCompat.isModularEquipment(new ItemStack(modSword)), "Tetra modular sword isolated");
            h.assertTrue(SmithingData.current().recipesProducing(modSword).isEmpty(), "Tetra modular sword not overwritten");
        }
        h.succeed();
    }

    private ExtendedEquipmentAndModularGameTests() {}
}
