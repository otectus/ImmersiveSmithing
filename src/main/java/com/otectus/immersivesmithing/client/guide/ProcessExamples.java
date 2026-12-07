package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import com.otectus.immersivesmithing.work.ProcessProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The end of a process and where it is used: the components fitted after the quench and the quench itself, then "made
 * this way on this server": the items whose smithing recipe resolves to this process, as the forge would resolve them (a
 * recipe's own process, its pattern's, its classification's), cycling in one slot, with how many there are. A process no
 * recipe uses says so. Recomputed only when the recipes or the server's reference change. Page JSON:
 * {@code "profile": "immersive_smithing:pick_head"}, or {@code "selected"} for the {@link ProcessBrowser}'s choice.
 */
public class ProcessExamples extends GuideCard {
    String profile;

    private transient RecipeManager cachedManager;
    private transient int cachedGeneration = Integer.MIN_VALUE;
    private transient int cachedSize = -1;
    private transient List<ItemStack> items = List.of();

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        profile = variable(lookup, profile);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        ResourceLocation id = ProcessCard.target(profile);
        int color = context.getTextColor();
        Minecraft mc = Minecraft.getInstance();
        int top = y;
        // The process's end: what is fitted after the quench, and the quench itself.
        BundledReference.Resolved resolved = BundledReference.resolveProfile(id);
        ProcessProfile p = resolved.profile();
        if (p != null) {
            top = header(graphics, context, Component.translatable("book.immersive_smithing.card.process.finish"), x, top);
            top = provenance(this, graphics, context, resolved.example(), top) + 2;
            if (!p.sockets().isEmpty()) {
                MutableComponent fittings = Component.empty();
                for (int i = 0; i < p.sockets().size(); i++) {
                    if (i > 0) fittings.append(", ");
                    String socket = p.sockets().get(i);
                    fittings.append(Component.translatableWithFallback("socket.immersive_smithing." + socket, socket));
                }
                top = text(graphics, context, Component.translatable("book.immersive_smithing.card.process.fittings", fittings), x, top, PAGE_WIDTH, color) + 1;
            } else {
                top = text(graphics, context, Component.translatable("book.immersive_smithing.card.process.no_fittings"), x, top, PAGE_WIDTH, color) + 1;
            }
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.process.quench",
                    String.format(Locale.ROOT, "%.1f", p.quenchTicks() / 20.0), Math.round(p.immersionMin() / 10F)), x, top, PAGE_WIDTH, color) + 6;
        }
        if (mc.level == null || !KnowledgeView.available()) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.loading"), x, top, PAGE_WIDTH, color);
            return;
        }
        refresh(mc.level.getRecipeManager(), id);
        top = header(graphics, context, Component.translatable("book.immersive_smithing.card.process.examples"), x, top);
        if (items.isEmpty()) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.process.examples_none"), x, top, PAGE_WIDTH, color);
            return;
        }
        context.renderIngredient(graphics, x, top, mouseX, mouseY, Ingredient.of(items.stream()));
        text(graphics, context, Component.translatable("book.immersive_smithing.card.process.examples_count", items.size()), x + 20, top + 4,
                PAGE_WIDTH - 20, color);
    }

    private void refresh(RecipeManager manager, ResourceLocation id) {
        List<SmithingRecipe> recipes = manager.getAllRecipesFor(ModRecipeTypes.SMITHING.get()).stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).toList();
        if (manager == cachedManager && KnowledgeView.generation() == cachedGeneration && recipes.size() == cachedSize) return;
        Set<net.minecraft.world.item.Item> seen = new LinkedHashSet<>();
        List<ItemStack> found = new ArrayList<>();
        for (SmithingRecipe recipe : recipes) {
            ProcessProfile resolved = KnowledgeView.resolve(recipe);
            if (resolved != null && resolved.id().equals(id) && seen.add(recipe.resultItem())) found.add(new ItemStack(recipe.resultItem()));
        }
        items = List.copyOf(found);
        cachedManager = manager;
        cachedGeneration = KnowledgeView.generation();
        cachedSize = recipes.size();
    }

    @Override
    protected String describe() {
        return profile;
    }
}
