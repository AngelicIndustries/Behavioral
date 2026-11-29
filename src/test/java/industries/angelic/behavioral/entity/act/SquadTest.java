package industries.angelic.behavioral.entity.act;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SquadTest {

    @Test
    public void slotsFormAWedgeBehindTheLeader() {
        double[] first = Squad.Formation.place(0, 2.0);
        double[] second = Squad.Formation.place(1, 2.0);
        double[] third = Squad.Formation.place(2, 2.0);
        // The first row flanks the leader one spacing back, one on each side.
        assertEquals(-2.0, first[1], 1e-9);
        assertEquals(-2.0, second[1], 1e-9);
        assertEquals(-first[0], second[0], 1e-9);
        // The next row is farther back and wider.
        assertEquals(-4.0, third[1], 1e-9);
        assertTrue(Math.abs(third[0]) > Math.abs(first[0]));
    }
}
