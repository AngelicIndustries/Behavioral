package industries.angelic.behavioral.core.nav;

import static industries.angelic.behavioral.core.nav.GridTerrain.GROUND;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RoomyTest {

    /** A corridor along +x, open from z -3 to 3, walled at z -4 and 4. */
    private static GridTerrain corridor() {
        return new GridTerrain().fill(-5, GROUND, -4, 40, GROUND + 1, -4, Cell.SOLID)
            .fill(-5, GROUND, 4, 40, GROUND + 1, 4, Cell.SOLID);
    }

    @Test
    public void roomIsTheWayToTheNearestWall() {
        Roomy roomy = Roomy.of(Ground.walker(), 3, 0, 1);
        GridTerrain terrain = corridor();
        assertEquals(3, roomy.room(terrain, 0, GROUND, 0));
        assertEquals(1, roomy.room(terrain, 0, GROUND, 2));
        assertEquals(0, roomy.room(terrain, 0, GROUND, 3));
    }

    @Test
    public void aMinimumKeepsThePathOffTheWalls() {
        Roomy roomy = Roomy.of(Ground.walker(), 3, 2, 1);
        GridTerrain terrain = corridor();
        assertTrue(roomy.valid(terrain, 0, GROUND, 1));
        assertTrue(!roomy.valid(terrain, 0, GROUND, 2));
    }

    @Test
    public void pathsKeepToTheMiddle() {
        GridTerrain terrain = corridor();
        Goal goal = Goal.near(30.5, GROUND, 2.5, 0.5);
        PathSearch plain = new PathSearch(terrain, Ground.walker(), Voxel.pack(0, GROUND, 2), goal, 5000, 64, 1);
        PathSearch roomy = new PathSearch(
            terrain,
            Roomy.of(Ground.walker(), 3, 0, 1),
            Voxel.pack(0, GROUND, 2),
            goal,
            5000,
            64,
            1);
        plain.run();
        roomy.run();
        Path a = plain.path(), b = roomy.path();
        // Halfway along, the plain path still hugs the wall it started by; the roomy one has moved to the middle.
        assertEquals(2, a.z(a.length() / 2));
        assertTrue("the roomy path stays at z " + b.z(b.length() / 2), Math.abs(b.z(b.length() / 2)) < 2);
    }
}
