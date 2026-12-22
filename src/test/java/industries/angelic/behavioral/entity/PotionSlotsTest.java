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
}
