package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.client.work.HeatColors;
import com.otectus.immersivesmithing.network.packet.KnowledgePacket;
import com.otectus.immersivesmithing.work.ThermalProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.function.UnaryOperator;

/**
 * A material card: one metal family as the server has it. Example sources with their value in units, the fuel the metal
 * needs (lava for netherite by default) and whether its fire must be lit, and its heat bands as a readable diagram: the
 * workable band and the ideal band marked on a bar from cold to the hottest fire, each labelled in words, and, where the page
 * has room, three billet zones showing a cooler end, an ideal middle and an overheated end. Nothing is drawn past the page.
 * Heat is never shown by colour alone. Page JSON: {@code "family": "minecraft:iron"}.
 */
public class MaterialCard extends GuideCard {
    String family;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        family = variable(lookup, family);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        ResourceLocation id = ResourceLocation.tryParse(family == null ? "" : family);
        KnowledgeView.Material m = KnowledgeView.material(id);
        int color = context.getTextColor();
        if (m == null) {
            text(graphics, context, Component.translatable(KnowledgeView.available() ? "book.immersive_smithing.card.material.missing"
                    : "book.immersive_smithing.card.loading", String.valueOf(family)), x, y, PAGE_WIDTH, color);
            return;
        }
        graphics.fill(x, y + 1, x + 6, y + 7, 0xFF000000 | m.tint());
        int top = text(graphics, context, m.name().copy().withStyle(ChatFormatting.BOLD), x + 9, y, PAGE_WIDTH - 9, context.getHeaderColor()) + 1;
        top = provenance(this, graphics, context, false, top) + 2;
        // Sources: up to five, with their units.
        int left = x;
        for (KnowledgePacket.Source source : m.sources()) {
            if (left + 22 > x + PAGE_WIDTH) break;
            Item item = BuiltInRegistries.ITEM.getOptional(source.item()).orElse(null);
            if (item == null) continue;
            context.renderItemStack(graphics, left, top, mouseX, mouseY, new ItemStack(item));
            graphics.drawString(font(), String.valueOf(source.units()), left + 17 - font().width(String.valueOf(source.units())), top + 9,
                    0xFFFFFFFF, true);
            left += 23;
        }
        top += 19;
        reach(top);
        Component fuel = m.fuelTag() != null
                ? Component.translatable("book.immersive_smithing.card.material.fuel_tag", m.fuelTag().toString())
                : Component.translatable(m.requiresIgnition() ? "book.immersive_smithing.card.material.fuel_ignite"
                : "book.immersive_smithing.card.material.fuel_any");
        top = text(graphics, context, fuel, x, top, PAGE_WIDTH, color) + 3;
        ThermalProfile thermal = KnowledgeView.thermal(id, null);
        top = heat(graphics, context, thermal, top, color);
        // What is left of the page: first the note that these are the default bands (it changes what the numbers mean),
        // then the three example zones, each only if it fits.
        Component note = m.thermal() == null
                ? Component.translatable("book.immersive_smithing.card.material.default_bands").withStyle(ChatFormatting.DARK_GRAY) : null;
        int noteHeight = note != null ? height(context, note, PAGE_WIDTH) + 2 : 0;
        if (fits(top, noteHeight + ZONES_HEIGHT)) {
            top = zones(graphics, thermal, top, color);
        }
        if (note != null && fits(top, noteHeight)) text(graphics, context, note, x, top + 2, PAGE_WIDTH, color);
    }

    @Override
    protected String describe() {
        return family;
    }

    /** The bar and the three zones; returns the y below. */
    private int heat(GuiGraphics graphics, IComponentRenderContext context, ThermalProfile t, int top, int color) {
        int width = PAGE_WIDTH;
        top = text(graphics, context, Component.translatable("book.immersive_smithing.card.material.heat"), x, top, width, color);
        int barTop = top + 1;
        // Cold to the hottest fire, in the heat colours of the work itself, with the bands outlined and labelled.
        for (int i = 0; i < width; i++) {
            int heat = (int) ((long) i * ThermalProfile.SCALE / width);
            graphics.fill(x + i, barTop, x + i + 1, barTop + 6, 0xFF000000 | HeatColors.color(heat / (float) ThermalProfile.SCALE, 0x404040));
        }
        int wMin = x + t.workableMin() * width / ThermalProfile.SCALE, wMax = x + t.workableMax() * width / ThermalProfile.SCALE;
        int oMin = x + t.optimalMin() * width / ThermalProfile.SCALE, oMax = x + t.optimalMax() * width / ThermalProfile.SCALE;
        graphics.renderOutline(wMin, barTop - 2, Math.max(2, wMax - wMin), 10, 0xFF2B2B2B);
        graphics.renderOutline(oMin, barTop - 1, Math.max(2, oMax - oMin), 8, 0xFFFFFFFF);
        top = barTop + 9;
        return text(graphics, context, Component.translatable("book.immersive_smithing.card.material.bands",
                Math.round(t.workableMin() / 100F), Math.round(t.workableMax() / 100F),
                Math.round(t.optimalMin() / 100F), Math.round(t.optimalMax() / 100F)), x, top, width, color) + 2;
    }

    private static final int ZONES_HEIGHT = 20;

    /** Three billet zones: a cooler end, an ideal middle, an overheated end, each named; returns the y below. */
    private int zones(GuiGraphics graphics, ThermalProfile t, int top, int color) {
        int width = PAGE_WIDTH;
        int[] zones = {(t.workableMin() + t.optimalMin()) / 2, (t.optimalMin() + t.optimalMax()) / 2, Math.min(ThermalProfile.SCALE,
                t.workableMax() + 600)};
        String[] labels = {"book.immersive_smithing.card.material.zone_cool", "book.immersive_smithing.card.material.zone_ideal",
                "book.immersive_smithing.card.material.zone_hot"};
        int zoneWidth = (width - 4) / 3;
        for (int z = 0; z < 3; z++) {
            int left = x + z * (zoneWidth + 2);
            graphics.fill(left, top, left + zoneWidth, top + 7, 0xFF000000 | HeatColors.color(zones[z] / (float) ThermalProfile.SCALE, 0x505050));
            Component label = Component.translatable(labels[z]);
            graphics.drawString(font(), label, left + (zoneWidth - font().width(label)) / 2, top + 9, color, false);
        }
        reach(top + ZONES_HEIGHT);
        return top + ZONES_HEIGHT;
    }
}
