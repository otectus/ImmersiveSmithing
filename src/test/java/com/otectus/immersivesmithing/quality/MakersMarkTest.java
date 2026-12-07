package com.otectus.immersivesmithing.quality;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MakersMarkTest {

    @Test
    void sanitiseStripsFormattingAndCollapsesWhitespace() {
        assertEquals("", MakersMark.sanitise(null, 32));
        assertEquals("6Blade of lDawn", MakersMark.sanitise("  §6Blade\t  of\n §lDawn\u0007 ", 32));
        assertEquals("ABCDEFGHIJ", MakersMark.sanitise("ABCDEFGHIJKLMN", 10));
        assertEquals("A B", MakersMark.sanitise("   A    B   ", 5));
    }

    @Test
    void codecRoundTripsMakersMark() {
        MakersMark original = new MakersMark("Hephaestus", UUID.fromString("12345678-1234-5678-9abc-def012345678"), true);
        var encoded = MakersMark.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        MakersMark decoded = MakersMark.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(original, decoded);
    }
}
