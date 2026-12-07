package com.otectus.immersivesmithing.quality;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QualityDataTest {

    @Test
    void clampsScoresAndMapsQualityTiers() {
        QualityData low = new QualityData(-10, 34, false);
        assertEquals(0, low.forgeScore());
        assertEquals(34, low.anvilScore());
        assertEquals(SmithingQuality.CRUDE, low.durabilityQuality());
        assertEquals(SmithingQuality.CRUDE, low.efficacyQuality());
        assertEquals(SmithingQuality.CRUDE, low.quality());

        QualityData standard = new QualityData(35, 69, false);
        assertEquals(SmithingQuality.STANDARD, standard.durabilityQuality());
        assertEquals(SmithingQuality.STANDARD, standard.efficacyQuality());

        QualityData fine = new QualityData(70, 89, false);
        assertEquals(SmithingQuality.FINE, fine.durabilityQuality());
        assertEquals(SmithingQuality.FINE, fine.efficacyQuality());

        QualityData master = new QualityData(90, 150, false);
        assertEquals(100, master.anvilScore());
        assertEquals(SmithingQuality.MASTERWORK, master.overallScore() >= 90 ? SmithingQuality.MASTERWORK : master.quality());
        assertEquals(SmithingQuality.MASTERWORK, master.quality());

        QualityData faulty = new QualityData(100, 100, true);
        assertEquals(SmithingQuality.FAULTY, faulty.quality());
        assertEquals(SmithingQuality.FAULTY, faulty.durabilityQuality());
        assertEquals(SmithingQuality.FAULTY, faulty.efficacyQuality());
    }

    @Test
    void codecRoundTripsQualityData() {
        QualityData original = new QualityData(82, 91, true);
        var encoded = QualityData.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        QualityData decoded = QualityData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(original, decoded);
    }
}
