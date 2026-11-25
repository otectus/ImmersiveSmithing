package com.otectus.immersivesmithing.packtest;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.ForgeHooksClient;

/**
 * Key and mouse input to a screen the way the game delivers it: Forge's screen event before the screen, the screen, then
 * Forge's event after it when the screen did not take it. A Diegesis station screen's input therefore reaches Immersive
 * Smithing's handlers first, exactly as a player's key press does.
 */
final class ScreenInput {

    static boolean press(Screen screen, int key) {
        if (ForgeHooksClient.onScreenKeyPressedPre(screen, key, 0, 0)) return true;
        if (screen.keyPressed(key, 0, 0)) return true;
        return ForgeHooksClient.onScreenKeyPressedPost(screen, key, 0, 0);
    }

    static boolean release(Screen screen, int key) {
        if (ForgeHooksClient.onScreenKeyReleasedPre(screen, key, 0, 0)) return true;
        if (screen.keyReleased(key, 0, 0)) return true;
        return ForgeHooksClient.onScreenKeyReleasedPost(screen, key, 0, 0);
    }

    static void tap(Screen screen, int key) {
        press(screen, key);
        release(screen, key);
    }

    static boolean click(Screen screen, double x, double y, int button) {
        if (ForgeHooksClient.onScreenMouseClickedPre(screen, x, y, button)) return true;
        return ForgeHooksClient.onScreenMouseClickedPost(screen, x, y, button, screen.mouseClicked(x, y, button));
    }

    static boolean unclick(Screen screen, double x, double y, int button) {
        if (ForgeHooksClient.onScreenMouseReleasedPre(screen, x, y, button)) return true;
        return ForgeHooksClient.onScreenMouseReleasedPost(screen, x, y, button, screen.mouseReleased(x, y, button));
    }

    /** The key a mapping is bound to, or {@code fallback} when it is unbound or on the mouse. */
    static int key(KeyMapping mapping, int fallback) {
        InputConstants.Key key = mapping.getKey();
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() > 0 ? key.getValue() : fallback;
    }

    private ScreenInput() {}
}
