package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.quality.SmithingQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.function.UnaryOperator;

/**
 * The quality card: what the scores do on this server. Durability and efficacy at a score of 0, 50 and 100 and for Faulty
 * work (the server's synced quality settings), the grade bands, and refinement: the step, the base price and how the price
 * grows, the cap, and that the experience is charged only when a pass completes. It explains the quote; the exact price of
 * a piece is shown at the grindstone, for that piece and that smith. Page JSON: {@code "aspect": "all"}.
 */
public class QualityCard extends GuideCard {
    String aspect = "all";

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        aspect = variable(lookup, aspect);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        int color = context.getTextColor();
        int top = provenance(this, graphics, context, false, y) + 2;
        if (!"refinement".equals(aspect)) {
            top = header(graphics, context, Component.translatable("book.immersive_smithing.card.quality.effects"), x, top);
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.durability",
                    percent(ServerConfig.get(ServerConfig.MINIMUM_DURABILITY_MULTIPLIER)), percent(mid(ServerConfig.MINIMUM_DURABILITY_MULTIPLIER,
                            ServerConfig.MAXIMUM_DURABILITY_MULTIPLIER)), percent(ServerConfig.get(ServerConfig.MAXIMUM_DURABILITY_MULTIPLIER))),
                    x, top, PAGE_WIDTH, color) + 1;
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.efficacy",
                    percent(ServerConfig.get(ServerConfig.MINIMUM_EFFICACY_MULTIPLIER)), percent(mid(ServerConfig.MINIMUM_EFFICACY_MULTIPLIER,
                            ServerConfig.MAXIMUM_EFFICACY_MULTIPLIER)), percent(ServerConfig.get(ServerConfig.MAXIMUM_EFFICACY_MULTIPLIER))),
                    x, top, PAGE_WIDTH, color) + 1;
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.faulty",
                    percent(ServerConfig.get(ServerConfig.FAULTY_DURABILITY_MULTIPLIER)), percent(ServerConfig.get(ServerConfig.FAULTY_EFFICACY_MULTIPLIER))),
                    x, top, PAGE_WIDTH, color) + 3;
            top = header(graphics, context, Component.translatable("book.immersive_smithing.card.quality.grades"), x, top);
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.grade_list",
                    SmithingQuality.CRUDE.displayName(), SmithingQuality.STANDARD.displayName(), SmithingQuality.FINE.displayName(),
                    SmithingQuality.MASTERWORK.displayName()), x, top, PAGE_WIDTH, color) + 3;
        }
        if (!"effects".equals(aspect)) {
            top = header(graphics, context, Component.translatable("book.immersive_smithing.card.quality.refinement"), x, top);
            if (!ServerConfig.get(ServerConfig.ENABLE_SMITH_GRINDSTONE)) {
                text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.grindstone_off"), x, top, PAGE_WIDTH, color);
                return;
            }
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.step",
                    ServerConfig.get(ServerConfig.GRINDSTONE_SCORE_STEP), String.format(java.util.Locale.ROOT, "%.1f",
                            ServerConfig.get(ServerConfig.GRINDSTONE_PASS_TICKS) / 20.0)), x, top, PAGE_WIDTH, color) + 1;
            top = text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.cost",
                    ServerConfig.get(ServerConfig.GRINDSTONE_BASE_LEVEL_COST), ServerConfig.get(ServerConfig.GRINDSTONE_SCORE_PER_EXTRA_LEVEL)),
                    x, top, PAGE_WIDTH, color) + 1;
            text(graphics, context, Component.translatable("book.immersive_smithing.card.quality.quote").withStyle(ChatFormatting.DARK_GRAY),
                    x, top, PAGE_WIDTH, color);
        }
    }

    private static String percent(double multiplier) {
        return Math.round(multiplier * 100) + "%";
    }

    private static double mid(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue min, net.neoforged.neoforge.common.ModConfigSpec.DoubleValue max) {
        return (ServerConfig.get(min) + ServerConfig.get(max)) / 2.0;
    }

    @Override
    protected String describe() {
        return aspect;
    }
}
