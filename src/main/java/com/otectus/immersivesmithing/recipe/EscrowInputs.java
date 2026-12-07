package com.otectus.immersivesmithing.recipe;

import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Rebinds persisted, complete escrow stacks to their recipe roles without consulting or mutating player inventory. */
public record EscrowInputs(List<ItemStack> bases) {
    public static Optional<EscrowInputs> bind(SmithingRecipe recipe, List<ItemStack> escrow) {
        List<AuxiliaryIngredient> roles = recipe.auxiliary();
        AuxAllocation.Plan plan = AuxAllocation.bindEscrow(escrow, roles).orElse(null);
        if (plan == null) return Optional.empty();
        List<ItemStack> bases = new ArrayList<>();
        for (AuxAllocation.Assignment a : plan.assignments()) {
            AuxiliaryIngredient role = roles.get(a.roleIndex());
            if (role.consumesEquipment()) {
                ItemStack stack = escrow.get(a.slotIndex());
                if (a.count() != 1 || stack.getCount() != 1) return Optional.empty();
                bases.add(stack.copy());
            }
        }
        if (recipe.keepsBaseData() && bases.size() > 1) return Optional.empty();
        return Optional.of(new EscrowInputs(List.copyOf(bases)));
    }
}
