package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.material.MaterialFamily;
import com.otectus.immersivesmithing.material.MaterialUnits;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What the Forge screen offers: every recipe of the forge's family, each with what this smith would be charged and what
 * keeps it from being chosen right now (too little molten metal, a missing component, a progression gate). Recipes that
 * cannot be chosen are shown dimmed with that reason instead of disappearing, so a forge with too little netherite for
 * armour says so. {@link #eligible} is the choosable subset.
 */
public final class ForgeRecipeSelection {

    /** One recipe as offered: the units charged, the units missing (0 when affordable), the first missing component and any gate refusal. */
    public record Offer(SmithingRecipe recipe, int units, int shortfall, @Nullable AuxiliaryIngredient missing, @Nullable Component denial) {
        public boolean selectable() {
            return shortfall == 0 && missing == null && denial == null;
        }

        /** Why it cannot be chosen, for the dimmed row; empty when it can. */
        public Component reason() {
            if (shortfall > 0) return Component.translatable("screen.immersive_smithing.forge.needs_more", MaterialUnits.describe(shortfall));
            if (missing != null) {
                return Component.translatable("screen.immersive_smithing.forge.needs_component", missing.count(), missing.displayStack().getHoverName());
            }
            return denial != null ? denial : Component.empty();
        }
    }

    /**
     * Every recipe of the forge's family, those that can be chosen first, each group by result id. A gate is asked only
     * about recipes the smith can afford and has the components for, as before.
     */
    public static List<Offer> offers(Player player, SmithsForgeBlockEntity forge, int protectedSlot) {
        List<Offer> out = new java.util.ArrayList<>();
        int available = forge.availableUnits();
        for (SmithingRecipe r : SmithingData.current().recipesFor(forge.family())) {
            int units = unitsFor(player, r);
            int shortfall = Math.max(0, units - available);
            AuxiliaryIngredient missing = shortfall > 0 ? null : AuxInventory.firstMissing(player, r.auxiliary(), protectedSlot).orElse(null);
            Component denial = shortfall > 0 || missing != null ? null : denial(player, r).orElse(null);
            out.add(new Offer(r, units, shortfall, missing, denial));
        }
        out.sort(Comparator.comparing((Offer o) -> !o.selectable()).thenComparing(o -> BuiltInRegistries.ITEM.getKey(o.recipe().resultItem()).toString()));
        return out;
    }

    /** The inventory slot holding the tongs, or -1 if that hand does not currently hold tongs. */
    public static int protectedSlot(Player player, @Nullable InteractionHand hand) {
        if (hand == null) return -1;
        if (!(player.getItemInHand(hand).getItem() instanceof com.otectus.immersivesmithing.item.SmithingTongsItem)) return -1;
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
    }

    public static List<SmithingRecipe> eligible(Player player, SmithsForgeBlockEntity forge, int protectedSlot) {
        int available = forge.availableUnits();
        return SmithingData.current().recipesFor(forge.family()).stream()
                .filter(r -> unitsFor(player, r) <= available)
                .filter(r -> AuxInventory.hasAll(player, r.auxiliary(), protectedSlot))
                .filter(r -> denial(player, r).isEmpty())
                .sorted(Comparator.comparing(r -> BuiltInRegistries.ITEM.getKey(r.resultItem()).toString()))
                .toList();
    }

    /** What the forge will charge this smith: the recipe's units through the registered cost modifiers. */
    public static int unitsFor(Player player, SmithingRecipe recipe) {
        return player instanceof ServerPlayer smith ? ImmersiveSmithingAPI.metalUnits(smith, recipe) : recipe.metalUnits();
    }

    /** The first registered gate's reason to refuse this recipe, if any. Only the server can ask. */
    public static Optional<Component> denial(Player player, SmithingRecipe recipe) {
        return player instanceof ServerPlayer smith ? ImmersiveSmithingAPI.recipeDenial(smith, recipe) : Optional.empty();
    }

    /** A short reason why no recipe can be offered. */
    public static Component whyNone(Player player, SmithsForgeBlockEntity forge, int protectedSlot) {
        Component family = forge.familyData().map(MaterialFamily::displayName).orElse(Component.literal("?"));
        List<SmithingRecipe> all = SmithingData.current().recipesFor(forge.family());
        if (all.isEmpty()) {
            return Component.translatable("message.immersive_smithing.material_unsupported", family);
        }
        int available = forge.availableUnits();
        int cheapest = all.stream().mapToInt(r -> unitsFor(player, r)).min().orElse(0);
        if (cheapest > available) {
            return Component.translatable("message.immersive_smithing.not_enough_metal", family,
                    MaterialUnits.describe(available), MaterialUnits.describe(cheapest));
        }
        Component denied = null;
        for (SmithingRecipe r : all) {
            if (unitsFor(player, r) > available) continue;
            Optional<AuxiliaryIngredient> missing = AuxInventory.firstMissing(player, r.auxiliary(), protectedSlot);
            if (missing.isPresent()) {
                return Component.translatable("message.immersive_smithing.missing_auxiliary", missing.get().count(),
                        missing.get().displayStack().getHoverName(), r.result().getHoverName());
            }
            // Affordable and in hand, so the only thing keeping it off the list is a gate: say so, with its reason.
            if (denied == null) denied = denial(player, r).orElse(null);
        }
        if (denied != null) return denied;
        return Component.translatable("message.immersive_smithing.no_recipes");
    }

    private ForgeRecipeSelection() {}
}
