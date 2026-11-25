package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.work.ProcessProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * A process card: the parts a piece of this process needs, drawn as a strip from tang (left) to tip (right) with a row per
 * operation, filled on the front face and hatched on the back (so the face never depends on colour alone), followed by the
 * list in order with each part's kind of work, face and prerequisites. The fittings and the quench are on the facing page
 * ({@link ProcessExamples}). Data is the server's profile ({@link KnowledgeView}); a bundled profile not (yet) known to the
 * server is shown as an example. Page JSON: {@code "profile": "immersive_smithing:straight_blade"}, or {@code "selected"}
 * for the process chosen in the {@link ProcessBrowser}.
 */
public class ProcessCard extends GuideCard {
    String profile;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        profile = variable(lookup, profile);
    }

    public static MutableComponent profileName(ResourceLocation id) {
        String pretty = id.getPath().replace('_', ' ');
        return Component.translatableWithFallback("process." + id.getNamespace() + "." + id.getPath(), pretty);
    }

    static MutableComponent operationName(ProcessProfile.Operation o) {
        return Component.translatableWithFallback("operation.immersive_smithing." + o.region(), o.region().replace('_', ' '));
    }

    static MutableComponent kindName(ProcessProfile.Kind kind) {
        return Component.translatable("kind.immersive_smithing." + kind.name().toLowerCase(Locale.ROOT));
    }

    static MutableComponent faceName(ProcessProfile.Face face) {
        return Component.translatable("face.immersive_smithing." + face.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        ResourceLocation id = target(profile);
        BundledReference.Resolved resolved = BundledReference.resolveProfile(id);
        int top = header(graphics, context, profileName(id), x, y);
        if (resolved.profile() == null) {
            text(graphics, context, Component.translatable(KnowledgeView.available() ? "book.immersive_smithing.card.process.missing"
                    : "book.immersive_smithing.card.loading"), x, top, PAGE_WIDTH, context.getTextColor());
            return;
        }
        ProcessProfile p = resolved.profile();
        top = provenance(this, graphics, context, resolved.example(), top) + 2;
        top = diagram(graphics, p, top) + 3;
        int color = context.getTextColor();
        List<ProcessProfile.Operation> ops = p.operations();
        for (int i = 0; i < ops.size(); i++) {
            ProcessProfile.Operation o = ops.get(i);
            MutableComponent line = Component.literal((i + 1) + ". ").append(operationName(o).withStyle(ChatFormatting.BOLD))
                    .append(Component.literal(" ")).append(Component.translatable("book.immersive_smithing.card.process.how", kindName(o.kind()),
                            faceName(o.face())).withStyle(ChatFormatting.DARK_GRAY));
            if (!o.after().isEmpty()) {
                MutableComponent after = Component.empty();
                for (String need : o.after()) {
                    int dep = p.operationIndex(need);
                    if (dep < 0) continue;
                    if (!after.getSiblings().isEmpty()) after.append(", ");
                    after.append(operationName(ops.get(dep)));
                }
                if (!after.getSiblings().isEmpty()) {
                    line.append(Component.translatable("book.immersive_smithing.card.process.after", after).withStyle(ChatFormatting.DARK_GRAY));
                }
            }
            // A part only if it, and the note of the parts left after it, fit the page; never a clipped line.
            int left = ops.size() - i - 1;
            if (!fits(top, height(context, line, PAGE_WIDTH) + (left > 0 ? 9 : 0))) {
                text(graphics, context, Component.translatable("book.immersive_smithing.card.process.more", ops.size() - i)
                        .withStyle(ChatFormatting.DARK_GRAY), x, top, PAGE_WIDTH, color);
                break;
            }
            top = text(graphics, context, line, x, top, PAGE_WIDTH, color);
        }
    }

    /** The process a card shows: its page's id, or the process browser's selection for {@code "selected"}. */
    static ResourceLocation target(@Nullable String profile) {
        if ("selected".equals(profile)) {
            ResourceLocation selected = ProcessBrowser.selected();
            return selected != null ? selected : ImmersiveSmithing.id("generic");
        }
        ResourceLocation id = ResourceLocation.tryParse(profile == null ? "" : profile);
        return id != null ? id : ImmersiveSmithing.id("generic");
    }

    /** One row per operation over the length of the piece: solid on the front face, hatched on the back, outlined for either. */
    private int diagram(GuiGraphics graphics, ProcessProfile p, int top) {
        int rows = Math.min(p.operations().size(), 8);
        int height = rows * 4 + 2;
        graphics.fill(x, top, x + PAGE_WIDTH, top + height, 0x33000000);
        for (int i = 0; i < rows; i++) {
            ProcessProfile.Operation o = p.operations().get(i);
            int left = x + 1 + Math.round(o.u0() * (PAGE_WIDTH - 2));
            int right = x + 1 + Math.max(Math.round(o.u1() * (PAGE_WIDTH - 2)), Math.round(o.u0() * (PAGE_WIDTH - 2)) + 2);
            int rowTop = top + 1 + i * 4;
            int color = o.kind().rough() ? 0xFFB5582A : o.kind() == ProcessProfile.Kind.FINISH ? 0xFF6E8C9E : 0xFF8D6E3F;
            switch (o.face()) {
                case FRONT -> graphics.fill(left, rowTop, right, rowTop + 3, color);
                case BACK -> {
                    for (int px = left; px < right; px += 2) graphics.fill(px, rowTop, px + 1, rowTop + 3, color);
                }
                case ANY -> graphics.renderOutline(left, rowTop, right - left, 3, color);
            }
        }
        return top + height;
    }

    @Override
    protected String describe() {
        return profile;
    }
}
