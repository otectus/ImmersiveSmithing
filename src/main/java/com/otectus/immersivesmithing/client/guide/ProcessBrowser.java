package com.otectus.immersivesmithing.client.guide;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.guide.Lessons;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import com.otectus.immersivesmithing.work.ProcessProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Every process this server has, bundled or from a datapack, one at a time (◀ ▶): its name and id, where it comes from,
 * how many of the server's items are made with it, and the demonstration that teaches it (its Process Atlas lesson, a
 * lesson a resource pack maps it to, or the general shaping lesson). The facing page's process card and the next page's
 * summary show the selected process ({@code "profile": "selected"}), so a datapack's own process gets a full, live card.
 * Help at the anvil with a piece of such a process opens here with it selected. Page JSON: no fields.
 */
public class ProcessBrowser extends GuideCard {
    /** The process shown: a navigation state only, kept while the game runs. */
    @Nullable
    private static ResourceLocation selection;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {}

    /** Shows {@code profile} the next time the browser is drawn (help with a datapack process). */
    public static void select(@Nullable ResourceLocation profile) {
        selection = profile;
    }

    /** The process shown now: the selection if this server has it, else the first in the list (null with none). */
    @Nullable
    public static ResourceLocation selected() {
        List<ResourceLocation> all = processes();
        if (all.isEmpty()) return null;
        if (selection == null || !all.contains(selection)) return all.get(0);
        return selection;
    }

    /** The server's processes: the bundled ones in Atlas order, then the others by id. */
    static List<ResourceLocation> processes() {
        List<ResourceLocation> out = new ArrayList<>(KnowledgeView.profiles().keySet());
        out.sort(Comparator.<ResourceLocation>comparingInt(id -> {
            Lessons atlas = Lessons.forProfile(id);
            return atlas != null ? atlas.ordinal() : Integer.MAX_VALUE;
        }).thenComparing(ResourceLocation::toString));
        return out;
    }

    private static void cycle(int direction) {
        List<ResourceLocation> all = processes();
        if (all.isEmpty()) return;
        ResourceLocation current = selected();
        int index = Math.max(0, all.indexOf(current));
        selection = all.get(Math.floorMod(index + direction, all.size()));
    }

    @Override
    public void onDisplayed(IComponentRenderContext context) {
        context.addWidget(Button.builder(Component.literal("◀"), b -> cycle(-1)).bounds(x, y, 18, 14)
                .tooltip(Tooltip.create(Component.translatable("book.immersive_smithing.card.browser.previous"))).build(), page);
        context.addWidget(Button.builder(Component.literal("▶"), b -> cycle(1)).bounds(x + PAGE_WIDTH - 18, y, 18, 14)
                .tooltip(Tooltip.create(Component.translatable("book.immersive_smithing.card.browser.next"))).build(), page);
        Button watch = Button.builder(Component.translatable("book.immersive_smithing.card.browser.watch"), b -> {
                    ResourceLocation id = selected();
                    Lessons lesson = LessonMappings.lessonFor(id);
                    GuideNavigator.watch(lesson != null ? lesson : LessonMappings.general(), ImmersiveSmithing.id("atlas/overview"), page);
                })
                .bounds(x, y + 120, PAGE_WIDTH, 20)
                .tooltip(Tooltip.create(Component.translatable(GuideNavigator.tutorialsAvailable() ? "book.immersive_smithing.watch.tooltip"
                        : "message.immersive_smithing.tutorials_unavailable")))
                .build();
        watch.active = GuideNavigator.tutorialsAvailable();
        context.addWidget(watch, page);
    }

    @Override
    protected void draw(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        int color = context.getTextColor();
        if (!KnowledgeView.available()) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.loading"), x, y + 18, PAGE_WIDTH, color);
            return;
        }
        List<ResourceLocation> all = processes();
        ResourceLocation id = selected();
        if (id == null) {
            text(graphics, context, Component.translatable("book.immersive_smithing.card.process.missing"), x, y + 18, PAGE_WIDTH, color);
            return;
        }
        Component count = Component.translatable("book.immersive_smithing.card.browser.count", all.indexOf(id) + 1, all.size());
        graphics.drawString(font(), count, x + (PAGE_WIDTH - font().width(count)) / 2, y + 3, color, false);
        int top = y + 18;
        top = text(graphics, context, ProcessCard.profileName(id).withStyle(ChatFormatting.BOLD), x, top, PAGE_WIDTH, context.getHeaderColor());
        top = text(graphics, context, Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY), x, top, PAGE_WIDTH, color) + 3;
        boolean bundled = LessonMappings.inAtlas(id);
        top = text(graphics, context, Component.translatable(bundled ? "book.immersive_smithing.card.browser.bundled"
                : "book.immersive_smithing.card.browser.datapack"), x, top, PAGE_WIDTH, color) + 2;
        top = text(graphics, context, Component.translatable("book.immersive_smithing.card.browser.used_by", usedBy(id)), x, top, PAGE_WIDTH, color) + 2;
        Lessons lesson = LessonMappings.lessonFor(id);
        Component taught = lesson != null
                ? Component.translatable("book.immersive_smithing.card.browser.lesson", Component.translatable("lesson.immersive_smithing." + lesson.id()))
                : Component.translatable("book.immersive_smithing.card.browser.general",
                        Component.translatable("lesson.immersive_smithing." + LessonMappings.general().id()));
        Component pages = Component.translatable("book.immersive_smithing.card.browser.facing");
        int room = y + 118 - top;
        if (height(context, taught, PAGE_WIDTH) <= room) top = text(graphics, context, taught, x, top, PAGE_WIDTH, color) + 2;
        if (height(context, pages, PAGE_WIDTH) <= y + 118 - top) {
            text(graphics, context, pages.copy().withStyle(ChatFormatting.DARK_GRAY), x, top, PAGE_WIDTH, color);
        }
        reach(y + 140);
    }

    private static Object cachedManager;
    private static int cachedGeneration = Integer.MIN_VALUE;
    private static int cachedSize = -1;
    private static java.util.Map<ResourceLocation, Integer> uses = java.util.Map.of();

    /** How many of the server's smithing recipes resolve to the process (recounted when recipes or the reference change). */
    private static int usedBy(ResourceLocation id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        var manager = mc.level.getRecipeManager();
        List<SmithingRecipe> recipes = manager.getAllRecipesFor(ModRecipeTypes.SMITHING.get()).stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).toList();
        if (manager != cachedManager || cachedGeneration != KnowledgeView.generation() || cachedSize != recipes.size()) {
            java.util.Map<ResourceLocation, Integer> count = new java.util.HashMap<>();
            for (SmithingRecipe recipe : recipes) {
                ProcessProfile resolved = KnowledgeView.resolve(recipe);
                if (resolved != null) count.merge(resolved.id(), 1, Integer::sum);
            }
            uses = java.util.Map.copyOf(count);
            cachedManager = manager;
            cachedGeneration = KnowledgeView.generation();
            cachedSize = recipes.size();
        }
        return uses.getOrDefault(id, 0);
    }

    /** The guide entry the browser is on. */
    public static ResourceLocation entry() {
        return ImmersiveSmithing.id("atlas/overview");
    }

}
