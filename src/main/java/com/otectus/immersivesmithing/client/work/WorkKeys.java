package com.otectus.immersivesmithing.client.work;

import com.mojang.blaze3d.platform.InputConstants;
import com.otectus.immersivesmithing.client.StationNotices;
import com.otectus.immersivesmithing.client.station.StationFocus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Remappable station controls. Primary and secondary actions are the player's own attack and use bindings; these add the
 * focus key, keyboard part selection, turning the piece over and the heavy-blow modifier. Prompts always show the
 * player's actual bindings ({@link #name}).
 */
public final class WorkKeys {
    public static final String CATEGORY = "key.categories.immersive_smithing";

    /** Active while working in the focused work view or aiming directly at a smithing station in World view. */
    public static final IKeyConflictContext WORK_VIEW = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return StationFocus.active()
                    || (Minecraft.getInstance().screen == null && WorldViewInput.lookedAtStation() != null);
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };

    /** Active at a station (focused or looked-at) or while a smithing refusal notice is on screen, without global conflicts. */
    public static final IKeyConflictContext STATION_HELP = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return WORK_VIEW.isActive()
                    || (Minecraft.getInstance().screen == null && StationNotices.recentFailureKey() != null);
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == WORK_VIEW;
        }
    };

    public static final KeyMapping FOCUS = new KeyMapping("key.immersive_smithing.focus", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    public static final KeyMapping NEXT = new KeyMapping("key.immersive_smithing.next_part", WORK_VIEW,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT, CATEGORY);
    public static final KeyMapping PREVIOUS = new KeyMapping("key.immersive_smithing.previous_part", WORK_VIEW,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT, CATEGORY);
    public static final KeyMapping ACT = new KeyMapping("key.immersive_smithing.act", KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_SPACE, CATEGORY);
    public static final KeyMapping FLIP = new KeyMapping("key.immersive_smithing.flip", WORK_VIEW,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping HEAVY = new KeyMapping("key.immersive_smithing.heavy", WORK_VIEW,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);
    public static final KeyMapping CAMERA = new KeyMapping("key.immersive_smithing.camera_mode", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    /** Smithing help: the guide entry for what the player is doing at a station (also from a work view and its screens). */
    public static final KeyMapping HELP = new KeyMapping("key.immersive_smithing.help", STATION_HELP,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(FOCUS);
        event.register(NEXT);
        event.register(PREVIOUS);
        event.register(ACT);
        event.register(FLIP);
        event.register(HEAVY);
        event.register(CAMERA);
        event.register(HELP);
    }

    /** Whether a key mapping is physically held right now (works inside screens, where mappings do not update). */
    public static boolean held(KeyMapping mapping) {
        if (mapping.isUnbound()) return false;
        InputConstants.Key key = mapping.getKey();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        return key.getValue() > 0 && InputConstants.isKeyDown(window, key.getValue());
    }

    /** The binding's key name, for prompts. */
    public static Component name(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage();
    }

    private WorkKeys() {}
}
