package industries.angelic.behavioral.entity;

import static org.junit.Assert.*;

import java.util.Arrays;

import org.junit.Test;

public class PotionSlotsTest {

    @Test
    public void reportsAllCollisionsWithoutReassigningAnything() {
        String[] table = new String[256];
        PotionSlots slots = new PotionSlots("mm.cfg");
        for (int i = 113; i <= 116; i++) {
            table[i] = "other.effect." + i;
            slots.add("key" + i, i, 1, 127);
        }
        slots.add("valid", 127, 1, 127);
        String[] before = table.clone();
        String report = slots.conflicts(table);
        assertTrue(report.contains("mm.cfg"));
        for (int i = 113; i <= 116; i++) {
            assertTrue(report.contains("key" + i + "=" + i + " conflicts with other.effect." + i));
            assertTrue(report.contains("try is " + (239 - i) + "."));
        }
        assertArrayEquals(before, table);
        assertEquals(report, slots.conflicts(table));
    }

    @Test
    public void checksDuplicatesBoundsAndExhaustedRanges() {
        String[] table = new String[32];
        Arrays.fill(table, "taken");
        table[31] = null;
        PotionSlots slots = new PotionSlots("effects.cfg").add("first", 31, 0, 31);
        assertEquals("", slots.conflicts(table));
        String report = slots.add("second", 31, 0, 31)
            .add("bad", -1, 1, 127)
            .conflicts(table);
        assertTrue(report.contains("second=31 conflicts with first"));
        assertTrue(report.contains("bad=-1 is outside 1..31"));
        assertTrue(report.contains("No free ID in range"));
    }

    @Test
    public void extendedIdsUseTheActualRegistryAndPreserveLowerBounds() {
        String[] table = new String[65536];
        table[127] = "other.effect";
        PotionSlots slots = new PotionSlots("mm.cfg", true).add("fragility", 280, 1, 127)
            .add("eclipse", 281, 1, 127)
            .add("sunbird", 500, 0, 31)
            .add("oiled", 65535, 0, 255);
        assertEquals("", slots.conflicts(table));
        table[500] = "taken";
        String report = slots.add("duplicate", 280, 1, 127)
            .add("tooHigh", 65536, 1, 127)
            .add("zero", 0, 1, 127)
            .conflicts(table);
        assertTrue(report.contains("duplicate=280 conflicts with fragility"));
        assertTrue(report.contains("sunbird=500 conflicts with taken"));
        assertTrue(report.contains("tooHigh=65536 is outside 1..65535"));
        assertTrue(report.contains("zero=0 is outside 1..65535"));
        assertTrue(report.contains("try is 65534."));
        assertFalse(report.contains("try is 65535."));
        assertNull(table[280]);
    }

    @Test
    public void aLargeArrayAloneDoesNotEnableExtendedIds() {
        String[] table = new String[65536];
        String report = new PotionSlots("effects.cfg", false).add("fragility", 280, 1, 127)
            .add("eclipse", 281, 1, 127)
            .add("sunbird", 500, 0, 31)
            .add("oiled", 65535, 0, 255)
            .conflicts(table);
        assertTrue(report.contains("fragility=280 is outside 1..127"));
        assertTrue(report.contains("eclipse=281 is outside 1..127"));
        assertTrue(report.contains("sunbird=500 is outside 0..31"));
        assertTrue(report.contains("oiled=65535 is outside 0..255"));
        assertTrue(report.contains("EndlessIDs potion module"));
    }
}
