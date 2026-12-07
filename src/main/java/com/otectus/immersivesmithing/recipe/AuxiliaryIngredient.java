package com.otectus.immersivesmithing.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * A non-metal ingredient (sticks, leather, gems...) consumed from the smith's inventory when forging starts.
 * With {@code consumesEquipment} the ingredient is a finished piece of equipment that the recipe reworks (a
 * netherite helmet upgraded with a boss metal): it is matched by item regardless of damage or quality, escrowed
 * like any other auxiliary, and replaced by the new piece with the quality of the new forging.
 */
public record AuxiliaryIngredient(Ingredient ingredient, int count, boolean consumesEquipment) {

    public static final Codec<AuxiliaryIngredient> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(AuxiliaryIngredient::ingredient),
            Codec.INT.validate(c -> c > 0 ? DataResult.success(c) : DataResult.error(() -> "Auxiliary count must be positive"))
                    .optionalFieldOf("count", 1).forGetter(AuxiliaryIngredient::count),
            Codec.BOOL.optionalFieldOf("consume_equipment", false).forGetter(AuxiliaryIngredient::consumesEquipment)
    ).apply(inst, AuxiliaryIngredient::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AuxiliaryIngredient> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, AuxiliaryIngredient::ingredient,
            ByteBufCodecs.VAR_INT, AuxiliaryIngredient::count,
            ByteBufCodecs.BOOL, AuxiliaryIngredient::consumesEquipment,
            AuxiliaryIngredient::new
    );

    public AuxiliaryIngredient(Ingredient ingredient, int count) {
        this(ingredient, count, false);
    }

    public static AuxiliaryIngredient fromJson(JsonObject json) {
        return CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(JsonParseException::new);
    }

    public void write(RegistryFriendlyByteBuf buf) {
        STREAM_CODEC.encode(buf, this);
    }

    public static AuxiliaryIngredient read(RegistryFriendlyByteBuf buf) {
        return STREAM_CODEC.decode(buf);
    }

    /** A representative stack for display, with this ingredient's count. */
    public ItemStack displayStack() {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) return ItemStack.EMPTY;
        return items[0].copyWithCount(count);
    }
}
