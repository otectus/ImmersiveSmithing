package com.otectus.immersivesmithing.registry;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.compat.ModVersionCondition;
import com.otectus.immersivesmithing.compat.SpartanTypeEnabledCondition;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModConditionSerializers {
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<ModVersionCondition>> MOD_VERSION =
            CONDITIONS.register("mod_version", () -> ModVersionCondition.CODEC);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<SpartanTypeEnabledCondition>> SPARTAN_TYPE_ENABLED =
            CONDITIONS.register("spartan_type_enabled", () -> SpartanTypeEnabledCondition.CODEC);

    private ModConditionSerializers() {}
}
