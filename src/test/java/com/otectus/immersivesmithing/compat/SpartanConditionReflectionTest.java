package com.otectus.immersivesmithing.compat;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpartanConditionReflectionTest {

    public static final class ListCtorICondition implements ICondition {
        private static final Set<String> DISABLED = Set.of("pike", "lance");
        private final List<String> types;

        public ListCtorICondition(List<String> types) {
            this.types = types;
        }

        @Override
        public boolean test(IContext context) {
            return types.stream().noneMatch(DISABLED::contains);
        }

        @Override
        public com.mojang.serialization.MapCodec<? extends ICondition> codec() {
            throw new UnsupportedOperationException();
        }
    }

    public static final class ArrayCtorICondition implements ICondition {
        private static final Set<String> DISABLED = Set.of("scythe");
        private final String[] types;

        public ArrayCtorICondition(String... types) {
            this.types = types;
        }

        @Override
        public boolean test(IContext context) {
            for (String type : types) {
                if (DISABLED.contains(type)) return false;
            }
            return true;
        }

        @Override
        public com.mojang.serialization.MapCodec<? extends ICondition> codec() {
            throw new UnsupportedOperationException();
        }
    }

    public static final class LegacyZeroArgMethodCondition {
        private final List<String> types;

        public LegacyZeroArgMethodCondition(List<String> types) {
            this.types = types;
        }

        public boolean test() {
            return !types.contains("tomahawk");
        }
    }

    public static final class StaticFieldFallbackCondition {
        public static Set<String> disabledRecipeTypes = Set.of("javelin", "throwing_knife");

        private StaticFieldFallbackCondition() {}
    }

    public static final class UnsupportedClass {
        private UnsupportedClass() {}
    }

    @Test
    void supportsListConstructorICondition() {
        assertEquals(Boolean.TRUE, SpartanTypeEnabledCondition.evaluateWithClass(
                ListCtorICondition.class, List.of("longsword"), ICondition.IContext.EMPTY));
        assertEquals(Boolean.FALSE, SpartanTypeEnabledCondition.evaluateWithClass(
                ListCtorICondition.class, List.of("pike"), ICondition.IContext.EMPTY));
    }

    @Test
    void supportsArrayConstructorICondition() {
        assertEquals(Boolean.TRUE, SpartanTypeEnabledCondition.evaluateWithClass(
                ArrayCtorICondition.class, List.of("rapier"), null));
        assertEquals(Boolean.FALSE, SpartanTypeEnabledCondition.evaluateWithClass(
                ArrayCtorICondition.class, List.of("rapier", "scythe"), null));
    }

    @Test
    void supportsZeroArgTestMethodWithoutICondition() {
        assertEquals(Boolean.TRUE, SpartanTypeEnabledCondition.evaluateWithClass(
                LegacyZeroArgMethodCondition.class, List.of("halberd"), null));
        assertEquals(Boolean.FALSE, SpartanTypeEnabledCondition.evaluateWithClass(
                LegacyZeroArgMethodCondition.class, List.of("tomahawk"), null));
    }

    @Test
    void fallsBackToDisabledRecipeTypesField() {
        assertEquals(Boolean.TRUE, SpartanTypeEnabledCondition.evaluateWithClass(
                StaticFieldFallbackCondition.class, List.of("glaive"), null));
        assertEquals(Boolean.FALSE, SpartanTypeEnabledCondition.evaluateWithClass(
                StaticFieldFallbackCondition.class, List.of("javelin"), null));
    }

    @Test
    void returnsNullForUnsupportedApi() {
        assertNull(SpartanTypeEnabledCondition.evaluateWithClass(
                UnsupportedClass.class, List.of("katana"), null));
    }

    @Test
    void codecRoundTripsDisabledList() {
        SpartanTypeEnabledCondition original = new SpartanTypeEnabledCondition(List.of("longsword", "spear"));
        JsonElement json = SpartanTypeEnabledCondition.CODEC.codec().encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        SpartanTypeEnabledCondition decoded = SpartanTypeEnabledCondition.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(original, decoded);
        assertFalse(decoded.disabled().isEmpty());
        assertTrue(decoded.disabled().contains("longsword"));
    }
}
