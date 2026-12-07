package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.ICustomComponent;
import vazkii.patchouli.api.IVariable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The base of the Smithing Guide's live components (Patchouli custom components, built by Patchouli from page JSON with
 * Gson). Fields read from JSON are plain; everything computed at runtime is {@code transient}. Every card draws inside the
 * page (116 x 156), from the synchronised reference of the server the player is on ({@link KnowledgeView}), the client's
 * recipes and the synced server config, never from local defaults that could contradict a remote server.
 *
 * <p>A card that cannot draw (a resource pack's broken page, an unexpected state) logs one error and shows a short
 * explanation in its place, so the rest of the entry stays readable.</p>
 */
public abstract class GuideCard implements ICustomComponent {
    public static final int PAGE_WIDTH = 116;
    public static final int PAGE_HEIGHT = 156;
    private static final Set<String> REPORTED = new HashSet<>();
    /** How far down the card being drawn has drawn (page coordinates); render thread only. */
    private static int deepest;
    /** Cards that drew past the page's bottom (most recent last, bounded): the client pack test fails on any. */
    private static final java.util.Deque<String> OVERFLOWS = new java.util.ArrayDeque<>();

    protected transient int x;
    protected transient int y;
    protected transient int page;
    private transient boolean failed;

    @Override
    public void build(int componentX, int componentY, int pageNum) {
        x = componentX;
        y = componentY;
        page = pageNum;
    }

    @Override
    public void onVariablesAvailable(UnaryOperator<IVariable> lookup, net.minecraft.core.HolderLookup.Provider registries) {
        resolve(lookup);
    }

    /** Resolves {@code #variables} of the template in the card's string fields. */
    protected abstract void resolve(UnaryOperator<IVariable> lookup);

    protected static String variable(UnaryOperator<IVariable> lookup, @Nullable String value) {
        if (value == null || value.isEmpty()) return value;
        try {
            return lookup.apply(IVariable.wrap(value)).asString(value);
        } catch (RuntimeException e) {
            return value;
        }
    }

    @Override
    public final void render(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        if (failed) {
            fallback(graphics, context);
            return;
        }
        try {
            deepest = 0;
            draw(graphics, context, partialTick, mouseX, mouseY);
            if (deepest > PAGE_HEIGHT) overflowed(deepest - PAGE_HEIGHT);
        } catch (RuntimeException e) {
            failed = true;
            if (REPORTED.add(getClass().getSimpleName())) {
                ImmersiveSmithing.LOGGER.error("Smithing Guide card {} could not be drawn; an explanation is shown instead", getClass().getSimpleName(), e);
            }
        }
    }

    protected abstract void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY);

    /** What the card shows, for reports (its page JSON values). */
    protected String describe() {
        return "";
    }

    private void overflowed(int by) {
        String what = getClass().getSimpleName() + "(" + describe() + ") by " + by + " px";
        if (OVERFLOWS.contains(what)) return;
        if (OVERFLOWS.size() >= 64) OVERFLOWS.removeFirst();
        OVERFLOWS.addLast(what);
        ImmersiveSmithing.LOGGER.warn("A Smithing Guide card draws past the bottom of its page: {}", what);
    }

    /** Cards seen drawing past their page (the client pack test). */
    public static java.util.List<String> overflows() {
        return java.util.List.copyOf(OVERFLOWS);
    }

    /** Records drawing that reaches down to {@code bottom} (page coordinates); {@link #text} records its own. */
    protected static void reach(int bottom) {
        deepest = Math.max(deepest, bottom);
    }

    /** The height of wrapped text, without drawing it. */
    protected static int height(IComponentRenderContext context, Component text, int width) {
        return font().split(text.copy().withStyle(context.getFont()), width).size() * 9;
    }

    /** Whether {@code height} more pixels fit on the page below {@code top}. */
    protected static boolean fits(int top, int height) {
        return top + height <= PAGE_HEIGHT;
    }

    private void fallback(GuiGraphics graphics, IComponentRenderContext context) {
        text(graphics, context, Component.translatable("book.immersive_smithing.card.unavailable"), x, y, PAGE_WIDTH, context.getTextColor());
    }

    protected static Font font() {
        return Minecraft.getInstance().font;
    }

    /** Wrapped text; returns the y below it. */
    protected static int text(GuiGraphics graphics, IComponentRenderContext context, Component text, int left, int top, int width, int color) {
        List<FormattedCharSequence> lines = font().split(text.copy().withStyle(context.getFont()), width);
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font(), line, left, top, color, false);
            top += 9;
        }
        reach(top);
        return top;
    }

    /** A header line in the book's header colour; returns the y below it. */
    protected static int header(GuiGraphics graphics, IComponentRenderContext context, Component text, int left, int top) {
        return text(graphics, context, text.copy().withStyle(net.minecraft.ChatFormatting.BOLD), left, top, PAGE_WIDTH, context.getHeaderColor()) + 1;
    }

    /** "Example" or "This server": where the facts on the card come from. */
    protected static int provenance(GuideCard card, GuiGraphics graphics, IComponentRenderContext context, boolean example, int top) {
        Component label = Component.translatable(example ? "book.immersive_smithing.card.example" : "book.immersive_smithing.card.live")
                .withStyle(net.minecraft.ChatFormatting.ITALIC);
        return text(graphics, context, label, card.x, top, PAGE_WIDTH, 0xFF7A6A55);
    }
}
