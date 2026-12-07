package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithingRecipe>> SMITHING = RECIPE_TYPES.register("smithing",
            () -> RecipeType.simple(ImmersiveSmithing.id("smithing")));

    private ModRecipeTypes() {}
}
