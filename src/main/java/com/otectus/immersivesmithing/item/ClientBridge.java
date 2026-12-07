package com.otectus.immersivesmithing.item;

import java.util.function.IntConsumer;

/** Common-side callback bridge registered by client setup so common items never reference client classes directly. */
public final class ClientBridge {
    private static volatile IntConsumer openGuideHandler = chapter -> {};

    public static void setOpenGuideHandler(IntConsumer handler) {
        openGuideHandler = handler != null ? handler : chapter -> {};
    }

    public static void openGuide(int chapter) {
        openGuideHandler.accept(chapter);
    }

    private ClientBridge() {}
}
