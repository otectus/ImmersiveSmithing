package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.client.work.WorkKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.function.UnaryOperator;

/**
 * The controls as this player has bound them, never hard-coded letters: the work view's keys, or World view's. Rebinding a
 * key changes the page at once. Each view lists at most five keys so it fits a page in any language. Page JSON:
 * {@code "view"}: {@code work}, {@code work_more}, {@code world} or {@code world_more}.
 */
public class ControlsCard extends GuideCard {
    String view = "work";

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        view = variable(lookup, view);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        var options = Minecraft.getInstance().options;
        int top = y;
        int color = context.getTextColor();
        switch (view == null ? "work" : view) {
            case "work_more" -> {
                top = line(graphics, context, WorkKeys.FLIP, "work.flip", top, color);
                top = line(graphics, context, WorkKeys.HEAVY, "work.heavy", top, color);
                top = line(graphics, context, options.keyLeft, "work.move", top, color);
                top = line(graphics, context, options.keyInventory, "work.leave", top, color);
                line(graphics, context, WorkKeys.HELP, "help", top, color);
            }
            case "world" -> {
                top = line(graphics, context, options.keyAttack, "world.attack", top, color);
                top = line(graphics, context, options.keyUse, "world.use", top, color);
                top = line(graphics, context, WorkKeys.FOCUS, "world.focus", top, color);
                line(graphics, context, WorkKeys.HELP, "help", top, color);
            }
            case "world_more" -> {
                top = line(graphics, context, WorkKeys.FLIP, "world.flip", top, color);
                top = line(graphics, context, WorkKeys.HEAVY, "world.heavy", top, color);
                line(graphics, context, WorkKeys.CAMERA, "world.camera", top, color);
            }
            default -> {
                top = line(graphics, context, options.keyAttack, "work.attack", top, color);
                top = line(graphics, context, options.keyUse, "work.use", top, color);
                top = line(graphics, context, WorkKeys.NEXT, "work.next", top, color);
                top = line(graphics, context, WorkKeys.PREVIOUS, "work.previous", top, color);
                line(graphics, context, WorkKeys.ACT, "work.act", top, color);
            }
        }
    }

    @Override
    protected String describe() {
        return view;
    }

    private int line(GuiGraphics graphics, IComponentRenderContext context, KeyMapping key, String what, int top, int color) {
        Component text = Component.translatable("book.immersive_smithing.controls." + what, key.getTranslatedKeyMessage().copy()
                .withStyle(net.minecraft.ChatFormatting.BOLD));
        return text(graphics, context, text, x, top, PAGE_WIDTH, color) + 1;
    }
}
