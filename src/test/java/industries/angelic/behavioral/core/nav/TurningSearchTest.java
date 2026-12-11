package industries.angelic.behavioral.core.nav;

import static industries.angelic.behavioral.core.nav.GridTerrain.GROUND;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TurningSearchTest {

    private static final Ground WALKER = Ground.walker();

    private static TurningSearch search(Terrain terrain, Mobility mobility, double x, double z, float yaw, Goal goal,
        float goalYaw, double radius, boolean reverses, Footprint footprint) {
        TurningSearch search = new TurningSearch(
            terrain,
            mobility,
            x,
            GROUND,
            z,
            yaw,
            goal,
            goalYaw,
            radius,
            reverses,
            false,
            footprint,
            20000,
            64,
            1);
        search.run();
        return search;
    }

    /** Minecraft yaw facing +x. */
    private static final float EAST = -90;

    @Test
    public void itNeverTurnsTighterThanItsRadius() {
        GridTerrain terrain = new GridTerrain();
        // The goal behind it: it has to come round.
        TurningSearch search = search(
            terrain,
            WALKER,
            0.5,
            0.5,
            EAST,
            Goal.near(-6.5, GROUND, 0.5, 1),
            Float.NaN,
            4,
            false,
            null);
        assertEquals(PathSearch.State.FOUND, search.state());
        Path path = search.path();
        double maxTurn = Math.toDegrees(3.0 / 4) + 1;
        double widest = 0;
        for (int i = 1; i < path.length(); i++) {
            double turn = Math.abs(((path.yaw(i) - path.yaw(i - 1)) % 360 + 540) % 360 - 180);
            assertTrue("it turns " + turn + " degrees in a step", turn <= maxTurn);
            widest = Math.max(widest, Math.abs(path.centerZ(i) - 0.5));
        }
        // Coming round takes a loop as wide as its turning circle.
        assertTrue("its loop is only " + widest + " wide", widest >= 4);
    }

    @Test
    public void aDeadEndItCantTurnInIsOutOfReachUnlessItBacksUp() {
        // A dead-end corridor along +x, open from z -1 to 1, closed at x 12; the goal back at its mouth behind it.
        GridTerrain terrain = new GridTerrain().fill(-2, GROUND, -2, 13, GROUND + 1, -2, Cell.SOLID)
            .fill(-2, GROUND, 2, 13, GROUND + 1, 2, Cell.SOLID)
            .fill(12, GROUND, -1, 13, GROUND + 1, 1, Cell.SOLID)
            .fill(-2, GROUND, -1, -2, GROUND + 1, 1, Cell.SOLID);
        Goal mouth = Goal.near(0.5, GROUND, 0.5, 1);
        TurningSearch forward = search(terrain, WALKER, 10.5, 0.5, EAST, mouth, Float.NaN, 4, false, null);
        assertTrue(
            "it found a way round in a corridor too narrow to turn in",
            forward.state() != PathSearch.State.FOUND);
        TurningSearch astern = search(terrain, WALKER, 10.5, 0.5, EAST, mouth, Float.NaN, 4, true, null);
        assertEquals(PathSearch.State.FOUND, astern.state());
        // It backs out, still facing the dead end.
        Path path = astern.path();
        assertEquals(EAST, path.yaw(path.length() - 1), 30);
        assertTrue("it went ahead into the wall", path.astern(1));
    }

    @Test
    public void finsKeepItOutOfAChannelItsBodyFits() {
        // A channel seven wide along +x.
        GridTerrain terrain = new GridTerrain().fill(-12, GROUND, -5, 12, GROUND + 1, -4, Cell.SOLID)
            .fill(-12, GROUND, 4, 12, GROUND + 1, 5, Cell.SOLID);
        Footprint body = Footprint.of(3, 6, 1.5);
        assertTrue(body.fits(WALKER, terrain, 0.5, GROUND, 0.5, 0));
        // Fins five out to each side, from one to four blocks behind.
        assertTrue(
            !body.and(-1, 4, 5)
                .fits(WALKER, terrain, 0.5, GROUND, 0.5, 0));
        // Turned across the channel, the body itself doesn't fit.
        assertTrue(!body.fits(WALKER, terrain, 0.5, GROUND, 0.5, Math.PI / 2));
    }

    @Test
    public void itsFollowerDoesntSkipWhereThePathTurnsAstern() {
        // Ahead three blocks along +x, then back astern beside the way it came, still facing +x.
        double[] px = { 0.5, 2, 3.5, 2, 0.5 };
        double[] pz = { 0.5, 0.5, 0.5, 0.8, 1.1 };
        int[] py = { GROUND, GROUND, GROUND, GROUND, GROUND };
        double[] heading = new double[5];
        Path path = Path.ofPoses(px, py, pz, heading, 1, true);
        assertTrue(!path.astern(2) && path.astern(3) && path.astern(4));
        assertEquals(2, path.nextCusp(1));
        PathFollower follower = new PathFollower(path, WALKER, 0.9);
        GridTerrain terrain = new GridTerrain();
        follower.update(terrain, 0.5, GROUND, 0.5);
        // At the second pose, the fourth lies within reach too, but the third comes first.
        follower.update(terrain, 2, GROUND, 0.5);
        assertEquals(2, follower.index());
        // There, it goes on astern.
        follower.update(terrain, 3.5, GROUND, 0.5);
        assertTrue(follower.index() > 2);
    }

    @Test
    public void inADeadEndItCantLoopInItTurnsOnTheSpot() {
        // A dead-end corridor along +x, open from z -2 to 2, closed at x 12; the goal back at its mouth behind it.
        GridTerrain terrain = new GridTerrain().fill(-2, GROUND, -3, 13, GROUND + 1, -3, Cell.SOLID)
            .fill(-2, GROUND, 3, 13, GROUND + 1, 3, Cell.SOLID)
            .fill(12, GROUND, -2, 13, GROUND + 1, 2, Cell.SOLID)
            .fill(-2, GROUND, -2, -2, GROUND + 1, 2, Cell.SOLID);
        TurningSearch search = new TurningSearch(
            terrain,
            WALKER,
            10.5,
            GROUND,
            0.5,
            EAST,
            Goal.near(0.5, GROUND, 0.5, 1),
            Float.NaN,
            4,
            false,
            true,
            Footprint.of(1, 1, 0.5),
            20000,
            64,
            1);
        search.run();
        assertEquals(PathSearch.State.FOUND, search.state());
        Path path = search.path();
        boolean spun = false;
        for (int i = 1; i < path.length(); i++) {
            assertTrue("it backed up", !path.astern(i));
            spun |= path.spin(i);
        }
        assertTrue("it never turned on the spot", spun);
    }

    @Test
    public void itArrivesFacingTheWayAsked() {
        GridTerrain terrain = new GridTerrain();
        // Ten blocks ahead, but facing back the way it came.
        TurningSearch search = search(
            terrain,
            WALKER,
            0.5,
            0.5,
            EAST,
            Goal.near(10.5, GROUND, 0.5, 1.5),
            90,
            3,
            false,
            null);
        assertEquals(PathSearch.State.FOUND, search.state());
        Path path = search.path();
        float last = path.yaw(path.length() - 1);
        assertTrue("it ends facing " + last, Math.abs(((last - 90) % 360 + 540) % 360 - 180) <= 25);
    }

    @Test
    public void aLongBodyCantTakeACornerItsBoxCould() {
        // A corridor three wide along +x that turns a right angle toward +z at x 10.
        GridTerrain terrain = new GridTerrain().fill(-2, GROUND, -2, 12, GROUND + 1, 12, Cell.SOLID)
            .fill(-1, GROUND, -1, 11, GROUND + 1, 1, Cell.OPEN)
            .fill(9, GROUND, -1, 11, GROUND + 1, 11, Cell.OPEN);
        Goal end = Goal.near(10.5, GROUND, 10.5, 1);
        TurningSearch box = search(terrain, WALKER, 0.5, 0.5, EAST, end, Float.NaN, 1.5, false, null);
        assertEquals(PathSearch.State.FOUND, box.state());
        TurningSearch rigid = search(
            terrain,
            WALKER,
            0.5,
            0.5,
            EAST,
            end,
            Float.NaN,
            1.5,
            false,
            Footprint.of(3, 3, 1));
        assertTrue("a body six blocks long turned a corner three wide", rigid.state() != PathSearch.State.FOUND);
        assertNotNull(box.path());
    }
}
