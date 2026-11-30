package industries.angelic.behavioral.core.nav;

import static industries.angelic.behavioral.core.nav.GridTerrain.GROUND;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PathFollowerTest {

    /** A point body that moves straight toward its target at a fixed speed and never enters a solid cell. */
    private static final class PointBody {

        double x;
        double y;
        double z;

        PointBody(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        void stepToward(double tx, double ty, double tz, double speed) {
            double dx = tx - x;
            double dz = tz - z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > speed) {
                dx = dx / d * speed;
                dz = dz / d * speed;
            }
            x += dx;
            z += dz;
            y = ty;
        }
    }

    @Test
    public void followsAPathAroundAWall() {
        GridTerrain terrain = new GridTerrain().fill(5, GROUND, -5, 5, GROUND + 2, 5, Cell.SOLID);
        Ground walker = Ground.walker();
        PathSearch search = new PathSearch(
            terrain,
            walker,
            Voxel.pack(0, GROUND, 0),
            Goal.near(10.5, GROUND, 0.5, 0.5),
            5000,
            64,
            1.0);
        Path path = search.run() == PathSearch.State.FOUND ? search.path() : null;
        PathFollower follower = new PathFollower(path, walker, 0.6);
        PointBody body = new PointBody(0.5, GROUND, 0.5);
        int ticks = 0;
        int skipped = 0;
        int lastIndex = 0;
        while (follower.update(terrain, body.x, body.y, body.z)) {
            assertTrue("gave up", ++ticks < 400);
            skipped = Math.max(skipped, follower.index() - lastIndex);
            lastIndex = follower.index();
            body.stepToward(follower.targetX(), follower.targetY(), follower.targetZ(), 0.2);
            Cell cell = terrain.cell(Voxel.block(body.x), GROUND, Voxel.block(body.z));
            assertEquals("walked into the wall at " + body.x + ", " + body.z, Cell.OPEN, cell);
        }
        assertTrue(follower.isFinished());
        assertFalse(follower.isStuck());
        assertTrue("cut corners with straight lines", skipped > 1);
        assertEquals(10.5, body.x, 0.6);
        assertEquals(0.5, body.z, 0.6);
    }

    @Test
    public void wideBodiesGetToTheLastNode() {
        GridTerrain terrain = new GridTerrain();
        Ground wide = Ground.walker()
            .sized(1.45f, 0.9f);
        PathSearch search = new PathSearch(
            terrain,
            wide,
            Voxel.pack(0, GROUND, 0),
            Goal.near(6.5, GROUND, 0.5, 0.75),
            5000,
            64,
            1.0);
        assertEquals(PathSearch.State.FOUND, search.run());
        PathFollower follower = new PathFollower(search.path(), wide, 1.45);
        PointBody body = new PointBody(1.0, GROUND, 1.0);
        int ticks = 0;
        while (follower.update(terrain, body.x, body.y, body.z)) {
            assertTrue("gave up", ++ticks < 400);
            body.stepToward(follower.targetX(), follower.targetY(), follower.targetZ(), 0.2);
        }
        double end = Math.hypot(body.x - 6.5, body.z - 0.5);
        assertTrue("stopped " + end + " from the point", end < 0.75 + 0.5);
    }

    @Test
    public void noticesWhenTheBodyStopsMoving() {
        GridTerrain terrain = new GridTerrain();
        Ground walker = Ground.walker();
        PathSearch search = new PathSearch(
            terrain,
            walker,
            Voxel.pack(0, GROUND, 0),
            Goal.near(20.5, GROUND, 0.5, 0.5),
            5000,
            64,
            1.0);
        search.run();
        PathFollower follower = new PathFollower(search.path(), walker, 0.6).withStuckCheck(20, 1.0);
        int updates = 1;
        while (follower.update(terrain, 0.5, GROUND, 0.5)) {
            updates++;
        }
        assertTrue(follower.isStuck());
        assertEquals(20, updates);
    }
}
