package com.otectus.immersivesmithing.client.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.ProcessProfile;
import com.otectus.immersivesmithing.work.ThermalProfile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The mod's own bundled data, read from its jar on the client: the 13 process profiles and the materials' heat bands as
 * shipped. The tutorials use these for their stable choreography and label them as examples, and a guide card falls back
 * to them (labelled "Example", never as the server's facts) while the server's reference has not arrived or does not have
 * the profile. Read once, on demand; a datapack's changes are what {@link KnowledgeView} shows.
 */
public final class BundledReference {
    private static final Map<String, ProcessProfile> PROFILES = new HashMap<>();
    private static final Map<String, ThermalProfile> THERMALS = new HashMap<>();
    private static boolean failedProfiles;

    /** A bundled profile by path (e.g. {@code straight_blade}), or null. */
    @Nullable
    public static synchronized ProcessProfile profile(String path) {
        if (PROFILES.containsKey(path)) return PROFILES.get(path);
        ProcessProfile profile = null;
        JsonObject json = read("data", ImmersiveSmithing.MOD_ID, ImmersiveSmithing.MOD_ID, "process_profiles", path + ".json");
        if (json != null) {
            try {
                profile = ProcessProfile.fromJson(ImmersiveSmithing.id(path), json);
            } catch (RuntimeException e) {
                if (!failedProfiles) ImmersiveSmithing.LOGGER.error("Bundled process profile {} could not be read", path, e);
                failedProfiles = true;
            }
        }
        PROFILES.put(path, profile);
        return profile;
    }

    /** A material's bundled heat bands (its {@code thermal} block), or null when it has none of its own. */
    @Nullable
    public static synchronized ThermalProfile thermal(String material) {
        if (THERMALS.containsKey(material)) return THERMALS.get(material);
        ThermalProfile thermal = null;
        JsonObject json = read("data", ImmersiveSmithing.MOD_ID, ImmersiveSmithing.MOD_ID, "materials", material + ".json");
        if (json != null && json.has("thermal") && json.get("thermal").isJsonObject()) {
            try {
                thermal = ThermalProfile.fromJson(json.getAsJsonObject("thermal"), ThermalProfile.DEFAULT);
            } catch (RuntimeException e) {
                thermal = null;
            }
        }
        THERMALS.put(material, thermal);
        return thermal;
    }

    /** A bundled smithing recipe, as shipped: what it makes, its metal and units, its components and its anvil pattern. */
    public record BundledRecipe(ItemStack result, ResourceLocation material, int units, List<ItemStack> auxiliary, ResourceLocation anvilPattern) {}

    private static final Map<String, BundledRecipe> RECIPES = new HashMap<>();

    /** A bundled recipe by path under {@code recipes/} (e.g. {@code smithing/iron_sword}), or null. Items only (tags skipped). */
    @Nullable
    public static synchronized BundledRecipe recipe(String path) {
        if (RECIPES.containsKey(path)) return RECIPES.get(path);
        BundledRecipe recipe = null;
        JsonObject json = read("data", ImmersiveSmithing.MOD_ID, "recipe", path + ".json");
        if (json != null) {
            try {
                ItemStack result = stack(GsonHelper.getAsJsonObject(json, "result"), 1);
                List<ItemStack> auxiliary = new ArrayList<>();
                for (var element : GsonHelper.getAsJsonArray(json, "auxiliary", new com.google.gson.JsonArray())) {
                    JsonObject aux = element.getAsJsonObject();
                    ItemStack stack = stack(GsonHelper.getAsJsonObject(aux, "ingredient"), GsonHelper.getAsInt(aux, "count", 1));
                    if (!stack.isEmpty()) auxiliary.add(stack);
                }
                recipe = new BundledRecipe(result, ResourceLocation.parse(GsonHelper.getAsString(json, "material")),
                        GsonHelper.getAsInt(json, "metal_units"), List.copyOf(auxiliary),
                        ResourceLocation.parse(GsonHelper.getAsString(json, "anvil_pattern", ImmersiveSmithing.MOD_ID + ":generic_equipment")));
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.error("Bundled recipe {} could not be read", path, e);
            }
        }
        RECIPES.put(path, recipe);
        return recipe;
    }

    private static ItemStack stack(JsonObject json, int count) {
        String key = json.has("id") ? GsonHelper.getAsString(json, "id") : (json.has("item") ? GsonHelper.getAsString(json, "item") : null);
        if (key == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(key)).orElse(null);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, GsonHelper.getAsInt(json, "count", count)));
    }

    /** The profile the client should describe: the server's when it has it, else the bundled example (and says which). */
    public record Resolved(@Nullable ProcessProfile profile, boolean example) {}

    public static Resolved resolveProfile(ResourceLocation id) {
        ProcessProfile live = KnowledgeView.profile(id);
        if (live != null) return new Resolved(live, false);
        if (id.getNamespace().equals(ImmersiveSmithing.MOD_ID)) return new Resolved(profile(id.getPath()), true);
        return new Resolved(null, false);
    }

    @Nullable
    private static JsonObject read(String... path) {
        try {
            var file = ModList.get().getModFileById(ImmersiveSmithing.MOD_ID).getFile();
            Path resource = file.findResource(path);
            if (!Files.exists(resource)) return null;
            try (Reader reader = Files.newBufferedReader(resource)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (Exception e) {
            return null;
        }
    }

    private BundledReference() {}
}
