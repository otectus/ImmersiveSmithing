package com.otectus.immersivesmithing.client.presentation.geo;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import org.jetbrains.annotations.Nullable;

/**
 * Who holds the tool being drawn, for the jaws' grip timing: the living entity whose render is in progress (third person,
 * the local player's first person) and the arm the display context names. Station rigs (the trough's tongs, the forge's
 * tongs at the billet) set a fixed grip instead. Render thread only; nothing here persists between frames except through
 * {@link ToolJaws}' bounded record.
 */
public final class ToolRenderContext {
    @Nullable
    private static LivingEntity entity;
    /** Degrees each lever opens while a station rig draws the tongs; NaN when no rig is drawing. */
    private static float rigOpening = Float.NaN;

    public static void beginEntity(LivingEntity living) {
        entity = living;
    }

    public static void endEntity(LivingEntity living) {
        if (entity == living) entity = null;
    }

    @Nullable
    static LivingEntity entity() {
        return entity;
    }

    /** The hand of the entity being drawn that a display context shows, or null (inventory, ground, frame). */
    @Nullable
    static InteractionHand hand(ItemDisplayContext context) {
        LivingEntity living = entity;
        if (living == null) return null;
        HumanoidArm arm = switch (context) {
            case THIRD_PERSON_RIGHT_HAND, FIRST_PERSON_RIGHT_HAND -> HumanoidArm.RIGHT;
            case THIRD_PERSON_LEFT_HAND, FIRST_PERSON_LEFT_HAND -> HumanoidArm.LEFT;
            default -> null;
        };
        if (arm == null) return null;
        return arm == living.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    /** Draws a station rig's tongs: the jaws held at a fixed opening (degrees per lever, 0 = closed on the work). */
    public static void withRig(float opening, Runnable draw) {
        float before = rigOpening;
        rigOpening = opening;
        try {
            draw.run();
        } finally {
            rigOpening = before;
        }
    }

    static float rigOpening() {
        return rigOpening;
    }

    private ToolRenderContext() {}
}
