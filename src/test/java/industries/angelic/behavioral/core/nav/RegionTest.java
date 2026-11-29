package industries.angelic.behavioral.core.nav;

import static industries.angelic.behavioral.core.nav.GridTerrain.GROUND;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RegionTest {

    @Test
    public void restrictedPathsStayInTheArena() {
        GridTerrain terrain = new GridTerrain().fill(0, GROUND, -3, 0, GROUND + 2, 3, Cell.SOLID);
        Region arena = Region.cylinder(0, 0, 6, 0, 255);
        Mobility kept = Restricted.to(Ground.walker(), arena);
        PathSearch search = new PathSearch(
            terrain,
            kept,
            Voxel.pack(-3, GROUND, 0),
            Goal.near(3.5, GROUND, 0.5, 0.5),
            5000,
            32,
            1.0);
        assertEquals(PathSearch.State.FOUND, search.run());
        Path path = search.path();
        for (int i = 0; i < path.length(); i++) {
            assertTrue(arena.contains(path.centerX(i), path.centerY(i), path.centerZ(i)));
        }
        // A goal outside the arena can only be approached, never reached.
        PathSearch outside = new PathSearch(
            terrain,
            kept,
            Voxel.pack(-3, GROUND, 0),
            Goal.near(12.5, GROUND, 0.5, 0.5),
            5000,
            32,
            1.0);
        assertNotEquals(PathSearch.State.FOUND, outside.run());
    }

    @Test
    public void aBodyOutsideCanStillComeBack() {
        Region arena = Region.box(-5, 0, -5, 5, 255, 5);
        PathSearch search = new PathSearch(
            new GridTerrain(),
            Restricted.to(Ground.walker(), arena),
            Voxel.pack(12, GROUND, 0),
            Goal.near(0.5, GROUND, 0.5, 0.5),
            5000,
            32,
            1.0);
        assertEquals(PathSearch.State.FOUND, search.run());
    }
}
