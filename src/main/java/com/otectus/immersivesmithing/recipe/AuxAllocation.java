package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.compat.epicknights.LoadedEquipment;
import com.otectus.immersivesmithing.compat.overgeared.OvergearedCompat;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Deterministic maximum-flow assignment between inventory or escrow stacks and recipe auxiliary roles.
 * Ensures recipe offers, missing-ingredient reporting, previews, escrow reservations, result assembly,
 * metal recovery, and socket creation always agree regardless of inventory slot ordering.
 */
public final class AuxAllocation {
    public static final int OFFHAND_SLOT = 40;

    public record SlotView(int slotIndex, int inventorySlot, ItemStack stack, int available) {}

    public record Assignment(int slotIndex, int inventorySlot, int roleIndex, int count) {}

    public record Plan(List<Assignment> assignments, int[] totalTakenPerSlot) {
        public List<Assignment> forRole(int roleIndex) {
            List<Assignment> out = new ArrayList<>();
            for (Assignment a : assignments) {
                if (a.roleIndex() == roleIndex) out.add(a);
            }
            return out;
        }
    }

    public static boolean isEligible(AuxiliaryIngredient role, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (OvergearedCompat.isHeatedOrUnfinishedPart(stack) || LoadedEquipment.hasPayload(stack)) return false;
        return role.ingredient().test(stack);
    }

    public static List<SlotView> inventorySlots(Player player, int protectedSlot) {
        Inventory inv = player.getInventory();
        List<SlotView> out = new ArrayList<>();
        for (int slot = 0; slot < inv.items.size(); slot++) {
            if (slot == protectedSlot) continue;
            ItemStack stack = inv.items.get(slot);
            if (!stack.isEmpty()) {
                out.add(new SlotView(out.size(), slot, stack, stack.getCount()));
            }
        }
        if (protectedSlot != OFFHAND_SLOT) {
            ItemStack offhand = inv.getItem(OFFHAND_SLOT);
            if (!offhand.isEmpty()) {
                out.add(new SlotView(out.size(), OFFHAND_SLOT, offhand, offhand.getCount()));
            }
        }
        return out;
    }

    public static List<SlotView> escrowSlots(List<ItemStack> escrow) {
        List<SlotView> out = new ArrayList<>(escrow.size());
        for (int i = 0; i < escrow.size(); i++) {
            ItemStack stack = escrow.get(i);
            out.add(new SlotView(i, i, stack, stack.isEmpty() ? 0 : stack.getCount()));
        }
        return out;
    }

    public static Optional<Plan> planInventory(Player player, List<AuxiliaryIngredient> roles, int protectedSlot) {
        return solve(inventorySlots(player, protectedSlot), roles, false);
    }

    public static Optional<AuxiliaryIngredient> firstMissing(Player player, List<AuxiliaryIngredient> roles, int protectedSlot) {
        List<SlotView> slots = inventorySlots(player, protectedSlot);
        if (solve(slots, roles, false).isPresent()) return Optional.empty();
        for (int r = 0; r < roles.size(); r++) {
            if (solve(slots, roles.subList(0, r + 1), false).isEmpty()) {
                return Optional.of(roles.get(r));
            }
        }
        return Optional.empty();
    }

    public static Optional<Plan> bindEscrow(List<ItemStack> escrow, List<AuxiliaryIngredient> roles) {
        return solve(escrowSlots(escrow), roles, true);
    }

    public static Optional<Plan> solve(List<SlotView> slots, List<AuxiliaryIngredient> roles, boolean requireExactTotal) {
        long totalRequiredLong = 0L;
        for (AuxiliaryIngredient role : roles) {
            if (role.count() < 0) return Optional.empty();
            totalRequiredLong += role.count();
        }
        if (totalRequiredLong > Integer.MAX_VALUE) return Optional.empty();
        int totalRequired = (int) totalRequiredLong;

        long totalAvailableLong = 0L;
        for (SlotView slot : slots) {
            if (slot.available() < 0) return Optional.empty();
            totalAvailableLong += slot.available();
        }
        if (requireExactTotal) {
            if (totalAvailableLong != totalRequiredLong) return Optional.empty();
        } else if (totalAvailableLong < totalRequiredLong) {
            return Optional.empty();
        }
        if (totalRequired == 0) {
            return Optional.of(new Plan(List.of(), new int[slots.size()]));
        }

        int s = slots.size();
        int r = roles.size();
        int source = 0;
        int sink = 1 + s + r;
        int n = sink + 1;

        @SuppressWarnings("unchecked")
        List<Edge>[] graph = new List[n];
        for (int i = 0; i < n; i++) graph[i] = new ArrayList<>();

        for (int i = 0; i < s; i++) {
            int avail = slots.get(i).available();
            if (avail > 0) addEdge(graph, source, 1 + i, avail);
        }

        int[][] slotRoleEdge = new int[s][r];
        for (int i = 0; i < s; i++) {
            Arrays.fill(slotRoleEdge[i], -1);
            SlotView slot = slots.get(i);
            if (slot.available() <= 0) continue;
            for (int j = 0; j < r; j++) {
                AuxiliaryIngredient role = roles.get(j);
                if (role.count() > 0 && isEligible(role, slot.stack())) {
                    int cap = Math.min(slot.available(), role.count());
                    slotRoleEdge[i][j] = addEdge(graph, 1 + i, 1 + s + j, cap);
                }
            }
        }

        for (int j = 0; j < r; j++) {
            int need = roles.get(j).count();
            if (need > 0) addEdge(graph, 1 + s + j, sink, need);
        }

        int flow = maxFlow(graph, source, sink, totalRequired);
        if (flow != totalRequired) return Optional.empty();

        List<Assignment> assignments = new ArrayList<>();
        int[] taken = new int[s];
        for (int j = 0; j < r; j++) {
            int roleNode = 1 + s + j;
            for (int i = 0; i < s; i++) {
                int edgeIdx = slotRoleEdge[i][j];
                if (edgeIdx < 0) continue;
                Edge e = graph[1 + i].get(edgeIdx);
                int sent = graph[roleNode].get(e.rev).cap;
                if (sent > 0) {
                    assignments.add(new Assignment(i, slots.get(i).inventorySlot(), j, sent));
                    taken[i] += sent;
                }
            }
        }
        return Optional.of(new Plan(List.copyOf(assignments), taken));
    }

    private static final class Edge {
        final int to;
        final int rev;
        int cap;

        Edge(int to, int rev, int cap) {
            this.to = to;
            this.rev = rev;
            this.cap = cap;
        }
    }

    private static int addEdge(List<Edge>[] graph, int from, int to, int cap) {
        int fwdIdx = graph[from].size();
        int revIdx = graph[to].size();
        graph[from].add(new Edge(to, revIdx, cap));
        graph[to].add(new Edge(from, fwdIdx, 0));
        return fwdIdx;
    }

    private static int maxFlow(List<Edge>[] graph, int source, int sink, int limit) {
        int n = graph.length;
        int[] parentNode = new int[n];
        int[] parentEdge = new int[n];
        int totalFlow = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        while (totalFlow < limit) {
            Arrays.fill(parentNode, -1);
            parentNode[source] = source;
            queue.clear();
            queue.add(source);
            while (!queue.isEmpty() && parentNode[sink] == -1) {
                int u = queue.poll();
                List<Edge> edges = graph[u];
                for (int i = 0; i < edges.size(); i++) {
                    Edge e = edges.get(i);
                    if (parentNode[e.to] == -1 && e.cap > 0) {
                        parentNode[e.to] = u;
                        parentEdge[e.to] = i;
                        queue.add(e.to);
                        if (e.to == sink) break;
                    }
                }
            }
            if (parentNode[sink] == -1) break;
            int push = limit - totalFlow;
            for (int v = sink; v != source; v = parentNode[v]) {
                Edge e = graph[parentNode[v]].get(parentEdge[v]);
                push = Math.min(push, e.cap);
            }
            for (int v = sink; v != source; v = parentNode[v]) {
                int u = parentNode[v];
                Edge e = graph[u].get(parentEdge[v]);
                e.cap -= push;
                graph[v].get(e.rev).cap += push;
            }
            totalFlow += push;
        }
        return totalFlow;
    }

    private AuxAllocation() {}
}
