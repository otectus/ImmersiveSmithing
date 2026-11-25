package com.otectus.immersivesmithing.client.compat.ponder;

import com.otectus.immersivesmithing.client.guide.GuideNavigator;
import com.otectus.immersivesmithing.guide.Lessons;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderTag;
import net.createmod.ponder.foundation.ui.AbstractPonderScreen;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The only way Smithing opens a tutorial: the lesson's primary item and its hidden lesson tag, through Ponder's own
 * {@code PonderUI.of(item, tag)}, which starts at the first of the item's scenes carrying that tag.
 *
 * <p>Ponder opens its screen on the next frame ({@code ScreenOpener} defers it), so a lesson is only followed once its
 * screen has actually appeared. From then on, closing Ponder to the world brings the guide back at the page the lesson was
 * opened from; Ponder's own back button (which returns to the book directly) cancels that. A lesson whose screen never
 * appears is given up after {@link #OPEN_WAIT_TICKS}.</p>
 */
final class PonderNavigation implements GuideNavigator.TutorialLauncher {
    private static final int OPEN_WAIT_TICKS = 40;

    private enum State { IDLE, OPENING, WATCHING }

    private State state = State.IDLE;
    private int waited;

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public boolean open(Lessons lesson) {
        ResourceLocation component = SmithingPonderPlugin.primary(lesson);
        PonderTag tag = PonderIndex.getTagAccess().getRegisteredTag(lesson.tagId());
        if (tag == null || !PonderIndex.getSceneAccess().doScenesExistForId(component)) return false;
        ScreenOpener.transitionTo(PonderUI.of(new ItemStack(SmithingPonderPlugin.item(component)), tag));
        state = State.OPENING;
        waited = 0;
        return true;
    }

    @Override
    public void tick() {
        if (state == State.IDLE) return;
        Minecraft mc = Minecraft.getInstance();
        boolean ponder = mc.screen instanceof AbstractPonderScreen;
        if (state == State.OPENING) {
            if (ponder) state = State.WATCHING;
            else if (++waited > OPEN_WAIT_TICKS) {
                state = State.IDLE;
                GuideNavigator.bookOpened(); // nothing to come back from
            }
            return;
        }
        if (ponder) return;
        state = State.IDLE;
        if (mc.screen == null) GuideNavigator.tutorialClosed();
        else GuideNavigator.bookOpened();
    }

    /** Whether a lesson opened from the guide is on screen, or about to be (the client pack test). */
    boolean watching() {
        return state != State.IDLE;
    }
}
