package com.otectus.immersivesmithing.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.blockentity.SmithsAnvilBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsForgeBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.blockentity.SmithsTroughBlockEntity;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.client.guide.HelpTopics;
import com.otectus.immersivesmithing.client.work.SceneTools;
import com.otectus.immersivesmithing.client.work.WorkClient;
import com.otectus.immersivesmithing.client.work.WorkHud;
import com.otectus.immersivesmithing.client.work.WorkKeys;
import com.otectus.immersivesmithing.client.work.WorkTargets;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.item.SmithingHammerItem;
import com.otectus.immersivesmithing.item.SmithingTongsItem;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.work.WorkAction;
import com.otectus.immersivesmithing.work.WorkLeases;
import com.otectus.immersivesmithing.workpiece.WorkpieceCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The smith's hands at one station of the work view. The pointer aims at the station's real parts (through the frame's own
 * camera, {@link ViewRay}) and the arrow keys (or the player's bindings) select the same parts, so every action has a
 * plain-click and a keyboard way; the action key acts on the selection. Holding (the piece in the water, an edge on the
 * wheel) can be switched to toggling. Every action is a {@link WorkAction} intent the server checks and scores; nothing here
 * changes the work. The view ({@link WorkView}) and its screen ({@link WorkScreen}) route input here.
 */
final class StationControls {
    /** The anvil's close-up while components are fitted: the scene's glance of this name. */
    static final String FITTING_GLANCE = "fitting";

    private final BlockPos pos;
    private final WorkLeases.Station kind;
    @Nullable
    private WorkTargets.Target hovered;
    private int selected;
    private boolean pointerMoved;
    private double lastPointerX = Double.NaN, lastPointerY = Double.NaN;
    @Nullable
    private WorkTargets.Kind holding;
    private int holdTicks;
    private boolean lowered;
    /** The action key is down: a key repeat is not another press. */
    private boolean actDown;

    StationControls(BlockPos pos, WorkLeases.Station kind) {
        this.pos = pos.immutable();
        this.kind = kind;
    }

    BlockPos pos() {
        return pos;
    }

    WorkLeases.Station kind() {
        return kind;
    }

    /** The server opened the view here: a fresh start, said aloud with a narrator. */
    void onOpen() {
        hovered = null;
        selected = 0;
        pointerMoved = false;
        holding = null;
        lowered = false;
        actDown = false;
        WorkClient.resetSyncedSlot();
        double[] pointer = WorkScreen.pointer();
        lastPointerX = pointer[0];
        lastPointerY = pointer[1];
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.getNarrator().isActive()) mc.getNarrator().sayNow(WorkHud.narration(mc.level, pos, kind, current()));
    }

    /** The view leaves this station: a held edge comes off the wheel (a piece in the water stays, as releasing the button would not lift it). */
    void onClose() {
        if (holding == WorkTargets.Kind.WHEEL) WorkClient.send(pos, WorkAction.GRIND_STOP);
        holding = null;
        actDown = false;
    }

    /** Client tick while working here; {@code screenOnTop}: the work view's screen has the input (no other screen over it). */
    void tick(boolean screenOnTop) {
        // Under another screen (the pattern book, the Maker's Mark) the release of a held button goes there: it ends here.
        if (holding != null && !screenOnTop) stopHeld();
        if (holding == WorkTargets.Kind.WHEEL && ++holdTicks % 5 == 0) WorkClient.send(pos, WorkAction.GRIND_HOLD);
    }

    /** The close-up the station wants now: the anvil's while there is fitting to do, else none. */
    @Nullable
    String wantedGlance() {
        Minecraft mc = Minecraft.getInstance();
        boolean fitting = kind == WorkLeases.Station.ANVIL && mc.level != null && mc.level.getBlockEntity(pos) instanceof SmithsAnvilBlockEntity anvil
                && !anvil.hasOutput() && anvil.workpiece() != null && anvil.workpiece().stage().quenched();
        return fitting ? FITTING_GLANCE : null;
    }

    /** The item the station's renderer shows, for its tooltip: nothing while it is being worked. */
    ItemStack itemShown(@Nullable Level level) {
        BlockEntity be = level == null ? null : level.getBlockEntity(pos);
        if (be instanceof SmithsAnvilBlockEntity anvil) return anvil.output();
        if (be instanceof SmithsGrindstoneBlockEntity stone) return stone.contact() == null ? stone.piece() : ItemStack.EMPTY;
        if (be instanceof SmithsForgeBlockEntity forge && forge.plan() != null) {
            return level.getRecipeManager().byKey(forge.plan()).map(recipe -> recipe.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
        }
        return ItemStack.EMPTY;
    }

    /** Whether a station of this kind uses the stack: the tools shown over the hotbar. */
    static boolean usable(WorkLeases.Station kind, ItemStack stack) {
        return switch (kind) {
            case FORGE, TROUGH -> stack.getItem() instanceof SmithingTongsItem;
            case ANVIL -> stack.getItem() instanceof SmithingTongsItem || stack.getItem() instanceof SmithingHammerItem;
            case GRINDSTONE -> false;
        };
    }

    // ------------------------------------------------------------------ input (from the work view's screen)

    boolean keyPressed(int key, int scanCode) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        if (WorkKeys.FOCUS.matches(key, scanCode)) {
            WorkView.leave();
            return true;
        }
        if (WorkKeys.HELP.matches(key, scanCode)) {
            help();
            return true;
        }
        // Over an item a recipe viewer's keys are its own, as over a slot, unless the key turns a piece over (R is both).
        ItemStack item = WorkView.ready() ? StationFocus.pointedItem() : ItemStack.EMPTY;
        if (!item.isEmpty() && !(WorkKeys.FLIP.matches(key, scanCode) && turnsOver(mc))
                && WorkViewClient.recipeKeys().press(item, InputConstants.getKey(key, scanCode))) return true;
        // Work keys come before anything else: the default action key (Space) is also the default jump key.
        if (workKey(mc, key, scanCode)) return true;
        for (int i = 0; i < 9; i++) {
            if (mc.options.keyHotbarSlots[i].matches(key, scanCode)) {
                mc.player.getInventory().selected = i;
                return true;
            }
        }
        // The chat keys leave the view and open the chat. It opens on the next frame, so the letter of the key press is not
        // typed into it.
        boolean command = mc.options.keyCommand.matches(key, scanCode);
        if (command || mc.options.keyChat.matches(key, scanCode)) {
            WorkView.leave();
            mc.tell(() -> {
                if (mc.screen == null && mc.player != null) mc.setScreen(new ChatScreen(command ? "/" : ""));
            });
            return true;
        }
        // Escape and the inventory key leave, the movement keys go over to a station beside this one: the screen's.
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
        // Acting waits for the camera: nothing is aimed through a camera still flying in or over.
        if (!WorkView.ready() && (act || options.keyUse.matches(key, scanCode) || WorkKeys.FLIP.matches(key, scanCode))) return true;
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

    /** A release of the action key ends a hold. */
    void keyReleased(int key, int scanCode) {
        if (isActKey(key, scanCode)) {
            actDown = false;
            release();
        }
    }

    /** A click on the station (the screen has taken clicks on the hotbar and the tools over it). */
    boolean mouseClicked(double x, double y, int button) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return false;
        boolean attack = mc.options.keyAttack.matchesMouse(button), use = mc.options.keyUse.matchesMouse(button);
        if (!attack && !use) return false;
        // Acting waits for the camera.
        if (!WorkView.ready()) return true;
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

    /** Each frame: a moved pointer aims, and while it aims the part under it is found again (the camera may still move). */
    void frame(double x, double y) {
        boolean moved = Double.isNaN(lastPointerX) || Math.abs(x - lastPointerX) > 0.5 || Math.abs(y - lastPointerY) > 0.5;
        lastPointerX = x;
        lastPointerY = y;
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

    void cycle(int direction) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<WorkTargets.Target> targets = WorkTargets.list(mc.level, pos, kind);
        if (targets.isEmpty()) return;
        pointerMoved = false;
        selected = Math.floorMod(selected + direction, targets.size());
        if (mc.getNarrator().isActive()) mc.getNarrator().sayNow(targets.get(selected).label());
    }

    // ------------------------------------------------------------------ actions

    @Nullable
    private static InteractionHand findTongsHand(boolean loaded) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SmithingTongsItem && WorkpieceCodec.isHolding(stack) == loaded) return hand;
        }
        return null;
    }

    @Nullable
    private static InteractionHand findPlaceableHolderHand() {
        InteractionHand tongs = findTongsHand(true);
        if (tongs != null) return tongs;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(ModItems.HOT_WORKPIECE.get()) && WorkpieceCodec.isHolding(stack)) return hand;
        }
        return null;
    }

    private void primary(@Nullable WorkTargets.Target t) {
        Minecraft mc = Minecraft.getInstance();
        if (t == null || mc.level == null) return;
        boolean hold = ClientConfig.get(ClientConfig.HOLD_TO_ACT);
        switch (t.kind()) {
            case BELLOWS -> WorkClient.send(pos, WorkAction.PUMP);
            case BILLET -> WorkClient.send(pos, WorkAction.TURN);
            case DRAW -> WorkClient.send(pos, WorkAction.DRAW, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
            case COMMIT -> WorkClient.send(pos, WorkAction.COMMIT, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
            case REST -> {
                boolean restOccupied = mc.level.getBlockEntity(pos) instanceof SmithsForgeBlockEntity forge && forge.restOccupied();
                InteractionHand emptyHand = findTongsHand(false);
                InteractionHand loadedHand = findTongsHand(true);
                if (restOccupied) {
                    if (emptyHand != null) WorkClient.send(pos, WorkAction.REST_TAKE, -1, 0F, 0F, WorkAction.handFlag(emptyHand));
                    else WorkClient.send(pos, WorkAction.REST_PLACE, -1, 0F, 0F, WorkAction.handFlag(loadedHand));
                } else {
                    if (loadedHand != null) WorkClient.send(pos, WorkAction.REST_PLACE, -1, 0F, 0F, WorkAction.handFlag(loadedHand));
                    else WorkClient.send(pos, WorkAction.REST_TAKE, -1, 0F, 0F, WorkAction.handFlag(emptyHand));
                }
            }
            // The pattern book opens over the work view and returns to it.
            case BOOK -> WorkClient.send(pos, WorkAction.BOOK, -1, 0F, 0F,
                    WorkAction.handFlag(findTongsHand(false) != null ? findTongsHand(false) : findTongsHand(true)));
            case OPERATION -> {
                int flags = WorkKeys.held(WorkKeys.HEAVY) ? WorkAction.HEAVY : 0;
                int seq = WorkClient.send(pos, WorkAction.STRIKE, t.index(), t.u(), t.v(), flags);
                if (seq >= 0) SceneTools.strike(pos, seq, t.world(), flags != 0);
            }
            case SOCKET -> WorkClient.send(pos, WorkAction.FIT, t.index(), t.u(), t.v(), 0);
            case OUTPUT -> WorkClient.send(pos, WorkAction.COLLECT);
            case PIECE -> WorkClient.send(pos, WorkAction.TAKE_PIECE, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
            case PLACE -> WorkClient.send(pos, WorkAction.PLACE_PIECE, -1, 0F, 0F, WorkAction.handFlag(findPlaceableHolderHand()));
            case WATER -> {
                boolean occupied = mc.level.getBlockEntity(pos) instanceof SmithsTroughBlockEntity trough && trough.occupied();
                if (occupied && (!hold || !lowered)) {
                    WorkClient.send(pos, WorkAction.LIFT, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
                    lowered = false;
                } else if (!occupied) {
                    WorkClient.send(pos, WorkAction.LOWER, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(true)));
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
                if (t != null && t.kind() == WorkTargets.Kind.BILLET) {
                    WorkClient.send(pos, WorkAction.DRAW, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
                } else if (t != null && t.kind() == WorkTargets.Kind.REST) {
                    WorkClient.send(pos, WorkAction.REST_TAKE, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
                }
            }
            case ANVIL -> WorkClient.send(pos, WorkAction.FLIP);
            case TROUGH -> {
                WorkClient.send(pos, WorkAction.LIFT, -1, 0F, 0F, WorkAction.handFlag(findTongsHand(false)));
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
