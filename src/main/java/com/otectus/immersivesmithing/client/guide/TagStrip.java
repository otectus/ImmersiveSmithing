package com.otectus.immersivesmithing.client.guide;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Ingredient;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.function.UnaryOperator;

/**
 * The items of an item tag as the game has it now (a pack's tags included), cycling in one slot, with a label: the forge's
 * fuels and igniters, for instance. Page JSON: {@code "tag": "immersive_smithing:forge_fuels", "label": "<key>"}.
 */
public class TagStrip extends GuideCard {
    String tag;
    String label;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        tag = variable(lookup, tag);
        label = variable(lookup, label);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        ResourceLocation id = ResourceLocation.tryParse(tag == null ? "" : tag);
        if (id == null) return;
        Ingredient items = Ingredient.of(TagKey.create(Registries.ITEM, id));
        if (items.isEmpty()) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.tag.empty"), x, y, PAGE_WIDTH, context.getTextColor());
            return;
        }
        context.renderIngredient(graphics, x, y, mouseX, mouseY, items);
        if (label != null) text(graphics, context, Component.translatable(label), x + 20, y + 4, PAGE_WIDTH - 20, context.getTextColor());
    }

    @Override
    protected String describe() {
        return tag;
    }
}
