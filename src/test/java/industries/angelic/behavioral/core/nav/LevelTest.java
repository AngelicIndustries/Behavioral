package industries.angelic.behavioral.core.nav;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LevelTest {

    /** Water from 0 to 30 over a wide area, air above. */
    private static GridTerrain sea() {
        return new GridTerrain().fill(-40, 0, -40, 40, 30, 40, Cell.WATER)
            .fill(-40, 31, -40, 40, 40, 40, Cell.OPEN);
    }

    @Test
    public void headroomKeepsItUnderTheSurface() {
        Mobility deep = Level.of(Free.swimmer())
            .under(8);
        GridTerrain terrain = sea();
        assertTrue(deep.valid(terrain, 0, 21, 0));
        assertTrue(!deep.valid(terrain, 0, 23, 0));
    }

    @Test
    public void inWaterTooShallowForItsHeadroomItKeepsToTheBottom() {
        Mobility deep = Level.of(Free.swimmer())
            .under(8)
            .resized(6, 4);
        // A channel 10 deep: on its bed its box has 6 of water over it, not 8.
        GridTerrain terrain = new GridTerrain().fill(-40, 0, -40, 40, 9, 40, Cell.WATER)
            .fill(-40, 10, -40, 40, 20, 40, Cell.OPEN);
        assertTrue(deep.valid(terrain, 0, 0, 0));
        assertTrue(!deep.valid(terrain, 0, 2, 0));
        long start = deep.snap(terrain, 0.5, 4.5, 0.5);
        assertEquals(0, Voxel.y(start));
        TurningSearch search = new TurningSearch(
            terrain,
            deep,
            0.5,
            4.5,
            0.5,
            0,
            Goal.near(20.5, 0, 0.5, 3),
            Float.NaN,
            8,
            true,
            true,
            Footprint.of(3.4, 11.9, 3.6),
            600,
            40,
            1.2);
        search.run();
        assertEquals(PathSearch.State.FOUND, search.state());
    }

    @Test
    public void itRisesUpAStepInTheBedOntoTheShallowerBed() {
        Mobility deep = Level.of(Free.swimmer())
            .under(4)
            .resized(6, 9);
        // A lake 20 deep west of x 0, and a river bed 10 blocks higher east of it; the surface at 20.
        GridTerrain terrain = new GridTerrain().fill(-40, 0, -40, 0, 19, 40, Cell.WATER)
            .fill(1, 10, -40, 40, 19, 40, Cell.WATER)
            .fill(-40, 20, -40, 40, 30, 40, Cell.OPEN);
        // Out in the lake it keeps its depth; only against the step does it rise above it.
        assertTrue(deep.valid(terrain, -20, 5, 0));
        assertTrue(!deep.valid(terrain, -20, 8, 0));
        TurningSearch search = new TurningSearch(
            terrain,
            deep,
            -20.5,
            5.5,
            0.5,
            -90,
            Goal.near(15.5, 10, 0.5, 3),
            Float.NaN,
            8,
            true,
            true,
            Footprint.of(3.4, 11.9, 3.6),
            1500,
            40,
            1.2);
        search.run();
        assertEquals(PathSearch.State.FOUND, search.state());
    }

    @Test
    public void aGoalAboveItsDepthIsAimedAtItsDepth() {
        Mobility deep = Level.of(Free.swimmer())
            .under(8)
            .resized(6, 4);
        GridTerrain terrain = sea();
        // Its box 5 cells tall with 8 over it, in water to the top of 30: no higher than 18.
        assertEquals(18, deep.settle(terrain, 20.5, 21.5, 0.5), 0);
        assertEquals(12.5, deep.settle(terrain, 20.5, 12.5, 0.5), 0);
        TurningSearch search = new TurningSearch(
            terrain,
            deep,
            0.5,
            18,
            0.5,
            0,
            Goal.inCell(20.5, deep.settle(terrain, 20.5, 21.5, 0.5), 0.5, 1.5),
            Float.NaN,
            8,
            true,
            true,
            Footprint.of(3.4, 11.9, 3.6),
            600,
            40,
            1.2);
        search.run();
        assertEquals(PathSearch.State.FOUND, search.state());
    }

    @Test
    public void aboveItsDepthItStartsWhereItSinksTo() {
        Mobility deep = Level.of(Free.swimmer())
            .under(8)
            .resized(6, 4);
        GridTerrain terrain = sea();
        for (double y : new double[] { 19.5, 21.7, 24.5 }) {
            long start = deep.snap(terrain, 0.5, y, 0.5);
            assertTrue(
                "no start from " + y,
                start != Long.MIN_VALUE && deep.valid(terrain, Voxel.x(start), Voxel.y(start), Voxel.z(start)));
            TurningSearch search = new TurningSearch(
                terrain,
                deep,
                0.5,
                y,
                0.5,
                0,
                Goal.near(20.5, 18, 0.5, 3),
                Float.NaN,
                8,
                true,
                true,
                Footprint.of(3.4, 11.9, 3.6),
                600,
                40,
                1.2);
            search.run();
            assertEquals("from " + y, PathSearch.State.FOUND, search.state());
        }
    }
}
