package com.otectus.immersivesmithing.item;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientBridgeTest {
    @Test
    void registersDispatchesAndResetsHandlerSafely() {
        try {
            assertDoesNotThrow(() -> ClientBridge.openGuide(1));

            AtomicInteger openedChapter = new AtomicInteger(-1);
            ClientBridge.setOpenGuideHandler(openedChapter::set);
            ClientBridge.openGuide(4);
            assertEquals(4, openedChapter.get());

            ClientBridge.openGuide(0);
            assertEquals(0, openedChapter.get());

            ClientBridge.setOpenGuideHandler(null);
            assertDoesNotThrow(() -> ClientBridge.openGuide(2));
            assertEquals(0, openedChapter.get());
        } finally {
            ClientBridge.setOpenGuideHandler(chapter -> {});
        }
    }
}
