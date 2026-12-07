package com.otectus.immersivesmithing.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.List;

/**
 * Safe condition codec for Spartan Weaponry recipe gates so recipe files parse cleanly even when Spartan Weaponry
 * is absent in NeoForge 1.21.1 (where all conditions in {@code neoforge:conditions} are decoded eagerly).
 */
public record SpartanTypeEnabledCondition(List<String> disabled) implements ICondition {
    public static final MapCodec<SpartanTypeEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.listOf().fieldOf("disabled").forGetter(SpartanTypeEnabledCondition::disabled)
    ).apply(inst, SpartanTypeEnabledCondition::new));

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(IContext context) {
        if (!ModList.get().isLoaded("spartanweaponry") && !ModList.get().isLoaded("spartan_weaponry_unofficial")) {
            return false;
        }
        try {
            // Defer to Spartan's TypeDisabledCondition if present in the loaded version; otherwise treat as enabled.
            Class<?> cls = Class.forName("org.xiyu.spartanweaponryunofficial.api.crafting.condition.TypeDisabledCondition");
            Object inst = cls.getConstructor(List.class).newInstance(disabled);
            if (inst instanceof ICondition cond) {
                return cond.test(context);
            }
        } catch (Throwable ignored) {
        }
        return true;
    }
}
