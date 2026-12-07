package com.otectus.immersivesmithing.test;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.compat.SpartanTypeEnabledCondition;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.recipe.SmithingData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Automatic detection against whatever content mods are loaded (see -PcompatMods). Always writes the
 * compatibility report to run-gametest/logs so the decisions can be reviewed.
 */
@GameTestHolder(ImmersiveSmithing.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CompatGameTests {

    @GameTest(template = "empty")
    public static void autoDetectionAgainstLoadedMods(GameTestHelper h) throws Exception {
        SmithingData data = SmithingData.current();
        data.report().write(Path.of("logs"));
        RecipeManager rm = h.getLevel().getServer().getRecipeManager();
        List<SmithingRecipe> auto = data.recipes().stream().filter(SmithingRecipe::isAuto).toList();
        for (SmithingRecipe r : auto) {
            h.assertTrue(r.sourceRecipe() != null, "Auto recipe records its source");
            h.assertTrue(rm.byKey(r.getId()).isPresent(), "Auto recipe is in the recipe manager: " + r.getId());
            // A recipe that only remakes a finished piece (a sword set on a shaft) stays next to the forge recipe.
            boolean kept = data.report().retainedRecipes().stream().anyMatch(l -> l.contains("(" + r.sourceRecipe() + "): remakes a finished piece"));
            h.assertTrue(rm.byKey(r.sourceRecipe()).isEmpty() != kept, "Source recipe disabled unless it remakes a piece: " + r.sourceRecipe());
            h.assertTrue(data.suppressedRecipes().containsKey(r.sourceRecipe()) != kept, "Suppression recorded: " + r.sourceRecipe());
            h.assertTrue(r.metalUnits() > 0 && data.materials().family(r.family()).isPresent(), "Valid family and units: " + r.getId());
            String path = BuiltInRegistries.ITEM.getKey(r.resultItem()).getPath();
            h.assertTrue(!path.startsWith("wooden_") && !path.startsWith("diamond_") && !path.startsWith("stone_") && !path.startsWith("leather_"),
                    "Non-metal equipment must not be detected: " + path);
        }
        ImmersiveSmithing.LOGGER.info("Compat test: {} automatic recipes; {}", auto.size(), data.report().summary());
        h.succeed();
    }

    private static final List<String> SPARTAN_TYPES = List.of("battle_hammer", "battleaxe", "boomerang", "dagger", "flanged_mace",
            "glaive", "greatsword", "halberd", "heavy_crossbow", "javelin", "katana", "lance", "longbow", "longsword", "parrying_dagger",
            "pike", "quarterstaff", "rapier", "saber", "scythe", "spear", "throwing_knife", "tomahawk", "warhammer");
    private static final Map<String, String> SPARTAN_METALS = Map.of("iron", "minecraft:iron", "golden", "minecraft:gold",
            "copper", "minecraft:copper", "netherite", "minecraft:netherite");

    @GameTest(template = "empty")
    public static void spartanWeaponryIsSmithedByDefault(GameTestHelper h) {
        String spartanNs = ModList.get().isLoaded("spartanweaponry") ? "spartanweaponry"
                : ModList.get().isLoaded("spartan_weaponry_unofficial") ? "spartan_weaponry_unofficial" : null;
        if (spartanNs == null) {
            h.succeed();
            return;
        }
        if (com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat.isActive()
                && ModList.get().isLoaded("overgearedspartan")) {
            h.succeed();
            return;
        }
        SmithingData data = SmithingData.current();
        RecipeManager rm = h.getLevel().getServer().getRecipeManager();
        RegistryAccess access = h.getLevel().registryAccess();
        for (String type : SPARTAN_TYPES) {
            for (Map.Entry<String, String> metal : SPARTAN_METALS.entrySet()) {
                String name = spartanItemName(spartanNs, metal.getKey(), type);
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(spartanNs, name));
                h.assertTrue(item != null && item != Items.AIR, "Spartan item exists: " + name);
                List<SmithingRecipe> recipes = data.recipesProducing(item);
                h.assertTrue(recipes.size() == 1 && recipes.get(0).getId().equals(ImmersiveSmithing.id("compat/" + spartanNs + "/" + name)),
                        "One dedicated recipe for " + name + ", got " + recipes.stream().map(SmithingRecipe::getId).toList());
                SmithingRecipe r = recipes.get(0);
                h.assertTrue(r.family().toString().equals(metal.getValue()) && r.metalUnits() > 0 && r.metalUnits() % 9 == 0, "Family and units of " + name);
                h.assertTrue(r.explicitAnvilPattern() != null && r.explicitAnvilPattern().equals(ImmersiveSmithing.id(type)), "Dedicated anvil pattern for " + name);
                for (var holder : rm.getRecipes()) {
                    Recipe<?> other = holder.value();
                    if (other instanceof SmithingRecipe) continue;
                    ItemStack out;
                    try {
                        out = other.getResultItem(access);
                    } catch (RuntimeException e) {
                        continue;
                    }
                    h.assertTrue(!out.is(item), "Conventional recipe " + holder.id() + " for " + name + " must be disabled");
                }
            }
        }
        expect(h, data, spartanNs, spartanItemName(spartanNs, "iron", "longsword"), 36, spartanNs + ":handle", 1);
        expect(h, data, spartanNs, spartanItemName(spartanNs, "netherite", "longsword"), 36, spartanNs + ":handle", 1);
        expect(h, data, spartanNs, spartanItemName(spartanNs, "iron", "javelin"), 9, spartanNs + ":pole", 1);
        expect(h, data, spartanNs, "studded_club", 9, null, 0);
        expect(h, data, spartanNs, "studded_cestus", 9, null, 0);
        h.assertTrue(rm.byKey(ResourceLocation.fromNamespaceAndPath(spartanNs, "iron_arrow")).isPresent(), "Spartan arrows stay craftable");
        Item longsword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(spartanNs, "iron_longsword"));
        h.assertTrue(EquipmentClassifier.classify(new ItemStack(longsword)).equals(ImmersiveSmithing.id("longsword")), "Longsword pattern by tag");
        h.assertTrue(near(SpartanChecks.thrownJavelinDamage(h, spartanNs, new QualityData(50, 100, false)), 4.6), "Masterwork javelin: 4.0 x 1.15");
        h.assertTrue(near(SpartanChecks.thrownJavelinDamage(h, spartanNs, null), 4.0), "Javelin without quality is untouched");
        h.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", timeoutTicks = 400, batch = "spartan_toggle")
    public static void spartanDisabledWeaponTypeSuppressesCompatRecipe(GameTestHelper h) throws Exception {
        if (!ModList.get().isLoaded("spartan_weaponry_unofficial")) {
            h.succeed();
            return;
        }
        if (com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat.isActive()
                && ModList.get().isLoaded("overgearedspartan")) {
            h.succeed();
            return;
        }
        Class<?> cls = Class.forName("org.xiyu.spartanweaponryunofficial.api.crafting.condition.TypeDisabledCondition");
        Field field = cls.getField("disabledRecipeTypes");
        Collection<String> disabled = (Collection<String>) field.get(null);
        MinecraftServer server = h.getLevel().getServer();
        ResourceLocation katanaId = ImmersiveSmithing.id("compat/spartan_weaponry_unofficial/iron_katana");
        ResourceLocation longswordId = ImmersiveSmithing.id("compat/spartan_weaponry_unofficial/iron_longsword");
        h.assertTrue(SmithingData.current().recipe(katanaId) != null, "iron_katana recipe initially active");
        boolean added = false;
        try {
            if (!disabled.contains("katana")) {
                disabled.add("katana");
                added = true;
            }
            h.assertTrue(!new SpartanTypeEnabledCondition(List.of("katana")).test(ICondition.IContext.EMPTY),
                    "Condition returns false when katana is in disabledRecipeTypes");
            h.assertTrue(new SpartanTypeEnabledCondition(List.of("longsword")).test(ICondition.IContext.EMPTY),
                    "Condition returns true for non-disabled longsword");
            CompletableFuture<?> reload = server.reloadResources(server.getPackRepository().getSelectedIds());
            server.managedBlock(reload::isDone);
            SmithingData.rebuild(server);
            h.assertTrue(SmithingData.current().recipe(katanaId) == null, "Disabled katana compat recipe suppressed after reload");
            h.assertTrue(SmithingData.current().recipe(longswordId) != null, "Longsword compat recipe remains active");
        } finally {
            if (added) disabled.remove("katana");
            CompletableFuture<?> restore = server.reloadResources(server.getPackRepository().getSelectedIds());
            server.managedBlock(restore::isDone);
            SmithingData.rebuild(server);
        }
        h.assertTrue(SmithingData.current().recipe(katanaId) != null, "Katana compat recipe restored after cleanup");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spartanShieldsAreSmithed(GameTestHelper h) {
        if (!ModList.get().isLoaded("spartanshields")) {
            h.succeed();
            return;
        }
        SmithingData data = SmithingData.current();
        SmithingRecipe basic = only(h, data, "spartanshields:iron_basic_shield");
        h.assertTrue(basic.family().toString().equals("minecraft:iron") && basic.metalUnits() == 36 && basic.auxiliary().isEmpty(),
                "Iron basic shield: 36 iron, base shield dismissed, got " + basic.metalUnits() + " " + basic.auxiliary().size());
        SmithingRecipe tower = only(h, data, "spartanshields:iron_tower_shield");
        h.assertTrue(tower.metalUnits() == 54 && tower.auxiliary().isEmpty(), "Iron tower shield: 54 iron, got " + tower.metalUnits());
        SmithingRecipe netherite = only(h, data, "spartanshields:netherite_basic_shield");
        h.assertTrue(netherite.isAuto() && netherite.family().toString().equals("minecraft:netherite") && netherite.metalUnits() == 36
                        && netherite.auxiliary().isEmpty(), "Netherite basic shield upgrade: 36 netherite, got " + netherite.metalUnits());
        h.assertTrue(h.getLevel().getServer().getRecipeManager().byKey(netherite.sourceRecipe()).isEmpty(), "Smithing-table upgrade disabled");
        SmithingRecipe netheriteTower = only(h, data, "spartanshields:netherite_tower_shield");
        h.assertTrue(netheriteTower.metalUnits() == 54, "Netherite tower shield: 54 netherite, got " + netheriteTower.metalUnits());
        List<String> baseSkips = data.report().skippedEquipment().stream()
                .filter(s -> s.startsWith("spartanshields:") && s.contains("uses equipment as an ingredient")).toList();
        h.assertTrue(baseSkips.isEmpty(), "No Spartan Shields shield is skipped for its base shield: " + baseSkips);
        h.succeed();
    }

    private static SmithingRecipe only(GameTestHelper h, SmithingData data, String id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        List<SmithingRecipe> recipes = data.recipesProducing(item);
        h.assertTrue(recipes.size() == 1, "One smithing recipe for " + id + ", got " + recipes.size());
        return recipes.get(0);
    }

    private static void expect(GameTestHelper h, SmithingData data, String spartanNs, String name, int units, String auxItem, int auxCount) {
        SmithingRecipe r = only(h, data, spartanNs + ":" + name);
        h.assertTrue(r.metalUnits() == units, name + " units " + r.metalUnits() + " != " + units);
        if (auxItem == null) {
            h.assertTrue(r.auxiliary().isEmpty(), name + " has no auxiliary ingredients");
        } else {
            Item aux = BuiltInRegistries.ITEM.get(ResourceLocation.parse(auxItem));
            h.assertTrue(r.auxiliary().stream().anyMatch(a -> a.count() == auxCount && a.ingredient().test(new ItemStack(aux))),
                    name + " needs " + auxCount + " " + auxItem);
        }
    }

    private static String spartanItemName(String spartanNs, String metal, String type) {
        if ("spartan_weaponry_unofficial".equals(spartanNs)) {
            if ("boomerang".equals(type) || "javelin".equals(type) || "throwing_knife".equals(type) || "tomahawk".equals(type)) {
                return type + "_" + metal;
            }
            if ("longbow".equals(type) || "heavy_crossbow".equals(type)) {
                return type + "_" + metal + "_strengthened";
            }
        }
        return metal + "_" + type;
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1.0E-4;
    }

    /** Spartan Weaponry types, loaded only after the mod-loaded check. */
    private static final class SpartanChecks {
        static double thrownJavelinDamage(GameTestHelper h, String spartanNs, QualityData quality) {
            ItemStack javelin = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath(spartanNs, spartanItemName(spartanNs, "iron", "javelin"))));
            if (quality != null) quality.apply(javelin);
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(spartanNs, "javelin"));
            net.minecraft.world.entity.Entity thrown = type.create(h.getLevel());
            try {
                thrown.getClass().getMethod("setWeapon", ItemStack.class).invoke(thrown, javelin);
                thrown.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5)));
                var arrow = (net.minecraft.world.entity.projectile.AbstractArrow) thrown;
                arrow.setBaseDamage(4.0);
                h.getLevel().addFreshEntity(thrown);
                double damage = arrow.getBaseDamage();
                thrown.discard();
                return damage;
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
