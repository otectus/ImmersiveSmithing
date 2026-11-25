package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.work.SceneTools;
import com.otectus.immersivesmithing.client.work.WorkClient;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.client.work.WorkKeys;
import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.client.guide.HelpTopics;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingHammerItem;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The client side of one smithing station shown by Diegesis: worked by the local player, watched while someone else works
 * it, or neither. Diegesis flies the camera, keeps the station screen and the hotbar and goes over to neighbouring
 * stations; this behaviour is the smith's hands while the local player works here. The pointer aims at the station's
 * real parts (through the frame's own camera, {@link ViewRay}) and the arrow keys (or the player's bindings) select the
 * same parts, so every action has a plain-click and a keyboard way; the action key acts on the selection. Holding (the
 * piece in the water, an edge on the wheel) can be switched to toggling. A click on the hotbar takes that tool in hand,
 * and a click on a tool shown over the hotbar brings it into the hotbar. Pointing at an item on the station (the finished
 * piece, the piece at the wheel, the pinned drawing) shows its tooltip, as over a slot. Every action is a {@link WorkAction}
 * intent the server checks and scores; nothing here changes the work.
 */
final class SmithingStationBehavior implements StationBehavior {
    static final String FITTING_GLANCE = "fitting";
    /** The scene's hover zone where the station shows an item its renderer draws ({@link #itemShown}). */
    static final String ITEM_NODE = "item";

    @Nullable
    private static SmithingStationBehavior focused;

    private final StationView view;
    private final BlockPos pos;
    private final WorkLeases.Station kind;
    @Nullable
    private WorkTargets.Target hovered;
    private int selected;
    private boolean pointerMoved;
    private double lastMouseX = Double.NaN, lastMouseY = Double.NaN;
    @Nullable
    private WorkTargets.Kind holding;
    private int holdTicks;
    private boolean lowered;
    /** The action key is down: a key repeat is not another press. */
    private boolean actDown;

    SmithingStationBehavior(StationView view, WorkLeases.Station kind) {
        this.view = view;
        this.pos = view.pos().immutable();
        this.kind = kind;
        // The tools this station uses show over the hotbar, ready to be taken in hand; set before the first frame.
        view.setInventoryFilter(stack -> usable(kind, stack));
    }

    /** The behaviour of the station the local player works at, set from open to close. */
    @Nullable
    static SmithingStationBehavior focused() {
        return focused;
    }

    /** Leaving the world: Diegesis drops its stations without closing them. */
    static void forget() {
        focused = null;
    }

    StationView view() {
        return view;
    }

    BlockPos pos() {
        return pos;
    }

    WorkLeases.Station kind() {
        return kind;
    }

    // ------------------------------------------------------------------ Diegesis

    @Override
    public void onOpen(StationView view) {
        focused = this;
        hovered = null;
        selected = 0;
        pointerMoved = false;
        holding = null;
        lowered = false;
        actDown = false;
        Minecraft mc = Minecraft.getInstance();
        lastMouseX = mouseX(mc);
        lastMouseY = mouseY(mc);
        StationFocus.worked(pos);
        if (mc.level != null && mc.getNarrator().isActive()) {
            mc.getNarrator().sayNow(WorkHud.narration(mc.level, pos, kind, current()));
        }
    }

    @Override
    public void onClose(StationView view) {
        if (holding == WorkTargets.Kind.WHEEL) WorkClient.send(pos, WorkAction.GRIND_STOP);
        holding = null;
        actDown = false;
        if (focused == this) focused = null;
    }

    @Override
    public void tick(StationView view) {
        if (!view.isFocused()) return;
        Minecraft mc = Minecraft.getInstance();
        // Under another screen (the pattern book, the Maker's Mark) the release of a held button goes there: it ends here.
        if (holding != null && !StationFocus.isStationScreen(mc.screen)) stopHeld();
        if (holding == WorkTargets.Kind.WHEEL && ++holdTicks % 5 == 0) WorkClient.send(pos, WorkAction.GRIND_HOLD);
        view.node(ITEM_NODE).ifPresent(node -> {
            ItemStack item = itemShown(mc.level);
            node.setTooltipItem(item);
            node.setEnabled(!item.isEmpty());
        });
        if (kind == WorkLeases.Station.ANVIL) {
            // Fitting components wants a closer look at the piece: the scene's fitting glance, while there is fitting to do.
            boolean fitting = mc.level != null && mc.level.getBlockEntity(pos) instanceof SmithsAnvilBlockEntity anvil
                    && !anvil.hasOutput() && anvil.workpiece() != null && anvil.workpiece().stage().quenched();
            String glance = view.currentGlance().orElse(null);
            if (fitting && glance == null) view.glance(FITTING_GLANCE);
            else if (!fitting && FITTING_GLANCE.equals(glance)) view.glanceBack();
        }
    }

    @Override
    public void frame(StationView view, float deltaSeconds) {
        if (view.isFocused()) updatePointer();
    }

    @Override
    public boolean onScroll(StationView view, String node, double amount) {
        if (!view.isFocused()) return false;
        cycle(amount < 0 ? 1 : -1);
        return true;
    }

    // ------------------------------------------------------------------ input (from the station screen's events)

    boolean keyPressed(int key, int scanCode) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        if (WorkKeys.FOCUS.matches(key, scanCode)) {
            StationFocus.leave();
            return true;
        }
        if (WorkKeys.HELP.matches(key, scanCode)) {
            help();
            return true;
        }
        // Over an item a recipe viewer's keys are its own, as over a slot, unless the key turns a piece over (R is both).
        ItemStack item = StationFocus.ready() ? StationFocus.pointedItem() : ItemStack.EMPTY;
        if (!item.isEmpty() && !(WorkKeys.FLIP.matches(key, scanCode) && turnsOver(mc))
                && SmithingStationsClient.recipeKeys().press(item, InputConstants.getKey(key, scanCode))) return true;
        // Work keys come before anything else: the default action key (Space) is also the default jump key.
        if (workKey(mc, key, scanCode)) return true;
        for (int i = 0; i < 9; i++) {
            if (mc.options.keyHotbarSlots[i].matches(key, scanCode)) {
                mc.player.getInventory().selected = i;
                return true;
            }
        }
        // Diegesis hides the chat while working and its station screen ignores the chat keys: they leave the view and open
        // the chat. It opens on the next frame, so the letter of the key press is not typed into it.
        boolean command = mc.options.keyCommand.matches(key, scanCode);
        if (command || mc.options.keyChat.matches(key, scanCode)) {
            StationFocus.leave();
            mc.tell(() -> {
                if (mc.screen == null && mc.player != null) mc.setScreen(new ChatScreen(command ? "/" : ""));
            });
            return true;
        }
        // Escape and the inventory key leave, the movement keys go over to a neighbouring station: Diegesis's.
        return false;
    }

    /** Part selection, turning the piece over, the action and the secondary action from the keyboard. */
    private boolean workKey(Minecraft mc, int key, int scanCode) {
        var options = mc.options;
        if (WorkKeys.NEXT.matches(key, scanCode)) {
            cycle(1);
            return true;
        }
        if (WorkKeys.PREVIOUS.matches(key, scanCode)) {
            cycle(-1);
            return true;
        }
        boolean act = isActKey(key, scanCode);
        // Acting waits for the camera, as Diegesis's own clicks do: nothing is aimed through a camera still flying.
        if (!StationFocus.ready() && (act || options.keyUse.matches(key, scanCode) || WorkKeys.FLIP.matches(key, scanCode))) return true;
        if (WorkKeys.FLIP.matches(key, scanCode) && kind == WorkLeases.Station.ANVIL) {
            WorkClient.send(pos, WorkAction.FLIP);
            return true;
        }
        if (act) {
            pointerMoved = false;
            if (!actDown) {
                actDown = true;
                // While holding, a press only acts again in toggle mode (where it is how a hold is ended).
                if (holding == null || !ClientConfig.get(ClientConfig.HOLD_TO_ACT)) primary(current());
            }
            return true;
        }
        if (options.keyUse.matches(key, scanCode)) {
            pointerMoved = false;
            secondary(current());
            return true;
        }
        return false;
    }

    /** Whether there is a piece here to turn over. */
    private boolean turnsOver(Minecraft mc) {
        return mc.level != null && mc.level.getBlockEntity(pos) instanceof SmithsAnvilBlockEntity anvil && anvil.workpiece() != null;
    }

    private static boolean isActKey(int key, int scanCode) {
        return WorkKeys.ACT.matches(key, scanCode) || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER
                || Minecraft.getInstance().options.keyAttack.matches(key, scanCode);
    }

    /** A release of the action key ends a hold; the event goes on to Diegesis, which keeps track of held keys. */
    void keyReleased(int key, int scanCode) {
        if (isActKey(key, scanCode)) {
            actDown = false;
            release();
        }
    }

    boolean mouseClicked(double x, double y, int button) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            int slot = hotbarSlotAt(x, y);
            if (slot >= 0) {
                player.getInventory().selected = slot;
                return true;
            }
            // A tool shown over the hotbar: into the hotbar and in hand, as picking a block from the inventory does.
            int above = slotOf(player.getInventory(), DiegesisClient.hoveredStack());
            if (above >= Inventory.getSelectionSize() && mc.gameMode != null) {
                mc.gameMode.handlePickItem(above);
                return true;
            }
        }
        boolean attack = mc.options.keyAttack.matchesMouse(button), use = mc.options.keyUse.matchesMouse(button);
        if (!attack && !use) return false;
        // Acting waits for the camera, as Diegesis's own clicks do.
        if (!StationFocus.ready()) return true;
        pointAt(x, y);
        if (attack) primary(current());
        else secondary(current());
        return true;
    }

    boolean mouseReleased(int button) {
        if (!Minecraft.getInstance().options.keyAttack.matchesMouse(button)) return false;
        release();
        return true;
    }

    /** The hotbar slot under a GUI point: Diegesis keeps the hotbar where the HUD draws it. */
    private static int hotbarSlotAt(double x, double y) {
        var window = Minecraft.getInstance().getWindow();
        int middle = window.getGuiScaledWidth() / 2;
        int height = window.getGuiScaledHeight();
        if (y < height - 22 || y >= height || x < middle - 90 || x >= middle + 90) return -1;
        return Math.min(8, (int) ((x - (middle - 90)) / 20));
    }

    /** Where a stack the station screen reports under the pointer lies in the inventory (by identity), or -1. */
    private static int slotOf(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return -1;
        for (int i = 0; i < inventory.items.size(); i++) if (inventory.items.get(i) == stack) return i;
        return -1;
    }

    /** Whether a station of this kind uses the stack: what shows over the hotbar. */
    static boolean usable(WorkLeases.Station kind, ItemStack stack) {
        return switch (kind) {
            case FORGE, TROUGH -> stack.getItem() instanceof SmithingTongsItem;
            case ANVIL -> stack.getItem() instanceof SmithingTongsItem || stack.getItem() instanceof SmithingHammerItem;
            case GRINDSTONE -> false;
        };
    }

    /** The item the station's renderer shows, for its tooltip: nothing while it is being worked. */
    private ItemStack itemShown(@Nullable Level level) {
        BlockEntity be = level == null ? null : level.getBlockEntity(pos);
        if (be instanceof SmithsAnvilBlockEntity anvil) return anvil.output();
        if (be instanceof SmithsGrindstoneBlockEntity stone) return stone.contact() == null ? stone.piece() : ItemStack.EMPTY;
        if (be instanceof SmithsForgeBlockEntity forge && forge.plan() != null) {
            return level.getRecipeManager().byKey(forge.plan()).map(recipe -> recipe.getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ aiming and selection

    /** The part under the pointer, or the keyboard selection when the pointer is off the station. */
    @Nullable
    WorkTargets.Target current() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        if (hovered != null && pointerMoved) return hovered;
        List<WorkTargets.Target> targets = WorkTargets.list(mc.level, pos, kind);
        if (targets.isEmpty()) return null;
        selected = Math.floorMod(selected, targets.size());
        return targets.get(selected);
    }

    /** Keyboard selection of the {@code index}th part; false when there is no such part. */
    boolean select(int index) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        List<WorkTargets.Target> targets = WorkTargets.list(mc.level, pos, kind);
        if (index < 0 || index >= targets.size()) return false;
        pointerMoved = false;
        selected = index;
        return true;
    }

    /** Follows the pointer: a moved pointer aims, and while it aims the part under it is found again each frame. */
    private void updatePointer() {
        Minecraft mc = Minecraft.getInstance();
        double x = mouseX(mc), y = mouseY(mc);
        boolean moved = Double.isNaN(lastMouseX) || Math.abs(x - lastMouseX) > 0.5 || Math.abs(y - lastMouseY) > 0.5;
        lastMouseX = x;
        lastMouseY = y;
        if (moved) pointAt(x, y);
        else if (pointerMoved) hovered = pick(x, y);
    }

    private void pointAt(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        hovered = pick(x, y);
        pointerMoved = hovered != null;
        if (hovered != null) {
            List<WorkTargets.Target> targets = WorkTargets.list(mc.level, pos, kind);
            for (int i = 0; i < targets.size(); i++) if (targets.get(i).same(hovered)) selected = i;
        }
    }

    @Nullable
    private WorkTargets.Target pick(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 dir = ViewRay.through(x, y);
        return dir == null || mc.level == null ? null : WorkTargets.pick(mc.level, pos, kind, ViewRay.origin(), dir);
    }

    private static double mouseX(Minecraft mc) {
        var window = mc.getWindow();
        return mc.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth());
    }

    private static double mouseY(Minecraft mc) {
        var window = mc.getWindow();
        return mc.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
    }

    private void cycle(int direction) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<WorkTargets.Target> targets = WorkTargets.list(mc.level, pos, kind);
        if (targets.isEmpty()) return;
        pointerMoved = false;
        selected = Math.floorMod(selected + direction, targets.size());
        if (mc.getNarrator().isActive()) mc.getNarrator().sayNow(targets.get(selected).label());
    }

    // ------------------------------------------------------------------ actions

    private boolean tongsLoaded() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SmithingTongsItem && WorkpieceCodec.isHolding(stack)) return true;
        }
        return false;
    }

    private void primary(@Nullable WorkTargets.Target t) {
        Minecraft mc = Minecraft.getInstance();
        if (t == null || mc.level == null) return;
        boolean hold = ClientConfig.get(ClientConfig.HOLD_TO_ACT);
        switch (t.kind()) {
            case BELLOWS -> WorkClient.send(pos, WorkAction.PUMP);
            case BILLET -> WorkClient.send(pos, WorkAction.TURN);
            case DRAW -> WorkClient.send(pos, WorkAction.DRAW);
            case COMMIT -> WorkClient.send(pos, WorkAction.COMMIT);
            case REST -> WorkClient.send(pos, tongsLoaded() ? WorkAction.REST_PLACE : WorkAction.REST_TAKE);
            // The pattern book opens over the work view and returns to it.
            case BOOK -> WorkClient.send(pos, WorkAction.BOOK);
            case OPERATION -> {
                int flags = WorkKeys.held(WorkKeys.HEAVY) ? WorkAction.HEAVY : 0;
                int seq = WorkClient.send(pos, WorkAction.STRIKE, t.index(), t.u(), t.v(), flags);
                if (seq >= 0) SceneTools.strike(pos, seq, t.world(), flags != 0);
            }
            case SOCKET -> WorkClient.send(pos, WorkAction.FIT, t.index(), t.u(), t.v(), 0);
            case OUTPUT -> WorkClient.send(pos, WorkAction.COLLECT);
            case PIECE -> WorkClient.send(pos, WorkAction.TAKE_PIECE);
            case PLACE -> WorkClient.send(pos, WorkAction.PLACE_PIECE);
            case WATER -> {
                boolean occupied = mc.level.getBlockEntity(pos) instanceof SmithsTroughBlockEntity trough && trough.occupied();
                if (occupied && (!hold || !lowered)) {
                    WorkClient.send(pos, WorkAction.LIFT);
                    lowered = false;
                } else if (!occupied) {
                    WorkClient.send(pos, WorkAction.LOWER);
                    lowered = true;
                    if (hold) holding = WorkTargets.Kind.WATER;
                }
            }
            case WHEEL -> {
                if (holding == WorkTargets.Kind.WHEEL) {
                    WorkClient.send(pos, WorkAction.GRIND_STOP);
                    holding = null;
                } else {
                    WorkClient.send(pos, WorkAction.GRIND_HOLD);
                    holding = WorkTargets.Kind.WHEEL;
                    holdTicks = 0;
                }
            }
            case TAKE -> {
                if (holding == WorkTargets.Kind.WHEEL) {
                    WorkClient.send(pos, WorkAction.GRIND_STOP);
                    holding = null;
                }
                WorkClient.send(pos, WorkAction.GRIND_TAKE);
            }
        }
    }

    private void secondary(@Nullable WorkTargets.Target t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        switch (kind) {
            case FORGE -> {
                if (t != null && t.kind() == WorkTargets.Kind.BILLET) WorkClient.send(pos, WorkAction.DRAW);
                else if (t != null && t.kind() == WorkTargets.Kind.REST) WorkClient.send(pos, WorkAction.REST_TAKE);
            }
            case ANVIL -> WorkClient.send(pos, WorkAction.FLIP);
            case TROUGH -> {
                WorkClient.send(pos, WorkAction.LIFT);
                lowered = false;
                holding = null;
            }
            case GRINDSTONE -> {
                boolean efficacy = mc.level.getBlockEntity(pos) instanceof SmithsGrindstoneBlockEntity stone && stone.efficacy();
                WorkClient.send(pos, WorkAction.GRIND_ASPECT, efficacy ? 0 : 1, 0F, 0F, 0);
            }
        }
    }

    /**
     * The help key: the guide page for the refusal on screen, the part selected or aimed at, or this station (held: its
     * demonstration). The held action stops first, as releasing the button would in either hold mode, and the view ends;
     * a piece left in the water in toggle mode stays there (the guide says so while it is open).
     */
    private void help() {
        Minecraft mc = Minecraft.getInstance();
        WorkTargets.Target target = current();
        HelpTopics.Topic topic = HelpTopics.forStation(kind, mc.level != null ? mc.level.getBlockEntity(pos) : null,
                target != null ? target.kind() : null, StationNotices.recentFailureKey());
        GuideNavigator.help(topic, this::stopHeld, GuideNavigator.HelpMode.KEY, pos);
    }

    private void stopHeld() {
        if (holding == WorkTargets.Kind.WATER) {
            WorkClient.send(pos, WorkAction.LIFT);
            lowered = false;
        } else if (holding == WorkTargets.Kind.WHEEL) {
            WorkClient.send(pos, WorkAction.GRIND_STOP);
        }
        holding = null;
        actDown = false;
    }

    /** End of a hold: lift the piece, take the edge off the wheel. In toggle mode a release does nothing. */
    private void release() {
        if (holding == null || !ClientConfig.get(ClientConfig.HOLD_TO_ACT)) return;
        if (holding == WorkTargets.Kind.WATER) {
            WorkClient.send(pos, WorkAction.LIFT);
            lowered = false;
        } else if (holding == WorkTargets.Kind.WHEEL) {
            WorkClient.send(pos, WorkAction.GRIND_STOP);
        }
        holding = null;
    }
}
