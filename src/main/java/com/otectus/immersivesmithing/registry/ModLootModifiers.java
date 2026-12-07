package com.otectus.immersivesmithing.registry;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.loot.ForgedLootModifier;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<ForgedLootModifier>> FORGED_LOOT =
            LOOT_MODIFIERS.register("forged_loot", () -> ForgedLootModifier.CODEC);

    private ModLootModifiers() {}
}
