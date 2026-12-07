package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.material.MaterialFamily;
import com.otectus.immersivesmithing.material.MaterialUnits;
import com.otectus.immersivesmithing.minigame.EquipmentClassifier;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.registry.ModRecipeSerializers;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One smithable item: which material family and how many units it takes, which auxiliary ingredients, and
 * which forge and anvil patterns it uses. Explicit recipes come from datapacks; automatic ones are generated
 * from crafting recipes at reload and inserted into the recipe manager so clients (and JEI) receive them too.
 */
public class SmithingRecipe implements Recipe<RecipeInput> {
    private static final ResourceLocation UNASSIGNED_ID = ImmersiveSmithing.id("unassigned");

    private ResourceLocation id;
    private final ResourceLocation family;
    private final int metalUnits;
    private final List<AuxiliaryIngredient> auxiliary;
    private final ItemStack result;
    private final ResourceLocation forgePattern;
    @Nullable
    private final ResourceLocation anvilPattern;
    private final boolean auto;
    @Nullable
    private final ResourceLocation sourceRecipe;
    /**
     * Server side only: whether a consumed equipment auxiliary hands its data (enchantments, name, lore, damage) to the
     * result, as a smithing-table upgrade does. Explicit recipes default to keeping it ({@code keep_base_data});
     * automatic ones follow their source recipe. See {@link ResultAssembler}.
     */
    private boolean keepBaseData = true;
    /**
     * Server side only: the native recipes this recipe takes over ({@code replaces}, disabled while it is active) and the
     * ones it is merely derived from ({@code derived_from}). A recipe with either list is active only while at least one
     * of the recipes it names is loaded, so a pack that removes the native recipe also removes the forge alternative.
     */
    private List<ResourceLocation> replaces = List.of();
    private List<ResourceLocation> derivedFrom = List.of();
    private boolean resolveEpicSource;
    @Nullable private ResourceLocation policyTemplate;
    private int recoverableUnits = -1;
    private int addedContentUnits = -1;
    /** Optional explicit process profile ({@code process_profile}); otherwise resolved from the pattern. Synced to clients. */
    @Nullable
    private ResourceLocation processProfile;

    // Presentation data. Filled in on the server during rebuild and carried to clients over the network.
    private Component familyName;
    private List<List<ItemStack>> metalDisplay = List.of();
    @Nullable
    private ResourceLocation resolvedAnvilPattern;

    public SmithingRecipe(@Nullable ResourceLocation id, ResourceLocation family, int metalUnits, List<AuxiliaryIngredient> auxiliary,
                          ItemStack result, ResourceLocation forgePattern, @Nullable ResourceLocation anvilPattern,
                          boolean auto, @Nullable ResourceLocation sourceRecipe) {
        this.id = id != null ? id : UNASSIGNED_ID;
        this.family = family;
        this.metalUnits = metalUnits;
        this.auxiliary = List.copyOf(auxiliary);
        this.result = result;
        this.forgePattern = forgePattern;
        this.anvilPattern = anvilPattern;
        this.auto = auto;
        this.sourceRecipe = sourceRecipe;
        this.familyName = MaterialFamily.defaultName(family);
    }

    public SmithingRecipe setId(ResourceLocation id) {
        if (id != null) this.id = id;
        return this;
    }
    public int metalUnits() { return metalUnits; }
    public ResourceLocation family() { return family; }
    public List<AuxiliaryIngredient> auxiliary() { return auxiliary; }
    public ItemStack result() { return result; }
    public ResourceLocation forgePattern() { return forgePattern; }
    @Nullable public ResourceLocation explicitAnvilPattern() { return anvilPattern; }
    public boolean isAuto() { return auto; }
    @Nullable public ResourceLocation sourceRecipe() { return sourceRecipe; }
    public boolean keepsBaseData() { return keepBaseData; }
    public SmithingRecipe keepBaseData(boolean keep) {
        this.keepBaseData = keep;
        return this;
    }
    /** Native recipes this recipe takes over: disabled while it is active. Server side only. */
    public List<ResourceLocation> replaces() { return replaces; }
    /** Native recipes this recipe derives from (kept enabled upstream). Server side only. */
    public List<ResourceLocation> derivedFrom() { return derivedFrom; }
    /** Every native recipe this recipe follows (replaced or only derived from); empty for a standalone recipe. */
    public List<ResourceLocation> follows() {
        if (derivedFrom.isEmpty()) return replaces;
        List<ResourceLocation> all = new ArrayList<>(replaces);
        derivedFrom.forEach(id -> { if (!all.contains(id)) all.add(id); });
        return all;
    }
    public SmithingRecipe sources(List<ResourceLocation> replaces, List<ResourceLocation> derivedFrom) {
        this.replaces = List.copyOf(replaces);
        this.derivedFrom = List.copyOf(derivedFrom);
        return this;
    }
    public boolean resolvesEpicSource() { return resolveEpicSource; }
    public SmithingRecipe resolveEpicSource(boolean resolve) { resolveEpicSource = resolve; return this; }
    @Nullable public ResourceLocation policyTemplate() { return policyTemplate; }
    public SmithingRecipe policyTemplate(ResourceLocation id) { policyTemplate = id; return this; }
    /** Proven total primary metal, including a consumed base; separate from the forge charge. */
    public int recoverableUnits() { return recoverableUnits >= 0 ? recoverableUnits : metalUnits; }
    public SmithingRecipe recoverableUnits(int units) { recoverableUnits = Math.max(0, units); return this; }
    public int addedContentUnits() { return addedContentUnits >= 0 ? addedContentUnits : metalUnits; }
    /** The recipe's own process profile id, if it names one ({@code process_profile}). */
    @Nullable public ResourceLocation processProfile() { return processProfile; }
    public SmithingRecipe processProfile(@Nullable ResourceLocation id) { processProfile = id; return this; }
    public SmithingRecipe addedContentUnits(int units) { addedContentUnits = Math.max(0, units); return this; }
    public Component familyName() { return familyName; }
    public List<List<ItemStack>> metalDisplay() { return metalDisplay; }

    /** The anvil pattern: explicit if given, otherwise the closest pattern family for the result. */
    public ResourceLocation anvilPattern() {
        if (anvilPattern != null) return anvilPattern;
        if (resolvedAnvilPattern != null) return resolvedAnvilPattern;
        return EquipmentClassifier.classify(result);
    }

    public Item resultItem() {
        return result.getItem();
    }

    public void setDisplay(Component familyName, List<List<ItemStack>> metalDisplay, @Nullable ResourceLocation resolvedAnvilPattern) {
        this.familyName = familyName;
        this.metalDisplay = metalDisplay;
        this.resolvedAnvilPattern = resolvedAnvilPattern;
    }

    /** Ingots (and nuggets for the remainder) that represent {@code units} of a family, as JEI slot contents. */
    public static List<List<ItemStack>> metalDisplay(MaterialFamily family, int units) {
        List<List<ItemStack>> slots = new ArrayList<>();
        int ingots = units / MaterialUnits.INGOT;
        int nuggets = units % MaterialUnits.INGOT;
        List<Item> ingotItems = family.ingotItems();
        List<Item> nuggetItems = family.nuggetItems();
        if (ingots > 0 && !ingotItems.isEmpty()) {
            slots.add(ingotItems.stream().map(i -> new ItemStack(i, ingots)).toList());
        }
        if (nuggets > 0 && !nuggetItems.isEmpty()) {
            slots.add(nuggetItems.stream().map(i -> new ItemStack(i, nuggets)).toList());
        }
        if (slots.isEmpty()) {
            ItemStack rep = family.representative();
            if (!rep.isEmpty()) slots.add(List.of(rep));
        }
        return List.copyOf(slots);
    }

    @Override
    public boolean matches(RecipeInput container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput container, HolderLookup.Provider access) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider access) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        auxiliary.forEach(a -> list.add(a.ingredient()));
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean isIncomplete() {
        return false;
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModItems.SMITHS_FORGE.get());
    }

    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SMITHING.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipeTypes.SMITHING.get();
    }
}
