package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The work view's screen. It draws no background: the world and the station stay in view, unpaused, and the HUD steps aside
 * but for the hotbar ({@link WorkViewClient}). Over it: the station's status and key legend ({@link WorkHud}), the newest
 * station message, and a row of the station's tools from the rest of the inventory over the hotbar (a click brings one into
 * the hotbar and the hand; a click on the hotbar takes that tool in hand). Pointing at an item, on the hotbar, over it or on
 * the station (the finished piece, the piece at the wheel, the pinned drawing), shows its tooltip, as over a slot. Input goes
 * to the station worked at ({@link StationControls}) first; then Escape and the inventory key leave, and a movement key goes
 * over to the station beside on that side, or leaves where there is none. The pointer resting at the left, right or top edge
 * goes over as well, where a station stands that way.
 */
public final class WorkScreen extends Screen {
    /** Test seam (the client pack test): the pointer the work view uses instead of the real one, in GUI pixels, or null. */
    @Nullable
    public static double[] forcedPointer;

    /** The edges where a resting pointer goes over: this share of the screen. */
    private static final double EDGE_ZONE = 0.035;
    /** How long the pointer rests at an edge before the camera goes over. */
    private static final long EDGE_REST_MS = 600;
    private static final int SQUARE = 20, ROW = 24;

    private final Set<WorkView.Side> spent = EnumSet.noneOf(WorkView.Side.class);
    /** Movement keys down: a key's repeat is not another press, and one held as the view opens is not a press at all. */
    private final Set<Integer> held = new HashSet<>();
    @Nullable
    private WorkView.Side resting;
    private long restingSince;
    private int generation = -1;

    WorkScreen() {
        super(Component.translatable("screen.immersive_smithing.work"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    protected void init() {
        held.clear();
        if (minecraft == null) return;
        long window = minecraft.getWindow().getWindow();
        Options options = minecraft.options;
        for (KeyMapping mapping : new KeyMapping[]{options.keyLeft, options.keyRight, options.keyUp, options.keyDown}) {
            InputConstants.Key key = mapping.getKey();
            if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() > 0 && InputConstants.isKeyDown(window, key.getValue())) held.add(key.getValue());
        }
    }

    /** Where the pointer is, in GUI pixels. */
    static double[] pointer() {
        if (forcedPointer != null) return forcedPointer;
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        return new double[]{mc.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth()),
                mc.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight())};
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        StationControls controls = WorkView.controls();
        if (controls == null || minecraft == null || minecraft.level == null || minecraft.player == null) return;
        double[] p = pointer();
        controls.frame(p[0], p[1]);
        WorkHud.renderFocused(g, font, controls.pos(), controls.kind(), controls.current(), width, height);
        StationNotices.renderInWorkView(g, width, height);
        renderTools(g, controls.kind(), p);
        renderEdges(g);
        super.render(g, mouseX, mouseY, partialTick);
        ItemStack under = itemAt(p[0], p[1]);
        if (!under.isEmpty()) g.renderTooltip(font, under, (int) p[0], (int) p[1]);
    }

    // ------------------------------------------------------------------ the hotbar and the tools over it

    /** The inventory slots (past the hotbar) of the tools a station of this kind uses, shown over the hotbar. */
    static List<Integer> tools(Inventory inventory, WorkLeases.Station kind) {
        List<Integer> out = new ArrayList<>();
        for (int i = Inventory.getSelectionSize(); i < inventory.items.size(); i++) {
            if (StationControls.usable(kind, inventory.items.get(i))) out.add(i);
        }
        return out;
    }

    /** How many rows of tools show over the hotbar, nine to a row. */
    static int toolRows(Inventory inventory, WorkLeases.Station kind) {
        return (tools(inventory, kind).size() + 8) / 9;
    }

    /** The top left corner of the {@code index}th of {@code count} tool squares. */
    private int[] toolSquare(int index, int count) {
        int row = index / 9;
        int inRow = Math.min(9, count - row * 9);
        int left = width / 2 - inRow * SQUARE / 2;
        return new int[]{left + index % 9 * SQUARE, height - 22 - ROW * (row + 1) + 2};
    }

    private void renderTools(GuiGraphics g, WorkLeases.Station kind, double[] p) {
        Inventory inventory = minecraft.player.getInventory();
        List<Integer> tools = tools(inventory, kind);
        for (int i = 0; i < tools.size(); i++) {
            int[] at = toolSquare(i, tools.size());
            boolean over = p[0] >= at[0] && p[0] < at[0] + SQUARE && p[1] >= at[1] && p[1] < at[1] + SQUARE;
            g.fill(at[0], at[1], at[0] + SQUARE, at[1] + SQUARE, 0xB0101010);
            g.renderOutline(at[0], at[1], SQUARE, SQUARE, over ? 0xFFFFFFFF : 0x80A0A0A0);
            ItemStack stack = inventory.items.get(tools.get(i));
            g.renderItem(stack, at[0] + 2, at[1] + 2);
            g.renderItemDecorations(font, stack, at[0] + 2, at[1] + 2);
        }
    }

    /** The inventory slot of the tool square under a GUI point, or -1. */
    private int toolSlotAt(double x, double y) {
        if (minecraft == null || minecraft.player == null || WorkView.controls() == null) return -1;
        List<Integer> tools = tools(minecraft.player.getInventory(), WorkView.controls().kind());
        for (int i = 0; i < tools.size(); i++) {
            int[] at = toolSquare(i, tools.size());
            if (x >= at[0] && x < at[0] + SQUARE && y >= at[1] && y < at[1] + SQUARE) return tools.get(i);
        }
        return -1;
    }

    /** Test seam: the middle of the {@code index}th tool square over the hotbar, in GUI pixels, or null without it. */
    @Nullable
    public double[] toolCenter(int index) {
        if (minecraft == null || minecraft.player == null || WorkView.controls() == null) return null;
        int count = tools(minecraft.player.getInventory(), WorkView.controls().kind()).size();
        if (index < 0 || index >= count) return null;
        int[] at = toolSquare(index, count);
        return new double[]{at[0] + SQUARE / 2.0, at[1] + SQUARE / 2.0};
    }

    /** The hotbar slot under a GUI point (the HUD draws the hotbar there), or -1. */
    private int hotbarSlotAt(double x, double y) {
        int middle = width / 2;
        if (y < height - 22 || y >= height || x < middle - 90 || x >= middle + 90) return -1;
        return Math.min(8, (int) ((x - (middle - 90)) / 20));
    }

    /** The item under a GUI point: on the hotbar, over it, or the one the station shows in its item zone; else empty. */
    ItemStack itemAt(double x, double y) {
        if (minecraft == null || minecraft.player == null) return ItemStack.EMPTY;
        Inventory inventory = minecraft.player.getInventory();
        int slot = hotbarSlotAt(x, y);
        if (slot >= 0) return inventory.getItem(slot);
        int tool = toolSlotAt(x, y);
        if (tool >= 0) return inventory.getItem(tool);
        return WorkView.ready() ? WorkView.zoneItem(x, y) : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ going over at the edges

    private void renderEdges(GuiGraphics g) {
        for (WorkView.Side side : new WorkView.Side[]{WorkView.Side.LEFT, WorkView.Side.RIGHT, WorkView.Side.TOP}) {
            if (WorkView.neighbor(side) == null) continue;
            float rest = side == resting ? Math.min(1F, (Util.getMillis() - restingSince) / (float) EDGE_REST_MS) : 0F;
            int color = ((int) (0x60 + 0x9F * rest) << 24) | 0xFFFFFF;
            String mark = switch (side) {
                case LEFT -> "<";
                case RIGHT -> ">";
                default -> "^";
            };
            int x = switch (side) {
                case LEFT -> 6;
                case RIGHT -> width - 6 - font.width(mark);
                default -> width / 2 - font.width(mark) / 2;
            };
            int y = side == WorkView.Side.TOP ? 6 : height / 2 - 4;
            g.fill(x - 3, y - 3, x + font.width(mark) + 3, y + 11, (int) (0x50 + 0x50 * rest) << 24);
            g.drawString(font, mark, x, y, color, false);
        }
    }

    @Override
    public void tick() {
        if (minecraft == null) return;
        if (WorkView.controls() == null) {
            // The view ended under another screen, which gave this one back: it closes too.
            minecraft.setScreen(null);
            return;
        }
        if (generation != WorkView.generation()) {
            generation = WorkView.generation();
            spent.clear();
            resting = null;
            // Where the pointer already rests as the camera arrives does not count: it must leave that edge first.
            spent.addAll(edgesAt(pointer()));
            return;
        }
        Set<WorkView.Side> at = edgesAt(pointer());
        spent.retainAll(at);
        WorkView.Side side = null;
        for (WorkView.Side s : at) if (!spent.contains(s) && WorkView.neighbor(s) != null) side = s;
        if (side == null || !WorkView.ready()) {
            resting = null;
            return;
        }
        if (side != resting) {
            resting = side;
            restingSince = Util.getMillis();
        } else if (Util.getMillis() - restingSince >= EDGE_REST_MS) {
            spent.add(side);
            resting = null;
            WorkView.goOver(side);
        }
    }

    private Set<WorkView.Side> edgesAt(double[] p) {
        Set<WorkView.Side> out = EnumSet.noneOf(WorkView.Side.class);
        double u = p[0] / Math.max(1, width), v = p[1] / Math.max(1, height);
        if (u <= EDGE_ZONE) out.add(WorkView.Side.LEFT);
        if (u >= 1 - EDGE_ZONE) out.add(WorkView.Side.RIGHT);
        if (v <= EDGE_ZONE) out.add(WorkView.Side.TOP);
        return out;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        StationControls controls = WorkView.controls();
        if (controls == null || minecraft == null) return super.keyPressed(key, scanCode, modifiers);
        if (controls.keyPressed(key, scanCode)) return true;
        Options options = minecraft.options;
        if (key == GLFW.GLFW_KEY_ESCAPE || options.keyInventory.matches(key, scanCode)) {
            WorkView.leave();
            return true;
        }
        WorkView.Side side = side(options, key, scanCode);
        if (side != null) {
            // A repeat of a held key, or one already down as the view opened, is no press.
            if (!held.add(key)) return true;
            // A movement key goes over to the station beside on that side; where there is none, the smith walks off.
            if (WorkView.ready() && !WorkView.goOver(side)) WorkView.leave();
            return true;
        }
        if (options.keyJump.matches(key, scanCode)) {
            WorkView.leave();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Nullable
    private static WorkView.Side side(Options options, int key, int scanCode) {
        if (options.keyLeft.matches(key, scanCode)) return WorkView.Side.LEFT;
        if (options.keyRight.matches(key, scanCode)) return WorkView.Side.RIGHT;
        if (options.keyUp.matches(key, scanCode)) return WorkView.Side.TOP;
        if (options.keyDown.matches(key, scanCode)) return WorkView.Side.BOTTOM;
        return null;
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        held.remove(key);
        StationControls controls = WorkView.controls();
        if (controls != null) controls.keyReleased(key, scanCode);
        return super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        StationControls controls = WorkView.controls();
        if (controls == null || minecraft == null || minecraft.player == null) return super.mouseClicked(x, y, button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            int slot = hotbarSlotAt(x, y);
            if (slot >= 0) {
                minecraft.player.getInventory().selected = slot;
                return true;
            }
            // A tool shown over the hotbar: into the hotbar and in hand, as picking a block from the inventory does.
            int tool = toolSlotAt(x, y);
            if (tool >= 0 && minecraft.gameMode != null) {
                minecraft.gameMode.handlePickItem(tool);
                return true;
            }
        }
        if (controls.mouseClicked(x, y, button)) return true;
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        StationControls controls = WorkView.controls();
        if (controls != null && controls.mouseReleased(button)) return true;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double delta) {
        StationControls controls = WorkView.controls();
        if (controls == null) return super.mouseScrolled(x, y, scrollX, delta);
        controls.cycle(delta < 0 ? 1 : -1);
        return true;
    }

    @Override
    public void onClose() {
        if (WorkView.controls() != null) WorkView.leave();
        else super.onClose();
    }

    @Override
    public Component getNarrationMessage() {
        StationControls controls = WorkView.controls();
        if (controls == null || minecraft == null || minecraft.level == null) return super.getNarrationMessage();
        return WorkHud.narration(minecraft.level, controls.pos(), controls.kind(), controls.current());
    }
}
