package com.otectus.immersivesmithing.client;

import com.otectus.immersivesmithing.client.guide.GuideNavigator;

/** Entry points called from common code through DistExecutor. */
public final class ClientHooks {

    /**
     * Opens the Smithing Guide (a Patchouli book since 1.3.1): a 1-based 1.3.0 chapter number opens that chapter's entry,
     * 0 or less opens the book where it was last left.
     */
    public static void openGuide(int chapter) {
        GuideNavigator.openChapter(chapter);
    }

    private ClientHooks() {}
}
