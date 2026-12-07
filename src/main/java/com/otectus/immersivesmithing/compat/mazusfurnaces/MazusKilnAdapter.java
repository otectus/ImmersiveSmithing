package com.otectus.immersivesmithing.compat.mazusfurnaces;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.snissac.mazusfurnaces.kiln.KilnFuel;
import com.snissac.mazusfurnaces.kiln.KilnRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Function;

/**
 * Isolated Mazu's Furnaces adapter (only class-loaded when {@code mazusfurnaces} is installed). Provides fuel
 * temperature checks against {@link KilnFuel} and a component-preserving {@link KilnRecipe} for firing Overgeared clay casts.
 */
public final class MazusKilnAdapter {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MazuCastFiringRecipe>> MAZU_CAST_FIRING =
            SERIALIZERS.register("mazu_cast_firing", MazuCastFiringRecipe.Serializer::new);

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    public static boolean isFuelHotEnough(ItemStack stack, int minTemp) {
        KilnFuel fuel = KilnFuel.of(stack);
        return fuel == null || fuel.maxTemperature() >= minTemp;
    }

    public static final class MazuCastFiringRecipe extends KilnRecipe {
        public MazuCastFiringRecipe(String group, CookingBookCategory category, Ingredient ingredient,
                                    ItemStack result, float experience, int cookingTime, int minTemperature, float chance,
                                    Optional<String> kiln) {
            super(group, category, ingredient, result, experience, cookingTime, minTemperature, chance, kiln);
        }

        @Override
        public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider access) {
            ItemStack out = super.assemble(input, access);
            ItemStack in = input.item();
            if (!in.isEmpty()) {
                out.applyComponents(in.getComponentsPatch());
            }
            return out;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return MAZU_CAST_FIRING.get();
        }

        public static final class Serializer implements RecipeSerializer<MazuCastFiringRecipe> {
            private static final KilnRecipe.Serializer DELEGATE = new KilnRecipe.Serializer();
            private static final MapCodec<MazuCastFiringRecipe> CODEC =
                    DELEGATE.codec().xmap(Serializer::wrap, Function.identity());
            private static final StreamCodec<RegistryFriendlyByteBuf, MazuCastFiringRecipe> STREAM_CODEC =
                    DELEGATE.streamCodec().map(Serializer::wrap, Function.identity());

            @Override
            public MapCodec<MazuCastFiringRecipe> codec() {
                return CODEC;
            }

            @Override
            public StreamCodec<RegistryFriendlyByteBuf, MazuCastFiringRecipe> streamCodec() {
                return STREAM_CODEC;
            }

            private static MazuCastFiringRecipe wrap(KilnRecipe k) {
                Ingredient input = k.getIngredients().isEmpty() ? Ingredient.EMPTY : k.getIngredients().get(0);
                return new MazuCastFiringRecipe(k.getGroup(), k.category(), input,
                        k.getResultItem(RegistryAccess.EMPTY).copy(), k.getExperience(), k.getCookingTime(),
                        k.getMinTemperature(), k.getChance(), k.getKiln());
            }
        }
    }

    private MazusKilnAdapter() {}
}
