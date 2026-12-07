package com.otectus.immersivesmithing.compat.spartanweaponry;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Spartan Weaponry types. Resolved reflectively so the bridge compiles and loads safely without a Spartan Weaponry
 * compile/runtime dependency on Minecraft 1.21.1.
 */
public final class SpartanCompat {
    public static final String MOD_ID = "spartanweaponry";
    private static final String THROWING_WEAPON_CLASS = "com.oblivioussp.spartanweaponry.entity.projectile.ThrowingWeaponEntity";
    private static final String THROWING_WEAPON_UNOFFICIAL_CLASS = "org.xiyu.spartanweaponryunofficial.entity.projectile.ThrowingWeaponEntity";

    private static final ClassValue<Optional<Method>> GET_WEAPON_ITEM = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                if (THROWING_WEAPON_CLASS.equals(c.getName()) || THROWING_WEAPON_UNOFFICIAL_CLASS.equals(c.getName())) {
                    try {
                        Method m = c.getMethod("getWeaponItem");
                        m.setAccessible(true);
                        return Optional.of(m);
                    } catch (ReflectiveOperationException e) {
                        return Optional.empty();
                    }
                }
            }
            return Optional.empty();
        }
    };

    private SpartanCompat() {}

    /** The weapon a thrown Spartan projectile (javelin, tomahawk, throwing knife, boomerang) carries, or empty. */
    public static ItemStack thrownWeapon(Entity entity) {
        if (entity == null) return ItemStack.EMPTY;
        Optional<Method> getter = GET_WEAPON_ITEM.get(entity.getClass());
        if (getter.isEmpty()) return ItemStack.EMPTY;
        try {
            return getter.get().invoke(entity) instanceof ItemStack stack ? stack : ItemStack.EMPTY;
        } catch (ReflectiveOperationException e) {
            return ItemStack.EMPTY;
        }
    }
}
