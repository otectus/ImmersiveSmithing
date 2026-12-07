package com.otectus.immersivesmithing.compat.mazusfurnaces;

import com.google.gson.JsonObject;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.snissac.mazusfurnaces.kiln.KilnFuel;
import com.snissac.mazusfurnaces.kiln.KilnRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Isolated Mazu's Furnaces adapter (only class-loaded when {@code mazusfurnaces} is installed). Provides fuel
 * temperature checks against {@link KilnFuel} and a NBT-preserving {@link KilnRecipe} for firing Overgeared clay casts.
 */
public final class MazusKilnAdapter {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ImmersiveSmithing.MOD_ID);

    public static final RegistryObject<RecipeSerializer<MazuCastFiringRecipe>> MAZU_CAST_FIRING =
            SERIALIZERS.register("mazu_cast_firing", MazuCastFiringRecipe.Serializer::new);

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    public static boolean isFuelHotEnough(ItemStack stack, int minTemp) {
        KilnFuel fuel = KilnFuel.of(stack);
        return fuel == null || fuel.maxTemperature() >= minTemp;
    }

    public static final class MazuCastFiringRecipe extends KilnRecipe {
        public MazuCastFiringRecipe(ResourceLocation id, String group, CookingBookCategory category, Ingredient ingredient,
                                    ItemStack result, float experience, int cookingTime, int minTemperature, float chance,
                                    Optional<String> kiln) {
            super(id, group, category, ingredient, result, experience, cookingTime, minTemperature, chance, kiln);
        }

        @Override
        public ItemStack assemble(Container container, RegistryAccess access) {
            ItemStack out = super.assemble(container, access);
            ItemStack input = container.getContainerSize() > 0 ? container.getItem(0) : ItemStack.EMPTY;
            if (!input.isEmpty() && input.hasTag()) {
                out.setTag(input.getTag().copy());
            }
            return out;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return MAZU_CAST_FIRING.get();
        }

        public static final class Serializer implements RecipeSerializer<MazuCastFiringRecipe> {
            private static final KilnRecipe.Serializer DELEGATE = new KilnRecipe.Serializer();

            @Override
            public MazuCastFiringRecipe fromJson(ResourceLocation id, JsonObject json) {
                return wrap(DELEGATE.fromJson(id, json));
            }

            @Override
            @Nullable
            public MazuCastFiringRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
                KilnRecipe k = DELEGATE.fromNetwork(id, buf);
                return k == null ? null : wrap(k);
            }

            @Override
            public void toNetwork(FriendlyByteBuf buf, MazuCastFiringRecipe recipe) {
                DELEGATE.toNetwork(buf, recipe);
            }

            private static MazuCastFiringRecipe wrap(KilnRecipe k) {
                return new MazuCastFiringRecipe(k.getId(), k.getGroup(), k.category(), k.input(),
                        k.getResultItem(RegistryAccess.EMPTY).copy(), k.getExperience(), k.getCookingTime(),
                        k.getMinTemperature(), k.getChance(), k.getKiln());
            }
        }
    }

    private MazusKilnAdapter() {}
}
