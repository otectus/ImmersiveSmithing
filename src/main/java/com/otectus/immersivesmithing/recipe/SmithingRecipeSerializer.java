package com.otectus.immersivesmithing.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.minigame.ForgePattern;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JSON format:
 * <pre>
 * {
 *   "type": "immersive_smithing:smithing",
 *   "material": "minecraft:iron",
 *   "metal_units": 27,
 *   "auxiliary": [{"ingredient": {"item": "minecraft:stick"}, "count": 2}],
 *   "result": {"id": "minecraft:iron_pickaxe"},
 *   "forge_pattern": "immersive_smithing:standard",
 *   "anvil_pattern": "immersive_smithing:pickaxe",
 *   "keep_base_data": true,
 *   "process_profile": "immersive_smithing:straight_blade"
 * }
 * </pre>
 * {@code forge_pattern} is still read for compatibility but no longer used; {@code process_profile} is optional (the anvil
 * pattern, then the equipment classifier, choose one otherwise).
 */
public class SmithingRecipeSerializer implements RecipeSerializer<SmithingRecipe> {
    private static final ResourceLocation UNASSIGNED_ID = ImmersiveSmithing.id("unassigned");

    private record Raw(
            ResourceLocation family,
            int metalUnits,
            Optional<String> sourcePolicy,
            List<AuxiliaryIngredient> auxiliary,
            ItemStack result,
            ResourceLocation forgePattern,
            Optional<ResourceLocation> anvilPattern,
            boolean keepBaseData,
            List<ResourceLocation> replaces,
            List<ResourceLocation> derivedFrom,
            Optional<ResourceLocation> processProfile
    ) {}

    private static final MapCodec<Raw> RAW_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            ResourceLocation.CODEC.fieldOf("material").forGetter(Raw::family),
            Codec.INT.optionalFieldOf("metal_units", -1).forGetter(Raw::metalUnits),
            Codec.STRING.optionalFieldOf("source_policy").forGetter(Raw::sourcePolicy),
            AuxiliaryIngredient.CODEC.listOf().optionalFieldOf("auxiliary", List.of()).forGetter(Raw::auxiliary),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Raw::result),
            ResourceLocation.CODEC.optionalFieldOf("forge_pattern", ForgePattern.STANDARD).forGetter(Raw::forgePattern),
            ResourceLocation.CODEC.optionalFieldOf("anvil_pattern").forGetter(Raw::anvilPattern),
            Codec.BOOL.optionalFieldOf("keep_base_data", true).forGetter(Raw::keepBaseData),
            ResourceLocation.CODEC.listOf().optionalFieldOf("replaces", List.of()).forGetter(Raw::replaces),
            ResourceLocation.CODEC.listOf().optionalFieldOf("derived_from", List.of()).forGetter(Raw::derivedFrom),
            ResourceLocation.CODEC.optionalFieldOf("process_profile").forGetter(Raw::processProfile)
    ).apply(inst, Raw::new));

    public static final MapCodec<SmithingRecipe> CODEC = RAW_CODEC.flatXmap(
            raw -> {
                boolean epic = false;
                if (raw.sourcePolicy().isPresent()) {
                    if (!raw.sourcePolicy().get().equals("epic_knights")) {
                        return DataResult.error(() -> "Unknown source_policy (expected epic_knights)");
                    }
                    epic = true;
                }
                int units = epic ? 1 : raw.metalUnits();
                if (units <= 0) {
                    return DataResult.error(() -> "metal_units must be positive");
                }
                if (raw.result().isEmpty()) {
                    return DataResult.error(() -> "Smithing recipe result is empty");
                }
                SmithingRecipe recipe = new SmithingRecipe(
                        UNASSIGNED_ID,
                        raw.family(),
                        units,
                        raw.auxiliary(),
                        raw.result(),
                        raw.forgePattern(),
                        raw.anvilPattern().orElse(null),
                        false,
                        null
                ).keepBaseData(raw.keepBaseData())
                        .resolveEpicSource(epic)
                        .sources(raw.replaces(), raw.derivedFrom())
                        .processProfile(raw.processProfile().orElse(null));
                return DataResult.success(recipe);
            },
            recipe -> DataResult.success(new Raw(
                    recipe.family(),
                    recipe.metalUnits(),
                    recipe.resolvesEpicSource() ? Optional.of("epic_knights") : Optional.empty(),
                    recipe.auxiliary(),
                    recipe.result(),
                    recipe.forgePattern(),
                    Optional.ofNullable(recipe.explicitAnvilPattern()),
                    recipe.keepsBaseData(),
                    recipe.replaces(),
                    recipe.derivedFrom(),
                    Optional.ofNullable(recipe.processProfile())
            ))
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, SmithingRecipe> STREAM_CODEC = StreamCodec.of(
            SmithingRecipeSerializer::toNetwork,
            SmithingRecipeSerializer::fromNetwork
    );

    @Override
    public MapCodec<SmithingRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, SmithingRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    public SmithingRecipe fromJson(ResourceLocation id, JsonObject json) {
        return fromJson(id, json, WorkpieceCodec.defaultRegistries());
    }

    public SmithingRecipe fromJson(ResourceLocation id, JsonObject json, @Nullable HolderLookup.Provider registries) {
        DynamicOps<JsonElement> ops = registries != null ? RegistryOps.create(JsonOps.INSTANCE, registries) : JsonOps.INSTANCE;
        SmithingRecipe recipe = CODEC.decoder().parse(ops, json).getOrThrow(JsonParseException::new);
        return recipe.setId(id);
    }

    public static SmithingRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        ResourceLocation family = buf.readResourceLocation();
        int units = buf.readVarInt();
        int auxCount = buf.readVarInt();
        List<AuxiliaryIngredient> aux = new ArrayList<>(auxCount);
        for (int i = 0; i < auxCount; i++) aux.add(AuxiliaryIngredient.read(buf));
        ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
        ResourceLocation forgePattern = buf.readResourceLocation();
        @Nullable ResourceLocation anvilPattern = buf.readBoolean() ? buf.readResourceLocation() : null;
        boolean auto = buf.readBoolean();
        @Nullable ResourceLocation source = buf.readBoolean() ? buf.readResourceLocation() : null;
        SmithingRecipe recipe = new SmithingRecipe(id, family, units, aux, result, forgePattern, anvilPattern, auto, source);
        recipe.keepBaseData(buf.readBoolean()).recoverableUnits(buf.readVarInt()).addedContentUnits(buf.readVarInt());
        recipe.processProfile(buf.readBoolean() ? buf.readResourceLocation() : null);

        Component familyName = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        int slots = buf.readVarInt();
        List<List<ItemStack>> display = new ArrayList<>(slots);
        for (int i = 0; i < slots; i++) {
            int n = buf.readVarInt();
            List<ItemStack> alternatives = new ArrayList<>(n);
            for (int j = 0; j < n; j++) alternatives.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            display.add(List.copyOf(alternatives));
        }
        ResourceLocation resolved = buf.readResourceLocation();
        recipe.setDisplay(familyName, List.copyOf(display), resolved);
        return recipe;
    }

    public static void toNetwork(RegistryFriendlyByteBuf buf, SmithingRecipe recipe) {
        buf.writeResourceLocation(recipe.getId());
        buf.writeResourceLocation(recipe.family());
        buf.writeVarInt(recipe.metalUnits());
        buf.writeVarInt(recipe.auxiliary().size());
        recipe.auxiliary().forEach(a -> a.write(buf));
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recipe.result());
        buf.writeResourceLocation(recipe.forgePattern());
        buf.writeBoolean(recipe.explicitAnvilPattern() != null);
        if (recipe.explicitAnvilPattern() != null) buf.writeResourceLocation(recipe.explicitAnvilPattern());
        buf.writeBoolean(recipe.isAuto());
        buf.writeBoolean(recipe.sourceRecipe() != null);
        if (recipe.sourceRecipe() != null) buf.writeResourceLocation(recipe.sourceRecipe());
        buf.writeBoolean(recipe.keepsBaseData());
        buf.writeVarInt(recipe.recoverableUnits());
        buf.writeVarInt(recipe.addedContentUnits());
        buf.writeBoolean(recipe.processProfile() != null);
        if (recipe.processProfile() != null) buf.writeResourceLocation(recipe.processProfile());

        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, recipe.familyName());
        buf.writeVarInt(recipe.metalDisplay().size());
        for (List<ItemStack> alternatives : recipe.metalDisplay()) {
            buf.writeVarInt(alternatives.size());
            alternatives.forEach(s -> ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s));
        }
        buf.writeResourceLocation(recipe.anvilPattern());
    }
}
