package com.otectus.immersivesmithing.compat.overgeared;

import com.otectus.immersivesmithing.compat.Integrations;
import com.otectus.immersivesmithing.compat.mazusfurnaces.MazusFurnacesCompat;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Compatibility authority for standalone Overgeared and its add-ons ({@code overgearedspartan},
 * {@code overgearedxsimplyswords}). Preserves active Overgeared forging/casting/assembly routes, prevents shared tags
 * from consuming hot or unfinished parts, validates preheated ingot conversions with cooling bounds, and stops
 * Immersive Smithing quality/recycling from stacking on Overgeared-owned gear.
 */
public final class OvergearedCompat {
    public static final String MOD_ID = "overgeared";
    private static final Set<String> OVERGEARED_NAMESPACES = Set.of(
            "overgeared", "overgearedspartan", "overgearedxsimplyswords", "overgeared_epic_knights", "overgeared_iaf");

    private static final TagKey<Item> TAG_HEATED_METALS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_metals"));
    private static final TagKey<Item> TAG_HOT_ITEMS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "hot_items"));
    private static final TagKey<Item> TAG_TOOL_PARTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "tool_parts"));
    private static final TagKey<Item> TAG_TOOL_CASTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "tool_casts"));

    private static final Set<ResourceLocation> OVERGEARED_STATE_COMPONENTS = Set.of(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "forging_quality"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "polished"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_component"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_time"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "failed_result"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "creator"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "cast_data"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "blueprint_data"));

    private static final ResourceLocation COMP_HEATED = ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated");
    private static final ResourceLocation COMP_HEATED_LEGACY = ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_component");
    private static final ResourceLocation COMP_HEATED_TIME = ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_time");
    private static final ResourceLocation COMP_FAILED = ResourceLocation.fromNamespaceAndPath(MOD_ID, "failed_result");
    private static final ResourceLocation COMP_CAST = ResourceLocation.fromNamespaceAndPath(MOD_ID, "cast_data");

    private static final Map<ResourceLocation, ResourceLocation> PREHEATED_INGOTS = Map.of(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_iron_ingot"), ResourceLocation.fromNamespaceAndPath("minecraft", "iron"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_copper_ingot"), ResourceLocation.fromNamespaceAndPath("minecraft", "copper"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_steel_ingot"), ResourceLocation.fromNamespaceAndPath("c", "steel"),
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "heated_silver_ingot"), ResourceLocation.fromNamespaceAndPath("c", "silver"));

    private static final long DEFAULT_COOLDOWN_TICKS = 1200L;
    private static volatile Set<Item> ownedRecipeOutputs = Set.of();

    public record PreheatedSource(ResourceLocation family, int units, String rule) {}

    public static boolean isLoaded() {
        return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    }

    public static boolean isActive() {
        return isLoaded() && ServerConfig.get(ServerConfig.OVERGEARED_INTEGRATION);
    }

    public static void rebuildOwnedResults(Collection<RecipeHolder<?>> sources, RegistryAccess access) {
        if (!isActive()) {
            ownedRecipeOutputs = Set.of();
            return;
        }
        Set<Item> markerItems = Collections.newSetFromMap(new IdentityHashMap<>());
        List<ItemStack> markerStacks = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (isOvergearedMarker(item)) {
                markerItems.add(item);
                markerStacks.add(new ItemStack(item));
            }
        }
        Set<Item> owned = Collections.newSetFromMap(new IdentityHashMap<>());
        for (RecipeHolder<?> holder : sources) {
            if (holder == null) continue;
            Recipe<?> recipe = holder.value();
            if (recipe instanceof com.otectus.immersivesmithing.recipe.SmithingRecipe) continue;
            ItemStack result;
            try {
                result = recipe.getResultItem(access);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (result.isEmpty() || result.is(Items.AIR) || isColdMetalStock(result.getItem())) continue;
            ResourceLocation recipeId = holder.id();
            ResourceLocation serId = serializerId(recipe.getSerializer());
            boolean ownedRecipe = false;
            if (serId != null && serId.getNamespace().equals(MOD_ID) && !serId.getPath().equals("cooling")) {
                ownedRecipe = true;
            } else if (OVERGEARED_NAMESPACES.contains(recipeId.getNamespace())
                    && (EquipmentClassifier.isCandidate(result) || isOvergearedPartItem(result.getItem()))) {
                ownedRecipe = true;
            } else if ((EquipmentClassifier.isCandidate(result) || isOvergearedPartItem(result.getItem())
                    || OVERGEARED_NAMESPACES.contains(BuiltInRegistries.ITEM.getKey(result.getItem()).getNamespace()))
                    && consumesOvergearedMarker(recipe, markerItems, markerStacks)) {
                ownedRecipe = true;
            }
            if (ownedRecipe) {
                owned.add(result.getItem());
            }
        }
        ownedRecipeOutputs = Set.copyOf(owned);
    }

    public static boolean ownsRecipeOutput(Item item) {
        return isActive() && ownedRecipeOutputs.contains(item);
    }

    public static boolean ownsEquipment(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return false;
        if (hasOvergearedState(stack)) return true;
        Item item = stack.getItem();
        if (isColdMetalStock(item)) return false;
        if (ownedRecipeOutputs.contains(item)) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return OVERGEARED_NAMESPACES.contains(id.getNamespace()) && !isColdMetalStock(item);
    }

    /** True if {@code stack} carries non-default Overgeared forging quality, polish, creator, failure, cast, or heat state. */
    public static boolean hasOvergearedState(ItemStack stack) {
        for (ResourceLocation id : OVERGEARED_STATE_COMPONENTS) {
            if (hasCustomComponent(stack, id)) return true;
        }
        return false;
    }

    /** True for hot metals, unfinished heads/blades/plates, casts, and failed Overgeared pieces. */
    public static boolean isHeatedOrUnfinishedPart(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return false;
        if (isUnfinishedOrFailedOrCast(stack)) return true;
        if (stack.is(TAG_HEATED_METALS)) return true;
        if (stack.is(TAG_HOT_ITEMS) && !stack.is(Items.LAVA_BUCKET)) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (PREHEATED_INGOTS.containsKey(id)
                || (OVERGEARED_NAMESPACES.contains(id.getNamespace()) && id.getPath().startsWith("heated_"))) {
            return true;
        }
        return isMarkedHeated(stack);
    }

    /** True for unfinished alloys, tool heads/blades, casts, or failed pieces that must never enter smithing stock. */
    public static boolean isUnfinishedOrFailedOrCast(ItemStack stack) {
        if (!isActive() || stack.isEmpty()) return false;
        if (stack.is(TAG_TOOL_PARTS) || stack.is(TAG_TOOL_CASTS)) return true;
        if (Boolean.TRUE.equals(getComponentValue(stack, COMP_FAILED)) || hasCustomComponent(stack, COMP_CAST)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String ns = id.getNamespace();
        String path = id.getPath();
        if (ns.equals(MOD_ID) && (path.equals("crude_steel") || path.equals("heated_crude_steel")
                || path.equals("netherite_alloy") || path.equals("heated_netherite_alloy")
                || path.endsWith("_tool_cast"))) {
            return true;
        }
        return isOvergearedPartItem(stack.getItem());
    }

    /** Maps verified preheated Overgeared ingots into ordinary molten families; excludes unrefined alloys. */
    public static Optional<PreheatedSource> resolvePreheatedIngot(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        if (!isActive()) return Optional.empty();
        if (isUnfinishedOrFailedOrCast(stack)) return Optional.empty();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        ResourceLocation family = PREHEATED_INGOTS.get(id);
        if (family == null) return Optional.empty();
        return Optional.of(new PreheatedSource(family, 9, "overgeared preheated ingot " + id));
    }

    /**
     * Returns verified remaining heat freshness in {@code [0.0, 1.0]} for a preheated input. Returns {@code 0.0} when
     * heat is absent, unverified (no valid timestamp), expired/cooled, or {@code level} is null.
     */
    public static double preheatFreshness(ItemStack stack, @Nullable Level level) {
        if (stack.isEmpty() || level == null) return 0.0;
        if (!isActive()) return 0.0;
        if (isUnfinishedOrFailedOrCast(stack)) return 0.0;
        Object rawTime = getComponentValue(stack, COMP_HEATED_TIME);
        long heatedSince = rawTime instanceof Number n ? n.longValue() : -1L;
        if (heatedSince < 0L) return 0.0;
        boolean heatedItem = PREHEATED_INGOTS.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                || stack.is(TAG_HEATED_METALS)
                || isMarkedHeated(stack);
        if (!heatedItem) return 0.0;
        long cooldown = cooldownTicks();
        long age = level.getGameTime() - heatedSince;
        if (age < 0L || age >= cooldown) return 0.0;
        return Math.max(0.0, Math.min(1.0, (cooldown - age) / (double) cooldown));
    }

    private static boolean isMarkedHeated(ItemStack stack) {
        return Boolean.TRUE.equals(getComponentValue(stack, COMP_HEATED))
                || Boolean.TRUE.equals(getComponentValue(stack, COMP_HEATED_LEGACY));
    }

    private static boolean hasCustomComponent(ItemStack stack, ResourceLocation id) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
        if (type == null) return false;
        Object val = stack.get(type);
        if (val == null) return false;
        return !Objects.equals(val, stack.getItem().components().get(type));
    }

    @Nullable
    private static Object getComponentValue(ItemStack stack, ResourceLocation id) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
        return type != null ? stack.get(type) : null;
    }

    private static boolean consumesOvergearedMarker(Recipe<?> recipe, Set<Item> markerItems, List<ItemStack> markerStacks) {
        for (Ingredient ing : recipe.getIngredients()) {
            if (ing.isEmpty()) continue;
            if (Arrays.stream(ing.getItems()).anyMatch(s -> markerItems.contains(s.getItem()))) return true;
        }
        if (recipe instanceof SmithingTransformRecipe transform) {
            for (ItemStack marker : markerStacks) {
                if (transform.isBaseIngredient(marker) || transform.isTemplateIngredient(marker)) return true;
            }
        }
        return false;
    }

    private static boolean isOvergearedMarker(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return OVERGEARED_NAMESPACES.contains(id.getNamespace()) && !isColdMetalStock(item);
    }

    private static boolean isOvergearedPartItem(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (!OVERGEARED_NAMESPACES.contains(id.getNamespace())) return false;
        if (isColdMetalStock(item)) return false;
        String path = id.getPath();
        return path.endsWith("_blade") || path.endsWith("_head") || path.endsWith("_tip")
                || path.endsWith("_elbow") || path.endsWith("_limb") || path.endsWith("_plate")
                || path.endsWith("_cast") || path.equals("crude_steel") || path.equals("heated_crude_steel")
                || path.equals("netherite_alloy") || path.equals("heated_netherite_alloy");
    }

    private static boolean isColdMetalStock(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        String ns = id.getNamespace();
        String path = id.getPath();
        if (ns.equals(MOD_ID) && (path.equals("steel_ingot") || path.equals("steel_nugget") || path.equals("steel_block"))) {
            return true;
        }
        return !ns.equals(MOD_ID) && (path.endsWith("_ingot") || path.endsWith("_nugget") || path.endsWith("_block"))
                && !path.startsWith("heated_");
    }

    @Nullable
    private static ResourceLocation serializerId(RecipeSerializer<?> serializer) {
        return BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer);
    }

    private static long cooldownTicks() {
        try {
            Class<?> cfg = Class.forName("net.stirdrem.overgeared.config.ServerConfig");
            Field f = cfg.getField("HEATED_ITEM_COOLDOWN_TICKS");
            Object val = f.get(null);
            if (val instanceof Supplier<?> sup && sup.get() instanceof Number n && n.longValue() > 0) {
                return n.longValue();
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return DEFAULT_COOLDOWN_TICKS;
    }

    public static String reason() {
        return "Overgeared active recipe or state owns this route (integrations.overgeared = true)";
    }

    private OvergearedCompat() {}
}
