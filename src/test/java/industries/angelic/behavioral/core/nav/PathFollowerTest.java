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

    /**
     * A body 0.6 wide that walks toward its target, can't enter solid cells, and climbs 0.2 a step up a wall it walks
     * into, as a spider does.
     */
    private static final class ClimbingBody {

        double x;
        double y;
        double z;

        ClimbingBody(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        private static boolean free(GridTerrain terrain, double x, double y, double z) {
            for (double cx : new double[] { x - 0.3, x + 0.3 })
                for (double cz : new double[] { z - 0.3, z + 0.3 }) for (double cy : new double[] { y + 0.01, y + 0.9 })
                    if (terrain.cell(Voxel.block(cx), Voxel.block(cy), Voxel.block(cz)) == Cell.SOLID) return false;
            return true;
        }

        void stepToward(GridTerrain terrain, double tx, double tz, double speed) {
            double dx = tx - x;
            double dz = tz - z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > speed) {
                dx = dx / d * speed;
                dz = dz / d * speed;
            }
            boolean blocked = false;
            if (free(terrain, x + dx, y, z)) x += dx;
            else blocked = true;
            if (free(terrain, x, y, z + dz)) z += dz;
            else blocked = true;
            if (blocked) y += 0.2;
            else while (free(terrain, x, y - 0.2, z)) y -= 0.2;
            y = Math.round(y * 5) / 5.0;
        }
    }

    @Test
    public void wallClimbersWalkIntoTheWallsTheyClimb() {
        GridTerrain terrain = new GridTerrain().fill(3, GROUND, -5, 3, GROUND + 3, 5, Cell.SOLID);
        Ground climber = Ground.walker()
            .climbing(false, true);
        PathSearch search = new PathSearch(
            terrain,
            climber,
            Voxel.pack(0, GROUND, 0),
            Goal.near(3.5, GROUND + 4, 0.5, 0.5),
            5000,
            64,
            1.0);
        assertEquals(PathSearch.State.FOUND, search.run());
        PathFollower follower = new PathFollower(search.path(), climber, 0.6);
        ClimbingBody body = new ClimbingBody(0.5, GROUND, 0.5);
        int ticks = 0;
        while (follower.update(terrain, body.x, body.y, body.z)) {
            assertTrue("gave up", ++ticks < 400);
            body.stepToward(terrain, follower.targetX(), follower.targetZ(), 0.2);
        }
        assertFalse("stood under the wall", follower.isStuck());
        assertEquals(GROUND + 4, body.y, 1e-6);
        assertEquals(3.5, body.x, 0.6);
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
    public void backingAwayFromAPoseDoesNotBuyAnotherInterval() {
        GridTerrain terrain = new GridTerrain();
        Path path = Path.ofPoses(
            new double[] { 0, 8 },
            new int[] { GROUND, GROUND },
            new double[] { 0, 0 },
            new double[] { 0, 0 },
            1,
            true);
        PathFollower follower = new PathFollower(path, Ground.walker(), .9).withStuckCheck(20, 1);
        for (int tick = 0; tick < 19; tick++) assertTrue(follower.update(terrain, -tick * .1, GROUND, 0, -90));
        assertFalse(follower.update(terrain, -1.9, GROUND, 0, -90));
        assertTrue(follower.isStuck());
    }

    @Test
    public void turningInPlaceMakesProgressButDriftingWithoutTurningDoesNot() {
        GridTerrain terrain = new GridTerrain();
        Path path = Path.ofPoses(
            new double[] { 0, 0 },
            new int[] { GROUND, GROUND },
            new double[] { 0, 0 },
            new double[] { 0, Math.PI / 2 },
            1,
            true);
        PathFollower follower = new PathFollower(path, Ground.walker(), .9).withStuckCheck(20, 1);
        for (int tick = 0; tick < 20; tick++) assertTrue(follower.update(terrain, 0, GROUND, 0, -90 + tick));
        for (int tick = 1; tick <= 20 && !follower.isStuck(); tick++)
            follower.update(terrain, tick * .1, GROUND, 0, -71);
        assertTrue(follower.isStuck());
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
