package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.material.MaterialUnits;
import com.otectus.immersivesmithing.recipe.AuxiliaryIngredient;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import com.otectus.immersivesmithing.work.ProcessProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * A live smithing recipe card: what the server's current recipes say it takes to forge an item: the metal (units and
 * family), the exact components (alternatives cycle), equipment the work consumes, the process it is shaped by, and the
 * route it replaces. It reads the same recipes the pattern book offers (the client's synced recipe manager, the same
 * generation), and resolves the process the way the forge does. It shows facts, never permission: whether a smith may
 * forge it is decided in the pattern book. Page JSON: {@code "item": "minecraft:iron_sword"}, optionally
 * {@code "recipe": "<id>"} for one route.
 */
public class RecipeCard extends GuideCard {
    String item;
    @Nullable
    String recipe;

    private static RecipeManager indexed;
    private static int indexedSize = -1;
    private static Map<Item, List<SmithingRecipe>> byResult = Map.of();

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        item = variable(lookup, item);
        recipe = variable(lookup, recipe);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        ResourceLocation itemId = ResourceLocation.tryParse(item == null ? "" : item);
        Item target = itemId == null ? null : BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
        int top = y;
        if (target == null) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.recipe.unknown_item", String.valueOf(item)), x, top, PAGE_WIDTH,
                    context.getTextColor());
            return;
        }
        ItemStack shown = new ItemStack(target);
        context.renderItemStack(graphics, x, top, mouseX, mouseY, shown);
        text(graphics, context, shown.getHoverName(), x + 20, top + 4, PAGE_WIDTH - 20, context.getHeaderColor());
        top += 20;
        List<SmithingRecipe> routes = routes(target);
        if (routes.isEmpty()) {
            Component why = Minecraft.getInstance().level == null ? Component.translatable("book.immersive_smithing.card.loading")
                    : Component.translatable("book.immersive_smithing.card.recipe.none");
            text(graphics, context, why, x, top, PAGE_WIDTH, context.getTextColor());
            return;
        }
        // Several routes (a pack's alternatives): show them in turn, a few seconds each.
        SmithingRecipe shownRecipe = routes.get((context.getTicksInBook() / 60) % routes.size());
        int color = context.getTextColor();
        top = text(graphics, context, Component.translatable("book.immersive_smithing.card.recipe.metal", MaterialUnits.describe(shownRecipe.metalUnits()),
                shownRecipe.familyName()), x, top, PAGE_WIDTH, color) + 2;
        List<AuxiliaryIngredient> fitted = new ArrayList<>(), consumed = new ArrayList<>();
        for (AuxiliaryIngredient aux : shownRecipe.auxiliary()) (aux.consumesEquipment() ? consumed : fitted).add(aux);
        top = ingredients(graphics, context, "book.immersive_smithing.card.recipe.components", fitted, top, mouseX, mouseY);
        top = ingredients(graphics, context, "book.immersive_smithing.card.recipe.consumes", consumed, top, mouseX, mouseY);
        ProcessProfile profile = KnowledgeView.resolve(shownRecipe);
        Component process = profile != null ? ProcessCard.profileName(profile.id())
                : Component.translatable("book.immersive_smithing.card.loading");
        top = text(graphics, context, Component.translatable("book.immersive_smithing.card.recipe.process", process), x, top, PAGE_WIDTH, color) + 2;
        if (shownRecipe.sourceRecipe() != null) {
            top = text(graphics, context, Component.translatable(shownRecipe.isAuto() ? "book.immersive_smithing.card.recipe.auto"
                            : "book.immersive_smithing.card.recipe.replaces", shownRecipe.sourceRecipe().toString())
                    .withStyle(ChatFormatting.DARK_GRAY), x, top, PAGE_WIDTH, color);
        }
        if (routes.size() > 1) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.recipe.routes", routes.size()).withStyle(ChatFormatting.DARK_GRAY),
                    x, top, PAGE_WIDTH, color);
        }
    }

    private int ingredients(GuiGraphics graphics, IComponentRenderContext context, String key, List<AuxiliaryIngredient> list, int top,
                            int mouseX, int mouseY) {
        if (list.isEmpty()) return top;
        top = text(graphics, context, Component.translatable(key), x, top, PAGE_WIDTH, context.getTextColor());
        int left = x;
        for (AuxiliaryIngredient aux : list) {
            if (left + 18 > x + PAGE_WIDTH) {
                left = x;
                top += 18;
            }
            Ingredient ingredient = aux.ingredient();
            context.renderIngredient(graphics, left, top, mouseX, mouseY, ingredient);
            if (aux.count() > 1) graphics.drawString(font(), String.valueOf(aux.count()), left + 11, top + 9, 0xFFFFFFFF, true);
            left += 18;
        }
        return top + 19;
    }

    /** The server's current smithing routes to an item (or the named one), from an index rebuilt when the recipes change. */
    static List<SmithingRecipe> routes(Item target, @Nullable String recipeId) {
        List<SmithingRecipe> all = index().getOrDefault(target, List.of());
        if (recipeId == null || recipeId.isEmpty()) return all;
        return all.stream().filter(r -> r.getId().toString().equals(recipeId)).toList();
    }

    private List<SmithingRecipe> routes(Item target) {
        return routes(target, recipe);
    }

    private static synchronized Map<Item, List<SmithingRecipe>> index() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return Map.of();
        RecipeManager manager = mc.level.getRecipeManager();
        List<SmithingRecipe> recipes = manager.getAllRecipesFor(ModRecipeTypes.SMITHING.get()).stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).toList();
        if (manager != indexed || recipes.size() != indexedSize) {
            Map<Item, List<SmithingRecipe>> next = new HashMap<>();
            for (SmithingRecipe r : recipes) next.computeIfAbsent(r.resultItem(), k -> new ArrayList<>()).add(r);
            byResult = next;
            indexed = manager;
            indexedSize = recipes.size();
        }
        return byResult;
    }

    @Override
    protected String describe() {
        return item;
    }
}
