package com.otectus.immersivesmithing.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Safe condition codec for Spartan Weaponry recipe gates so recipe files parse cleanly even when Spartan Weaponry
 * is absent in NeoForge 1.21.1 (where all conditions in {@code neoforge:conditions} are decoded eagerly).
 */
public record SpartanTypeEnabledCondition(List<String> disabled) implements ICondition {
    private static final List<String> CANDIDATE_CLASSES = List.of(
            "org.xiyu.spartanweaponryunofficial.api.crafting.condition.TypeDisabledCondition",
            "org.xiyu.spartanweaponryunofficial.crafting.condition.TypeDisabledCondition",
            "com.oblivioussp.spartanweaponry.api.crafting.condition.TypeDisabledCondition",
            "com.oblivioussp.spartanweaponry.crafting.condition.TypeDisabledCondition"
    );
    private static final AtomicBoolean WARN_LOGGED = new AtomicBoolean(false);

    public static final MapCodec<SpartanTypeEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.listOf().fieldOf("disabled").forGetter(SpartanTypeEnabledCondition::disabled)
    ).apply(inst, SpartanTypeEnabledCondition::new));

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(IContext context) {
        ModList mods = ModList.get();
        if (mods == null || (!mods.isLoaded("spartanweaponry") && !mods.isLoaded("spartan_weaponry_unofficial"))) {
            return false;
        }
        for (String name : CANDIDATE_CLASSES) {
            try {
                Class<?> cls = Class.forName(name);
                Boolean evaluated = evaluateWithClass(cls, disabled, context);
                if (evaluated != null) return evaluated;
            } catch (ClassNotFoundException ignored) {
            } catch (Throwable t) {
                logOnce("Failed checking Spartan type condition via " + name + ": " + t);
            }
        }
        logOnce("Spartan Weaponry is loaded, but no compatible TypeDisabledCondition API was found; treating types " + disabled + " as enabled");
        return true;
    }

    /** Evaluates type availability against a {@code TypeDisabledCondition}-like class, or null if unsupported. */
    @Nullable
    public static Boolean evaluateWithClass(Class<?> cls, List<String> disabledTypes, @Nullable IContext context) {
        try {
            Object instance = instantiate(cls, disabledTypes);
            IContext safeContext = context != null ? context : IContext.EMPTY;
            if (instance instanceof ICondition cond) {
                return cond.test(safeContext);
            }
            if (instance != null) {
                try {
                    Method m = cls.getMethod("test", IContext.class);
                    if (m.invoke(instance, safeContext) instanceof Boolean b) return b;
                } catch (NoSuchMethodException ignored) {
                }
                try {
                    Method m = cls.getMethod("test");
                    if (m.invoke(instance) instanceof Boolean b) return b;
                } catch (NoSuchMethodException ignored) {
                }
            }
            for (String fieldName : List.of("disabledRecipeTypes", "DISABLED_RECIPE_TYPES")) {
                try {
                    Field f = cls.getField(fieldName);
                    if (f.get(null) instanceof Collection<?> disabledSet) {
                        for (String type : disabledTypes) {
                            if (disabledSet.contains(type)) return false;
                        }
                        return true;
                    }
                } catch (NoSuchFieldException ignored) {
                }
            }
        } catch (Throwable t) {
            logOnce("Unable to evaluate Spartan TypeDisabledCondition " + cls.getName() + ": " + t);
        }
        return null;
    }

    @Nullable
    private static Object instantiate(Class<?> cls, List<String> disabledTypes) {
        try {
            Constructor<?> c = cls.getConstructor(List.class);
            return c.newInstance(disabledTypes);
        } catch (Throwable ignored) {
        }
        try {
            Constructor<?> c = cls.getConstructor(String[].class);
            return c.newInstance((Object) disabledTypes.toArray(String[]::new));
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void logOnce(String msg) {
        if (WARN_LOGGED.compareAndSet(false, true)) {
            ImmersiveSmithing.LOGGER.warn(msg);
        }
    }
}
