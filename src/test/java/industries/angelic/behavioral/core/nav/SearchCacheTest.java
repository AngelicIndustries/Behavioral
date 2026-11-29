package industries.angelic.behavioral.core.nav;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchCacheTest {

    /** Counts the lookups that reach the terrain behind the cache. */
    private static final class Counting implements Terrain {

        final Terrain terrain;
        long lookups;

        Counting(Terrain terrain) {
            this.terrain = terrain;
        }

        @Override
        public Cell cell(int x, int y, int z) {
            lookups++;
            return terrain.cell(x, y, z);
        }
    }

    @Test
    public void aSearchReadsEachCellOnce() {
        GridTerrain grid = new GridTerrain();
        // A walled-off goal, so the search runs to its node cap.
        grid.fill(-40, 64, 20, 40, 70, 20, Cell.SOLID);
        for (Mobility mobility : new Mobility[] { Ground.walker(), Ground.walker()
            .resized(1.4f, 2.9f) }) {
            Counting counting = new Counting(grid);
            PathSearch search = new PathSearch(
                counting,
                mobility,
                mobility.snap(counting, 0.5, 64, 0.5),
                Goal.near(0.5, 64, 30.5, 0.5),
                2000,
                32,
                1.2);
            search.run();
            assertEquals(2000, search.expanded());
            // Without the cache a two-wide body read about 300 cells per node, a walker about 60.
            assertTrue(
                "footprint " + mobility.footprint() + ": " + counting.lookups / search.expanded() + " reads per node",
                counting.lookups / search.expanded() <= 6);
        }
    }

    @Test
    public void theMapHoldsValuesWithoutBoxing() {
        LongByteMap map = new LongByteMap(4);
        for (int i = 0; i < 10000; i++) {
            map.put(Voxel.pack(i, i % 256, -i), i % 127);
        }
        assertEquals(10000, map.size());
        for (int i = 0; i < 10000; i++) {
            assertEquals(i % 127, map.get(Voxel.pack(i, i % 256, -i)));
        }
        assertEquals(-1, map.get(Voxel.pack(5, 6, 7)));
        map.put(Voxel.pack(0, 0, 0), 9);
        assertEquals(9, map.get(Voxel.pack(0, 0, 0)));
        assertEquals(10000, map.size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void valuesAreSmall() {
        new LongByteMap(4).put(1L, 127);
    }
}
