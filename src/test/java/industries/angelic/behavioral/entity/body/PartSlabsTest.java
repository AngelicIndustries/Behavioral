package industries.angelic.behavioral.entity.body;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.TreeMap;

import org.junit.Test;

public class PartSlabsTest {

    /** A beam a block square and {@code length} long along z from the origin, pitched nose up, its six faces. */
    private static double[][][] beam(double length, double pitchDegrees) {
        double p = Math.toRadians(pitchDegrees), c = Math.cos(p), s = Math.sin(p);
        double[][] corner = new double[8][];
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -.5 : .5, y = (i & 2) == 0 ? 0 : 1, z = (i & 4) == 0 ? 0 : length;
            // Nose up: its far end rises.
            corner[i] = new double[] { x, y * c + z * s, z * c - y * s };
        }
        int[][] faces = { { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 },
            { 1, 3, 7, 5 } };
        double[][][] out = new double[6][4][];
        for (int f = 0; f < 6; f++) for (int k = 0; k < 4; k++) out[f][k] = corner[faces[f][k]];
        return out;
    }

    private static TreeMap<Integer, double[]> slabs(double length, double pitch) {
        PartSlabs slabs = new PartSlabs(1, 1);
        slabs.part(0);
        for (double[][] face : beam(length, pitch)) for (double[] c : face) slabs.vertex(c[0], c[1], c[2]);
        return slabs.slabs(0);
    }

    @Test
    public void aLevelBeamIsASlabABlock() {
        TreeMap<Integer, double[]> slabs = slabs(4, 0);
        assertEquals(4, slabs.size());
        for (double[] box : slabs.values()) {
            assertEquals(0, box[1], 1e-9);
            assertEquals(1, box[4], 1e-9);
            assertEquals(1, box[5] - box[2], 1e-9);
        }
    }

    @Test
    public void aPitchedBeamIsAStaircaseOfShortBoxes() {
        TreeMap<Integer, double[]> slabs = slabs(4, 30);
        double whole = 4 * Math.sin(Math.toRadians(30)) + Math.cos(Math.toRadians(30));
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (double[] box : slabs.values()) {
            // A slab a block along: the beam's thickness, slanted, and its rise over the block.
            assertTrue(
                "slab " + (box[4] - box[1]) + " tall",
                box[4] - box[1] <= 1 / Math.cos(Math.toRadians(30)) + Math.tan(Math.toRadians(30)) + 1e-9);
            low = Math.min(low, box[1]);
            high = Math.max(high, box[4]);
        }
        // Together the slabs still reach as far up and down as the beam.
        assertEquals(0, low, 1e-9);
        assertEquals(whole, high, 1e-9);
        assertTrue(whole > 2.5);
    }

    @Test
    public void slabsAreFixedAlongTheBody() {
        PartSlabs slabs = new PartSlabs(1, 1);
        assertEquals(-1, slabs.slab(-.2));
        assertEquals(0, slabs.slab(0));
        assertEquals(2, slabs.slab(2.99));
    }
}
