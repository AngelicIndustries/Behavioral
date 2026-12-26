package industries.angelic.behavioral.core.nav;

import static industries.angelic.behavioral.core.nav.GridTerrain.GROUND;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PathSearchTest {

    private static final Ground WALKER = Ground.walker();

    private static PathSearch search(Terrain terrain, Mobility mobility, int sx, int sy, int sz, Goal goal) {
        long start = Voxel.pack(sx, sy, sz);
        PathSearch search = new PathSearch(terrain, mobility, start, goal, 5000, 32, 1.0);
        search.run();
        return search;
    }

    private static PathSearch walk(Terrain terrain, Mobility mobility, int tx, int ty, int tz) {
        return search(terrain, mobility, 0, GROUND, 0, Goal.near(tx + 0.5, ty, tz + 0.5, 0.5));
    }

    private static boolean visits(Path path, int x, int y, int z) {
        for (int i = 0; i < path.length(); i++) {
            if (path.x(i) == x && path.y(i) == y && path.z(i) == z) {
                return true;
            }
        }
        return false;
    }

    private static int maxY(Path path) {
        int max = Integer.MIN_VALUE;
        for (int i = 0; i < path.length(); i++) {
            max = Math.max(max, path.y(i));
        }
        return max;
    }

    @Test
    public void voxelsPackNegativeCoordinates() {
        long packed = Voxel.pack(-30_000_000, -5, 29_999_999);
        assertEquals(-30_000_000, Voxel.x(packed));
        assertEquals(-5, Voxel.y(packed));
        assertEquals(29_999_999, Voxel.z(packed));
        assertEquals(-1, Voxel.block(-0.5));
        assertEquals(0, Voxel.block(0.5));
    }

    @Test
    public void stopsAsNearAGoalOutOfRangeAsItCanGet() {
        PathSearch search = walk(new GridTerrain(), WALKER, 50, GROUND, 0);
        assertEquals(PathSearch.State.PARTIAL, search.state());
        assertTrue(
            "got to " + search.path(),
            search.path()
                .endX() >= 31);
        assertTrue("looked through " + search.expanded(), search.expanded() < 100);
    }

    @Test
    public void reachesAGoalAtTheEdgeOfItsRange() {
        assertEquals(PathSearch.State.FOUND, walk(new GridTerrain(), WALKER, 32, GROUND, 0).state());
        PathSearch corner = walk(new GridTerrain(), WALKER, 20, GROUND, 25);
        assertEquals("32.02 off, its near edge within range", PathSearch.State.FOUND, corner.state());
    }

    @Test
    public void aimsForTheGroundUnderAPointInTheAir() {
        assertEquals(GROUND, WALKER.settle(new GridTerrain(), 6.5, GROUND + 3.4, 0.5), 0);
        assertEquals("up out of the ground", GROUND, WALKER.settle(new GridTerrain(), 6.5, GROUND - 3, 0.5), 0);
        assertEquals(
            "a slab's height stays",
            GROUND + 0.4,
            WALKER.settle(new GridTerrain(), 6.5, GROUND + 0.4, 0.5),
            0);
    }

    @Test
    public void walksStraightAcrossFlatGround() {
        PathSearch search = walk(new GridTerrain(), WALKER, 10, GROUND, 0);
        assertEquals(PathSearch.State.FOUND, search.state());
        assertEquals(
            11,
            search.path()
                .length());
    }

    @Test
    public void walksDiagonallyWithoutCuttingCorners() {
        GridTerrain terrain = new GridTerrain();
        PathSearch open = walk(terrain, WALKER, 5, GROUND, 5);
        assertEquals(
            6,
            open.path()
                .length());
        // A pillar at the corner forces the path around it rather than through the gap between two diagonals.
        terrain.fill(1, GROUND, 0, 1, GROUND + 2, 0, Cell.SOLID)
            .fill(0, GROUND, 1, 0, GROUND + 2, 1, Cell.SOLID);
        PathSearch around = walk(terrain, WALKER, 1, GROUND, 1);
        assertTrue(
            around.path()
                .length() > 3);
    }

    @Test
    public void goesAroundAWall() {
        GridTerrain terrain = new GridTerrain().fill(5, GROUND, -5, 5, GROUND + 2, 5, Cell.SOLID);
        Path path = walk(terrain, WALKER, 10, GROUND, 0).path();
        assertTrue(path.isComplete());
        boolean around = false;
        for (int i = 0; i < path.length(); i++) {
            around |= Math.abs(path.z(i)) >= 6;
        }
        assertTrue("goes around the end of the wall", around);
    }

    @Test
    public void stepsUpOneBlockButNotTwo() {
        GridTerrain step = new GridTerrain().fill(5, GROUND, -40, 40, GROUND, 40, Cell.SOLID);
        Path up = walk(step, WALKER, 10, GROUND + 1, 0).path();
        assertTrue(up.isComplete());
        assertEquals(GROUND + 1, maxY(up));

        GridTerrain wall = new GridTerrain().fill(5, GROUND, -40, 40, GROUND + 1, 40, Cell.SOLID);
        PathSearch blocked = walk(wall, WALKER, 10, GROUND + 2, 0);
        assertNotEquals(PathSearch.State.FOUND, blocked.state());
    }

    @Test
    public void dropsAtMostMaxDrop() {
        // Start on a tower and walk off it.
        GridTerrain three = new GridTerrain().fill(-1, GROUND, -1, 1, GROUND + 2, 1, Cell.SOLID);
        PathSearch fromThree = search(three, WALKER, 0, GROUND + 3, 0, Goal.near(8.5, GROUND, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, fromThree.state());

        GridTerrain four = new GridTerrain().fill(-1, GROUND, -1, 1, GROUND + 3, 1, Cell.SOLID);
        PathSearch fromFour = search(four, WALKER, 0, GROUND + 4, 0, Goal.near(8.5, GROUND, 0.5, 0.5));
        assertNotEquals(PathSearch.State.FOUND, fromFour.state());
        PathSearch braver = search(four, WALKER.withMaxDrop(4), 0, GROUND + 4, 0, Goal.near(8.5, GROUND, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, braver.state());
    }

    @Test
    public void fencesCantBeSteppedOver() {
        GridTerrain fence = new GridTerrain().fill(5, GROUND, -40, 5, GROUND, 40, Cell.FENCE);
        assertNotEquals(PathSearch.State.FOUND, walk(fence, WALKER, 10, GROUND, 0).state());
        GridTerrain block = new GridTerrain().fill(5, GROUND, -40, 5, GROUND, 40, Cell.SOLID);
        assertEquals(PathSearch.State.FOUND, walk(block, WALKER, 10, GROUND, 0).state());
    }

    @Test
    public void doorsFollowVanillaRules() {
        GridTerrain closed = new GridTerrain().fill(5, GROUND, -40, 5, GROUND + 2, 40, Cell.SOLID)
            .fill(5, GROUND, 0, 5, GROUND + 1, 0, Cell.WOODEN_DOOR_CLOSED);
        assertNotEquals(PathSearch.State.FOUND, walk(closed, WALKER, 10, GROUND, 0).state());
        assertEquals(PathSearch.State.FOUND, walk(closed, WALKER.withDoors(true, true), 10, GROUND, 0).state());

        GridTerrain open = new GridTerrain().fill(5, GROUND, -40, 5, GROUND + 2, 40, Cell.SOLID)
            .fill(5, GROUND, 0, 5, GROUND + 1, 0, Cell.WOODEN_DOOR_OPEN);
        assertEquals(PathSearch.State.FOUND, walk(open, WALKER, 10, GROUND, 0).state());
        assertNotEquals(PathSearch.State.FOUND, walk(open, WALKER.withDoors(false, false), 10, GROUND, 0).state());
    }

    @Test
    public void swimsAcrossWaterUnlessItAvoidsIt() {
        GridTerrain river = new GridTerrain().fill(4, GROUND - 3, -40, 7, GROUND - 1, 40, Cell.WATER);
        PathSearch swims = walk(river, WALKER, 10, GROUND, 0);
        assertEquals(PathSearch.State.FOUND, swims.state());
        PathSearch avoids = walk(river, WALKER.avoidingWater(true), 10, GROUND, 0);
        assertNotEquals(PathSearch.State.FOUND, avoids.state());
    }

    @Test
    public void sinkersWalkDownToTheBottom() {
        GridTerrain pond = new GridTerrain().fill(4, GROUND - 5, -3, 9, GROUND - 1, 3, Cell.WATER);
        Goal bottom = Goal.near(6.5, GROUND - 5, 0.5, 0.5);
        Ground sinker = WALKER.sinking(true);
        PathSearch sinks = search(pond, sinker, 0, GROUND, 0, bottom);
        assertEquals(PathSearch.State.FOUND, sinks.state());
        Path path = sinks.path();
        for (int i = 0; i < path.length(); i++) {
            if (path.x(i) >= 4 && path.x(i) <= 9) {
                assertEquals("walks the floor, not the water", GROUND - 5, path.y(i));
            }
        }
        assertNotEquals(PathSearch.State.FOUND, search(pond, WALKER, 0, GROUND, 0, bottom).state());
        assertEquals("aims for the floor under the surface", GROUND - 5, sinker.settle(pond, 6.5, GROUND - 1, 0.5), 0);
        assertEquals(GROUND - 1, WALKER.settle(pond, 6.5, GROUND - 1, 0.5), 0);
        assertEquals("dry ground stays", GROUND, sinker.settle(pond, 0.5, GROUND, 0.5), 0);
    }

    @Test
    public void floatersKeepToTheSurface() {
        GridTerrain pond = new GridTerrain().fill(4, GROUND - 5, -3, 9, GROUND - 1, 3, Cell.WATER);
        assertFalse("not under water", WALKER.valid(pond, 6, GROUND - 3, 0));
        assertTrue("in the top of the water", WALKER.valid(pond, 6, GROUND - 1, 0));
        Path path = search(pond, WALKER, 6, GROUND - 1, 0, Goal.near(12.5, GROUND, 0.5, 0.5)).path();
        assertNotNull(path);
        for (int i = 0; i < path.length(); i++) {
            assertTrue("at the surface", path.y(i) >= GROUND - 1);
        }
    }

    @Test
    public void sinkersNeverSwimUp() {
        GridTerrain pond = new GridTerrain().fill(4, GROUND - 5, -3, 9, GROUND - 1, 3, Cell.WATER);
        Goal shore = Goal.near(0.5, GROUND, 0.5, 0.5);
        assertEquals(PathSearch.State.FOUND, search(pond, WALKER, 6, GROUND - 1, 0, shore).state());
        assertNotEquals(PathSearch.State.FOUND, search(pond, WALKER.sinking(true), 6, GROUND - 5, 0, shore).state());
        GridTerrain shallow = new GridTerrain().fill(4, GROUND - 1, -3, 9, GROUND - 1, 3, Cell.WATER);
        assertEquals(
            "steps out of a pond a block deep",
            PathSearch.State.FOUND,
            search(shallow, WALKER.sinking(true), 6, GROUND - 1, 0, shore).state());
    }

    @Test
    public void waterCostsMakeWalkersPreferABridge() {
        GridTerrain river = new GridTerrain().fill(4, GROUND - 3, -40, 7, GROUND - 1, 40, Cell.WATER)
            .fill(4, GROUND - 1, 6, 7, GROUND - 1, 6, Cell.SOLID);
        Path wet = walk(river, WALKER, 10, GROUND, 0).path();
        Path dry = walk(river, WALKER.withCosts(8, -1), 10, GROUND, 0).path();
        assertFalse(visits(wet, 5, GROUND, 6) && visits(wet, 6, GROUND, 6));
        assertTrue("crosses on the bridge", visits(dry, 5, GROUND, 6) || visits(dry, 6, GROUND, 6));
    }

    @Test
    public void wideBodiesNeedWideGaps() {
        GridTerrain gap1 = new GridTerrain().fill(5, GROUND, -40, 5, GROUND + 3, 40, Cell.OPEN)
            .fill(5, GROUND, -40, 5, GROUND + 3, -1, Cell.SOLID)
            .fill(5, GROUND, 1, 5, GROUND + 3, 40, Cell.SOLID);
        Ground wide = WALKER.sized(1.4f, 0.9f);
        assertEquals(2, wide.footprint());
        assertEquals(PathSearch.State.FOUND, walk(gap1, WALKER, 10, GROUND, 0).state());
        // Even footprints are centred on block corners, so the goal radius must reach one.
        Goal corner = Goal.near(10.5, GROUND, 0.5, 1.0);
        assertNotEquals(PathSearch.State.FOUND, search(gap1, wide, 0, GROUND, 0, corner).state());
        gap1.fill(5, GROUND, 1, 5, GROUND + 3, 1, Cell.OPEN);
        assertEquals(PathSearch.State.FOUND, search(gap1, wide, 0, GROUND, 0, corner).state());
    }

    @Test
    public void tallBodiesNeedHeadroom() {
        GridTerrain tunnel = new GridTerrain().fill(3, GROUND + 1, -40, 6, GROUND + 1, 40, Cell.SOLID);
        assertNotEquals(PathSearch.State.FOUND, walk(tunnel, WALKER, 10, GROUND, 0).state());
        Ground chicken = WALKER.sized(0.3f, 0.7f);
        assertEquals(1, chicken.height());
        assertEquals(PathSearch.State.FOUND, walk(tunnel, chicken, 10, GROUND, 0).state());
    }

    @Test
    public void neverStandsOverLava() {
        GridTerrain pit = new GridTerrain().fill(4, GROUND - 1, -1, 6, GROUND - 1, 1, Cell.LAVA);
        Path path = walk(pit, WALKER, 10, GROUND, 0).path();
        assertTrue(path.isComplete());
        for (int i = 0; i < path.length(); i++) {
            assertFalse(path.x(i) >= 4 && path.x(i) <= 6 && Math.abs(path.z(i)) <= 1);
        }
        assertTrue(visits(walk(pit, WALKER.lavaSafe(true), 10, GROUND, 0).path(), 5, GROUND, 0));
    }

    @Test
    public void fireIsAvoidedByDefault() {
        GridTerrain fire = new GridTerrain().fill(5, GROUND, -40, 5, GROUND, 40, Cell.DANGER);
        assertNotEquals(PathSearch.State.FOUND, walk(fire, WALKER, 10, GROUND, 0).state());
        assertEquals(PathSearch.State.FOUND, walk(fire, WALKER.withCosts(1, 4), 10, GROUND, 0).state());
    }

    @Test
    public void sunAvoidersStayInShade() {
        GridTerrain field = new GridTerrain().sunny()
            .shade(-3, -3, 3, 3);
        PathSearch shaded = search(field, WALKER.avoidingSky(true), 0, GROUND, 0, Goal.near(10.5, GROUND, 0.5, 0.5));
        assertEquals(PathSearch.State.PARTIAL, shaded.state());
        assertTrue(
            shaded.path()
                .endX() <= 3);

        PathSearch findShade = search(
            field,
            WALKER,
            10,
            GROUND,
            0,
            Goal.matching((x, y, z) -> !field.seesSky(Voxel.block(x), Voxel.block(y), Voxel.block(z))));
        assertEquals(PathSearch.State.FOUND, findShade.state());
        assertEquals(
            3,
            findShade.path()
                .endX());
    }

    @Test
    public void climbersGoUpWalls() {
        GridTerrain cliff = new GridTerrain().fill(5, GROUND, -40, 40, GROUND + 4, 40, Cell.SOLID);
        assertNotEquals(PathSearch.State.FOUND, walk(cliff, WALKER, 10, GROUND + 5, 0).state());
        PathSearch spider = search(
            cliff,
            WALKER.sized(1.4f, 0.9f)
                .climbing(false, true),
            0,
            GROUND,
            0,
            Goal.near(10.5, GROUND + 5, 0.5, 1.0));
        assertEquals(PathSearch.State.FOUND, spider.state());
    }

    @Test
    public void laddersCanBeClimbed() {
        GridTerrain cliff = new GridTerrain().fill(5, GROUND, -40, 40, GROUND + 4, 40, Cell.SOLID)
            .fill(4, GROUND, 0, 4, GROUND + 4, 0, Cell.CLIMBABLE);
        assertNotEquals(PathSearch.State.FOUND, walk(cliff, WALKER, 10, GROUND + 5, 0).state());
        assertEquals(PathSearch.State.FOUND, walk(cliff, WALKER.climbing(true, false), 10, GROUND + 5, 0).state());
    }

    @Test
    public void flyersGoOverWalls() {
        GridTerrain wall = new GridTerrain().fill(5, GROUND, -40, 5, GROUND + 6, 40, Cell.SOLID);
        Free bat = Free.flyer()
            .sized(0.5f, 0.9f);
        PathSearch search = search(wall, bat, 0, GROUND + 2, 0, Goal.near(10.5, GROUND + 2, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, search.state());
        assertTrue(maxY(search.path()) >= GROUND + 7);
        Path path = search.path();
        for (int i = 0; i < path.length(); i++) {
            assertEquals(Cell.OPEN, wall.cell(path.x(i), path.y(i), path.z(i)));
        }
    }

    @Test
    public void swimmersStayInWater() {
        GridTerrain lake = new GridTerrain().fill(-5, GROUND - 6, -5, 15, GROUND - 1, 5, Cell.WATER)
            .fill(5, GROUND - 6, -5, 5, GROUND - 2, 5, Cell.SOLID);
        Free fish = Free.swimmer()
            .sized(0.5f, 0.5f);
        PathSearch search = search(lake, fish, 0, GROUND - 4, 0, Goal.near(10.5, GROUND - 4, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, search.state());
        Path path = search.path();
        for (int i = 0; i < path.length(); i++) {
            assertEquals(Cell.WATER, lake.cell(path.x(i), path.y(i), path.z(i)));
        }
        assertEquals(GROUND - 1, maxY(path));
    }

    @Test
    public void amphibiansWalkAndSwim() {
        GridTerrain shore = new GridTerrain().fill(5, GROUND - 6, -40, 40, GROUND - 1, 40, Cell.WATER);
        Ground legs = WALKER.sized(0.9f, 0.4f);
        Free fins = Free.swimmer()
            .sized(0.9f, 0.4f);
        Mobility turtle = Either.of(legs, fins);
        PathSearch dive = search(shore, turtle, 0, GROUND, 0, Goal.near(10.5, GROUND - 5, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, dive.state());
        assertNotEquals(
            PathSearch.State.FOUND,
            search(shore, legs, 0, GROUND, 0, Goal.near(10.5, GROUND - 5, 0.5, 0.5)).state());
    }

    @Test
    public void tallAmphibiansLeaveAndEnterDeepWater() {
        // A pond three deep beside a bank. A swimmer three cells tall fits only on the bottom, while a walker that
        // size floats with its feet in the top layer or stands on the water: two and three blocks up.
        GridTerrain pond = new GridTerrain().fill(-12, GROUND - 3, -6, 0, GROUND - 1, 6, Cell.WATER);
        Mobility hippo = Either.of(
            WALKER.withCells(3, 3),
            Free.swimmer()
                .withCells(3, 3));
        PathSearch out = search(pond, hippo, -8, GROUND - 3, -1, Goal.near(8.5, GROUND, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, out.state());
        PathSearch in = search(pond, hippo, 8, GROUND, -1, Goal.near(-6.5, GROUND - 3, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, in.state());
    }

    @Test
    public void amphibiansDiveFromWhereTheyStandOnWater() {
        GridTerrain pond = new GridTerrain().fill(-12, GROUND - 4, -6, 0, GROUND - 1, 6, Cell.WATER);
        Mobility croc = Either.of(WALKER, Free.swimmer());
        PathSearch dive = search(pond, croc, 6, GROUND, 0, Goal.near(-5.5, GROUND - 4, 0.5, 0.5));
        assertEquals(PathSearch.State.FOUND, dive.state());
    }

    @Test
    public void slicedSearchMatchesOneShot() {
        GridTerrain maze = new GridTerrain().fill(3, GROUND, -6, 3, GROUND + 2, 6, Cell.SOLID)
            .fill(7, GROUND, -10, 7, GROUND + 2, 2, Cell.SOLID);
        Path whole = walk(maze, WALKER, 12, GROUND, 0).path();
        PathSearch sliced = new PathSearch(
            maze,
            WALKER,
            Voxel.pack(0, GROUND, 0),
            Goal.near(12.5, GROUND, 0.5, 0.5),
            5000,
            64,
            1.0);
        int slices = 0;
        while (sliced.step(10) == PathSearch.State.SEARCHING) {
            slices++;
        }
        assertTrue(slices > 1);
        assertEquals(
            whole.length(),
            sliced.path()
                .length());
        for (int i = 0; i < whole.length(); i++) {
            assertEquals(
                whole.x(i),
                sliced.path()
                    .x(i));
            assertEquals(
                whole.z(i),
                sliced.path()
                    .z(i));
        }
    }

    @Test
    public void fleeingEndsFarEnoughAway() {
        PathSearch flee = search(new GridTerrain(), WALKER, 0, GROUND, 0, Goal.awayFrom(-2.5, GROUND, 0.5, 12));
        assertEquals(PathSearch.State.FOUND, flee.state());
        Path path = flee.path();
        double dx = path.centerX(path.length() - 1) + 2.5;
        double dz = path.centerZ(path.length() - 1) - 0.5;
        assertTrue(Math.sqrt(dx * dx + dz * dz) >= 12);
    }

    @Test
    public void unreachableGoalsGiveTheClosestPartialPath() {
        GridTerrain box = new GridTerrain().fill(8, GROUND, -40, 8, GROUND + 3, 40, Cell.SOLID);
        PathSearch search = walk(box, WALKER, 12, GROUND, 0);
        assertEquals(PathSearch.State.PARTIAL, search.state());
        assertEquals(
            7,
            search.path()
                .endX());
        assertFalse(
            search.path()
                .isComplete());
    }

    @Test
    public void invalidStartsFail() {
        GridTerrain terrain = new GridTerrain();
        PathSearch search = new PathSearch(
            terrain,
            WALKER,
            Voxel.pack(0, GROUND - 3, 0),
            Goal.near(5, GROUND, 0, 1),
            100,
            32,
            1.0);
        assertEquals(PathSearch.State.FAILED, search.state());
        assertTrue(search.isDone());
        assertEquals(Long.MIN_VALUE, WALKER.snap(terrain, 0.5, GROUND - 20, 0.5));
        assertNotNull(walk(terrain, WALKER, 3, GROUND, 0).path());
    }

    @Test
    public void snapFindsTheFloorUnderAFloatingBody() {
        long node = WALKER.snap(new GridTerrain(), 0.5, GROUND + 0.9, 0.5);
        assertEquals(GROUND, Voxel.y(node));
    }

    @Test
    public void searchRangeIsLimited() {
        PathSearch far = search(new GridTerrain(), WALKER, 0, GROUND, 0, Goal.near(100.5, GROUND, 0.5, 0.5));
        assertEquals(PathSearch.State.PARTIAL, far.state());
        assertTrue(
            far.path()
                .endX() <= 32);
    }

    /**
     * A point floating just under the surface, at a block corner, is 0.9 above the floor of the top water cell, out of
     * a 3D mover's 0.87 slack measured as a sphere: the search burns its budget. Navigator's goal for 3D movers takes
     * the cell instead, and still ends at the point's own cell, not the one below, when the point is on a floor.
     */
    @Test
    public void swimmersReachAPointJustUnderTheSurface() {
        GridTerrain pool = new GridTerrain().fill(-20, 50, -20, 20, GROUND - 1, 20, Cell.WATER);
        PathSearch sphere = search(pool, Free.swimmer(), 0, 55, 0, Goal.near(10.0, GROUND - 0.1, 10.0, 0.87));
        assertEquals(PathSearch.State.PARTIAL, sphere.state());
        PathSearch cell = search(pool, Free.swimmer(), 0, 55, 0, Goal.inCell(10.0, GROUND - 0.1, 10.0, 0.87));
        assertEquals(PathSearch.State.FOUND, cell.state());
        assertTrue(cell.expanded() < 500);
        PathSearch floor = search(pool, Free.swimmer(), 0, 55, 0, Goal.inCell(10.5, GROUND - 1, 10.5, 0.87));
        assertEquals(PathSearch.State.FOUND, floor.state());
        Path path = floor.path();
        assertEquals(GROUND - 1, path.y(path.length() - 1));
    }
}
