package com.otectus.immersivesmithing.recipe;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Checks and removes auxiliary ingredients from a player's main inventory and offhand. */
public final class AuxInventory {
    public static boolean hasAll(Player player, List<AuxiliaryIngredient> auxiliary, int protectedSlot) {
        return AuxAllocation.planInventory(player, auxiliary, protectedSlot).isPresent();
    }

    public static Optional<AuxiliaryIngredient> firstMissing(Player player, List<AuxiliaryIngredient> auxiliary, int protectedSlot) {
        return AuxAllocation.firstMissing(player, auxiliary, protectedSlot);
    }

    /** Removes the ingredients and returns them, or returns null (removing nothing) if any is missing. */
    @Nullable
    public static List<ItemStack> take(Player player, List<AuxiliaryIngredient> auxiliary, int protectedSlot) {
        List<AuxAllocation.SlotView> slots = AuxAllocation.inventorySlots(player, protectedSlot);
        AuxAllocation.Plan plan = AuxAllocation.solve(slots, auxiliary, false).orElse(null);
        if (plan == null) return null;
        List<ItemStack> taken = buildStacks(slots, auxiliary, plan);
        Inventory inv = player.getInventory();
        int[] totalPerSlot = plan.totalTakenPerSlot();
        for (int i = 0; i < totalPerSlot.length; i++) {
            int count = totalPerSlot[i];
            if (count > 0) {
                inv.removeItem(slots.get(i).inventorySlot(), count);
            }
        }
        inv.setChanged();
        return taken;
    }

    /** Server preview made from the same inventory plan as reservation; the returned stacks are copies. */
    public static Optional<List<ItemStack>> preview(Player player, List<AuxiliaryIngredient> auxiliary, int protectedSlot) {
        List<AuxAllocation.SlotView> slots = AuxAllocation.inventorySlots(player, protectedSlot);
        return AuxAllocation.solve(slots, auxiliary, false)
                .map(plan -> List.copyOf(buildStacks(slots, auxiliary, plan)));
    }

    private static List<ItemStack> buildStacks(List<AuxAllocation.SlotView> slots, List<AuxiliaryIngredient> auxiliary,
                                               AuxAllocation.Plan plan) {
        List<ItemStack> out = new ArrayList<>();
        for (int r = 0; r < auxiliary.size(); r++) {
            AuxiliaryIngredient role = auxiliary.get(r);
            for (AuxAllocation.Assignment a : plan.forRole(r)) {
                ItemStack source = slots.get(a.slotIndex()).stack();
                if (role.consumesEquipment()) {
                    for (int k = 0; k < a.count(); k++) {
                        out.add(source.copyWithCount(1));
                    }
                } else {
                    out.add(source.copyWithCount(a.count()));
                }
            }
        }
        return out;
    }

    private AuxInventory() {}
}
