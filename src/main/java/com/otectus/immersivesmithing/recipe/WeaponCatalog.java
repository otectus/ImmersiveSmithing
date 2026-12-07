package com.otectus.immersivesmithing.recipe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.otectus.immersivesmithing.compat.CoverageDisposition;
import com.otectus.immersivesmithing.compat.CoveragePolicies;
import com.otectus.immersivesmithing.compat.Integrations;
import com.otectus.immersivesmithing.material.MaterialResolver;
import com.otectus.immersivesmithing.material.RecyclingValue;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.quality.QualityEligibility;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * The audit behind {@code docs/compatibility/inventory}: every piece of equipment a mod registers and what Immersive Smithing does with
 * it, from the live registry and the last rebuild. One entry per item: its anvil shape, the forge recipes that make it
 * (material, units, components), what became of each of the mod's own recipes for it (disabled, kept with a reason, or
 * untouched), where its forge route comes from ({@code origin}: explicit, automatic or none), the configuration selectors
 * that decided about it, whether it can carry quality and what it recycles for. Written by {@code /immersivesmithing
 * catalog} and by the GameTests, which compare it with the checked-in manifest ({@code origin} and {@code selectors} are
 * not compared).
 */
public final class WeaponCatalog {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Builds the catalog of one namespace. Needs a rebuilt {@link SmithingData}. */
    public static JsonObject build(String namespace, RegistryAccess access) {
        SmithingData data = SmithingData.current();
        JsonObject root = new JsonObject();
        root.addProperty("mod", namespace);
        root.addProperty("version", ModList.get().getModContainerById(namespace)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("not loaded"));
        Integrations.forNamespace(namespace).ifPresent(i -> root.addProperty("integration", i.id()));
        // The other mods change routes (a tin supplier, Swappable Helms): the catalog is only comparable within one set.
        JsonArray loaded = new JsonArray();
        ModList.get().getMods().stream().map(m -> m.getModId()).filter(id -> !List.of("minecraft", "forge", "neoforge", "immersive_smithing").contains(id))
                .sorted().forEach(loaded::add);
        root.add("loaded_mods", loaded);
        JsonObject versions = new JsonObject();
        ModList.get().getMods().stream().sorted(Comparator.comparing(m -> m.getModId()))
                .forEach(m -> versions.addProperty(m.getModId(), m.getVersion().toString()));
        root.add("loaded_versions", versions);
        String tested = CoveragePolicies.testedVersions().get(namespace);
        if (tested != null) root.addProperty("tested_version", tested);
        JsonArray items = new JsonArray();
        List<Item> registered = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(namespace)) registered.add(item);
        }
        registered.sort(Comparator.comparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
        java.util.Map<Item, List<RecipeHolder<?>>> sources = new java.util.HashMap<>();
        for (RecipeHolder<?> holder : data.sourceRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe instanceof SmithingRecipe) continue;
            try {
                ItemStack result = recipe.getResultItem(access);
                if (!result.isEmpty()) sources.computeIfAbsent(result.getItem(), key -> new ArrayList<>()).add(holder);
            } catch (RuntimeException | LinkageError ignored) { /* Invalid native results are not an acquisition proof. */ }
        }
        sources.values().forEach(list -> list.sort(Comparator.comparing(r -> r.id().toString())));
        for (Item item : registered) {
            ItemStack stack = new ItemStack(item);
            items.add(entry(stack, data, access, sources.getOrDefault(item, List.of())));
        }
        root.add("items", items);
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        items.forEach(e -> counts.merge(e.getAsJsonObject().get("disposition").getAsString(), 1, Integer::sum));
        JsonObject summary = new JsonObject();
        counts.forEach(summary::addProperty);
        root.add("dispositions", summary);
        return root;
    }

    /** Equipment worth an entry: anything the forge could consider, anything that deals attack damage, and any other
     *  unstackable item that wears down (firearms, flasks, horse armour has no durability and stays out). */
    static boolean isEquipment(ItemStack stack) {
        if (EquipmentClassifier.isCandidate(stack)) return true;
        if (stack.getMaxStackSize() != 1) return false;
        if (stack.isDamageableItem()) return true;
        boolean[] hasAttack = {false};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.equals(Attributes.ATTACK_DAMAGE)) hasAttack[0] = true;
        });
        return hasAttack[0];
    }

    private static JsonObject entry(ItemStack stack, SmithingData data, RegistryAccess access, List<RecipeHolder<?>> sources) {
        Item item = stack.getItem();
        JsonObject out = new JsonObject();
        out.addProperty("id", BuiltInRegistries.ITEM.getKey(item).toString());
        out.addProperty("kind", kind(stack));
        out.addProperty("shape", EquipmentClassifier.classify(stack).toString());
        JsonArray forge = new JsonArray();
        List<SmithingRecipe> recipes = new ArrayList<>(data.recipesProducing(item));
        recipes.sort(Comparator.comparing(r -> r.getId().toString()));
        for (SmithingRecipe r : recipes) {
            JsonObject f = new JsonObject();
            f.addProperty("recipe", r.getId().toString());
            f.addProperty("material", r.family().toString());
            f.addProperty("units", r.metalUnits());
            f.addProperty("recoverable_units", r.recoverableUnits());
            f.addProperty("added_content_units", r.addedContentUnits());
            f.addProperty("operation", r.auxiliary().stream().anyMatch(AuxiliaryIngredient::consumesEquipment) ? "FORGE_UPGRADE" : "FORGE_BASE");
            JsonArray replaced = new JsonArray();
            r.replaces().forEach(id -> replaced.add(id.toString()));
            f.add("replaces", replaced);
            JsonArray aux = new JsonArray();
            r.auxiliary().forEach(a -> aux.add(describe(a)));
            f.add("components", aux);
            f.addProperty("pattern", r.anvilPattern().toString());
            if (r.sourceRecipe() != null) f.addProperty("from", r.sourceRecipe().toString());
            forge.add(f);
        }
        out.add("forge", forge);
        JsonArray natives = new JsonArray();
        for (RecipeHolder<?> holder : sources) {
            ResourceLocation id = holder.id();
            Recipe<?> r = holder.value();
            JsonObject n = new JsonObject();
            n.addProperty("recipe", id.toString());
            ResourceLocation serializer = SourceRecipes.serializerId(r);
            n.addProperty("type", serializer != null ? serializer.toString() : "?");
            JsonArray ingredients = new JsonArray();
            r.getIngredients().forEach(ingredient -> ingredients.add(ingredientJson(ingredient)));
            n.add("ingredients", ingredients);
            n.addProperty("result_count", r.getResultItem(access).getCount());
            n.addProperty("result_nbt", r.getResultItem(access).saveOptional(access).toString());
            String state;
            if (data.suppressedRecipes().containsKey(id)) state = "disabled: replaced by the forge recipe";
            else if (data.retainedRecipes().containsKey(id)) state = "kept: " + data.retainedRecipes().get(id);
            else state = "untouched";
            n.addProperty("state", state);
            natives.add(n);
        }
        out.add("native", natives);
        // Where its forge route comes from, and the configuration selectors that decided anything about the item.
        out.addProperty("origin", recipes.isEmpty() ? "none" : recipes.stream().allMatch(SmithingRecipe::isAuto) ? "automatic" : "explicit");
        TreeSet<String> selectors = new TreeSet<>();
        data.decisionsFor(item).forEach(d -> { if (d.selector() != null) selectors.add(d.selector()); });
        JsonArray selectorArray = new JsonArray();
        selectors.forEach(selectorArray::add);
        out.add("selectors", selectorArray);
        out.addProperty("quality", QualityEligibility.canCarryQuality(stack));
        Optional<RecyclingValue> value = MaterialResolver.recyclingValue(stack);
        out.addProperty("recycling", value.map(v -> v.units() + " " + v.family()).orElse("none"));
        String[] disposition = disposition(stack, recipes, sources, data);
        out.addProperty("disposition", disposition[0]);
        out.addProperty("reason", disposition[1]);
        return out;
    }

    /**
     * How the item is obtained, with the reason: forged; else why its forge recipe is inactive; else the reviewed decision
     * of the coverage data; else, for a curated integration, a gap ({@code missing_support}). Other mods (automatic
     * detection) are described from their native recipes.
     */
    private static String[] disposition(ItemStack stack, List<SmithingRecipe> recipes, List<RecipeHolder<?>> sources, SmithingData data) {
        Item item = stack.getItem();
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        if (com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(namespace)) {
            return pair(CoverageDisposition.EXTERNAL_WORKFLOW, com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.reason());
        }
        if (com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat.ownsEquipment(stack)) {
            return pair(CoverageDisposition.EXTERNAL_WORKFLOW, com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat.reason());
        }
        if (com.otectus.immersivesmithing.compat.modular.ModularGearCompat.isModularEquipment(stack)) {
            return pair(CoverageDisposition.EXTERNAL_WORKFLOW, "modular equipment owns manufacturing, quality and recycling");
        }
        if (!Integrations.enabled(namespace)) {
            return pair(CoverageDisposition.INTEGRATION_DISABLED, "integration switched off in the server config; the mod is left as it ships");
        }
        if (!recipes.isEmpty()) {
            boolean auto = recipes.stream().allMatch(SmithingRecipe::isAuto);
            return pair(auto ? CoverageDisposition.FORGE_AUTO : CoverageDisposition.FORGE_DEFAULT,
                    recipes.stream().map(r -> r.getId().toString()).reduce((a, b) -> a + ", " + b).orElse(""));
        }
        // A server-config selector keeps the forge away from it: a deliberate choice of the pack, not a gap.
        String excludedBy = data.decisionsFor(item).stream().map(RecipeDecisions.Decision::selector)
                .filter(selector -> selector != null && selector.startsWith("recipes.")).findFirst().orElse(null);
        if (excludedBy != null) return pair(CoverageDisposition.EXCLUDED_BY_CONFIG, "excluded from forging by the server config (" + excludedBy + ")");
        List<String> inactive = data.report().inactiveFor(item);
        if (!inactive.isEmpty()) {
            String why = inactive.get(0);
            if (why.contains("unknown material family")) return pair(CoverageDisposition.MATERIAL_UNAVAILABLE, why);
            if (why.contains("integration is disabled")) return pair(CoverageDisposition.INTEGRATION_DISABLED, why);
            if (why.contains("native recipes it follows")) return pair(CoverageDisposition.DISABLED_BY_UPSTREAM, why);
            return pair(CoverageDisposition.MISSING_SUPPORT, why);
        }
        Optional<CoveragePolicies.Policy> policy = CoveragePolicies.policy(item);
        if (policy.isPresent()) return pair(policy.get().disposition(), policy.get().reason());
        if (!sources.isEmpty() && sources.stream().allMatch(r -> data.retainedRecipes().containsKey(r.id()))) {
            return pair(CoverageDisposition.NATIVE_TRANSFORMATION, sources.stream()
                    .map(r -> r.id() + ": " + data.retainedRecipes().get(r.id())).collect(java.util.stream.Collectors.joining("; ")));
        }
        if (Integrations.forNamespace(namespace).map(Integrations.Integration::curated).orElse(false)) {
            return pair(CoverageDisposition.MISSING_SUPPORT, "no forge recipe and no reviewed decision for this version of the mod");
        }
        // Automatic detection: explain from the native recipes.
        boolean kept = sources.stream().anyMatch(r -> data.retainedRecipes().containsKey(r.id()));
        boolean untouched = sources.stream().anyMatch(r -> !data.retainedRecipes().containsKey(r.id())
                && !data.suppressedRecipes().containsKey(r.id()));
        if (sources.isEmpty()) {
            return QualityEligibility.canCarryQuality(stack) ? pair(CoverageDisposition.PROTECTED_LOOT, "loot or unique: graded when found, never forged")
                    : pair(CoverageDisposition.NON_EQUIPMENT, "no recipe: obtained by other means");
        }
        if (kept) return pair(CoverageDisposition.NATIVE_TRANSFORMATION, "made by the mod's own recipe, kept: "
                + sources.stream().filter(r -> data.retainedRecipes().containsKey(r.id())).findFirst()
                        .map(r -> data.retainedRecipes().get(r.id())).orElse(""));
        if (untouched) return pair(CoverageDisposition.NATIVE_NONMETAL_RECIPE, "crafted as the mod ships it");
        return pair(CoverageDisposition.MISSING_SUPPORT, "its native recipes are disabled but nothing forges it");
    }

    private static String[] pair(CoverageDisposition disposition, String reason) {
        return new String[]{disposition.id(), reason};
    }

    private static String kind(ItemStack stack) {
        var role = com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.role(stack);
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.HORSE_ARMOR) return "horse_armor";
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.DECORATION) return "decoration";
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.RANGED) return "ranged";
        if (!isEquipment(stack)) return "item";
        EquipmentSlot slot = EquipmentClassifier.armorSlot(stack);
        if (slot != null) return "armor";
        if (EquipmentClassifier.isShield(stack)) return "shield";
        if (com.otectus.immersivesmithing.quality.QualityHooks.isMiningTool(stack)) return "tool";
        return "weapon";
    }

    /**
     * "2x minecraft:stick", "1x #minecraft:planks", "1x minecraft:iron_sword (reworked)". Tags are named, not expanded, so
     * the description does not change when another mod adds items to the tag.
     */
    static String describe(AuxiliaryIngredient aux) {
        return aux.count() + "x " + describe(ingredientJson(aux.ingredient())) + (aux.consumesEquipment() ? " (reworked)" : "");
    }

    private static JsonElement ingredientJson(Ingredient ingredient) {
        return Ingredient.CODEC.encodeStart(JsonOps.INSTANCE, ingredient).result().orElseGet(JsonArray::new);
    }

    private static String describe(com.google.gson.JsonElement json) {
        if (json.isJsonArray()) {
            TreeSet<String> parts = new TreeSet<>();
            json.getAsJsonArray().forEach(e -> parts.add(describe(e)));
            return String.join(" | ", parts);
        }
        if (json.isJsonObject()) {
            JsonObject o = json.getAsJsonObject();
            if (o.has("tag")) return "#" + o.get("tag").getAsString();
            if (o.has("item")) return o.get("item").getAsString();
        }
        return json.toString();
    }

    public static Path write(Path directory, String namespace, RegistryAccess access) throws IOException {
        Files.createDirectories(directory);
        Path file = directory.resolve("immersive_smithing_catalog_" + namespace + ".json");
        Files.writeString(file, GSON.toJson(build(namespace, access)) + "\n", StandardCharsets.UTF_8);
        return file;
    }

    public static String toJson(JsonObject catalog) {
        return GSON.toJson(catalog);
    }

    private WeaponCatalog() {}
}
