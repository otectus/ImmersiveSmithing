package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.material.MaterialUnits;
import com.otectus.immersivesmithing.recipe.AuxiliaryIngredient;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.client.book.BookContentsBuilder;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookPage;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Keeps third-party Patchouli recipe pages (such as Botania's Lexica Botanica and Iron's Botany's Chronicle)
 * intact when Immersive Smithing suppresses a crafting or smithing-table recipe in favour of a Smith's Forge route.
 */
public final class PatchouliReplacedRecipes {
    private static final int CARD_HEIGHT = 54;
    private static final Map<Object, List<SmithingRecipe>> REPLACED_BY_PAGE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private PatchouliReplacedRecipes() {}

    public static void clearPage(Object page) {
        REPLACED_BY_PAGE.remove(page);
    }

    public static boolean onMissingRecipe(
            Object page,
            @Nullable Level level,
            BookContentsBuilder builder,
            BookEntry entry,
            int pageNum,
            @Nullable ResourceLocation recipeId,
            boolean linkRecipe) {
        if (level == null || recipeId == null) {
            return false;
        }
        SmithingRecipe match = findReplacement(level, recipeId);
        if (match == null) {
            return false;
        }
        ItemStack output = match.getResultItem(level.registryAccess());
        if (linkRecipe && !output.isEmpty()) {
            entry.addRelevantStack(builder, output, pageNum);
        }
        REPLACED_BY_PAGE.computeIfAbsent(page, k -> new ArrayList<>(2)).add(match);
        return true;
    }

    @Nullable
    private static SmithingRecipe findReplacement(Level level, ResourceLocation recipeId) {
        List<RecipeHolder<SmithingRecipe>> all = level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.SMITHING.get());
        for (RecipeHolder<SmithingRecipe> holder : all) {
            SmithingRecipe recipe = holder.value();
            if (recipeId.equals(recipe.sourceRecipe())) {
                return recipe;
            }
        }
        if (BuiltInRegistries.ITEM.containsKey(recipeId)) {
            Item item = BuiltInRegistries.ITEM.get(recipeId);
            for (RecipeHolder<SmithingRecipe> holder : all) {
                SmithingRecipe recipe = holder.value();
                if (recipe.resultItem() == item) {
                    return recipe;
                }
            }
        }
        return null;
    }

    public static void renderReplacedSlots(
            BookPage page,
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            @Nullable Object nativeRecipe1,
            @Nullable Object nativeRecipe2,
            int x,
            int y,
            int nativeSlotHeight) {
        List<SmithingRecipe> replaced = REPLACED_BY_PAGE.get(page);
        if (replaced == null || replaced.isEmpty()) {
            return;
        }
        GuiBookEntry parent = page.parent;
        Font font = page.fontRenderer != null ? page.fontRenderer : Minecraft.getInstance().font;
        if (parent == null || font == null) {
            return;
        }
        int drawY = y;
        if (nativeRecipe1 != null) {
            drawY += nativeSlotHeight;
        }
        if (nativeRecipe2 != null) {
            return;
        }
        int maxCards = nativeRecipe1 != null ? 1 : Math.min(2, replaced.size());
        for (int i = 0; i < maxCards; i++) {
            drawCard(parent, font, graphics, replaced.get(i), x, drawY, mouseX, mouseY);
            drawY += CARD_HEIGHT + 4;
        }
    }

    private static void drawCard(
            GuiBookEntry parent,
            Font font,
            GuiGraphics graphics,
            SmithingRecipe recipe,
            int x,
            int y,
            int mouseX,
            int mouseY) {
        ItemStack result = recipe.result();
        int border = 0x33000000 | (parent.getHeaderColor() & 0x00FFFFFF);
        graphics.fill(x - 2, y - 2, x + 100, y + CARD_HEIGHT - 4, 0x14000000);
        graphics.fill(x - 2, y - 2, x + 100, y - 1, border);
        graphics.fill(x - 2, y + CARD_HEIGHT - 5, x + 100, y + CARD_HEIGHT - 4, border);

        parent.renderItemStack(graphics, x + 2, y + 2, mouseX, mouseY, result);
        Component title = result.getHoverName();
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 76), x + 22, y + 3, parent.getHeaderColor(), false);

        Component metalLine = Component.translatable(
                "book.immersive_smithing.patchouli.forged_with",
                MaterialUnits.describe(recipe.metalUnits()),
                recipe.familyName());
        graphics.drawString(font, font.plainSubstrByWidth(metalLine.getString(), 76), x + 22, y + 13, parent.getTextColor(), false);

        List<AuxiliaryIngredient> aux = recipe.auxiliary();
        if (aux.isEmpty()) {
            Component stationLine = Component.translatable("book.immersive_smithing.patchouli.forged_at_stations");
            graphics.drawString(font, font.plainSubstrByWidth(stationLine.getString(), 96), x + 2, y + 29, parent.getTextColor(), false);
        } else {
            int ix = x + 2;
            for (AuxiliaryIngredient entry : aux) {
                if (ix + 18 > x + 98) {
                    break;
                }
                parent.renderIngredient(graphics, ix, y + 24, mouseX, mouseY, entry.ingredient());
                if (entry.count() > 1) {
                    graphics.drawString(font, String.valueOf(entry.count()), ix + 11, y + 33, 0xFFFFFFFF, true);
                }
                ix += 18;
            }
        }
    }

    public static int adjustTextHeight(
            BookPage page,
            @Nullable Object nativeRecipe1,
            @Nullable Object nativeRecipe2,
            int y,
            int nativeSlotHeight,
            int originalHeight) {
        List<SmithingRecipe> replaced = REPLACED_BY_PAGE.get(page);
        if (replaced == null || replaced.isEmpty() || nativeRecipe2 != null) {
            return originalHeight;
        }
        if (nativeRecipe1 != null) {
            return Math.max(originalHeight, y + nativeSlotHeight + CARD_HEIGHT + 2);
        }
        int cards = Math.min(2, replaced.size());
        return Math.max(originalHeight, y + cards * (CARD_HEIGHT + 4) - 4);
    }
}
