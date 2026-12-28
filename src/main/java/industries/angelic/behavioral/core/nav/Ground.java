package industries.angelic.behavioral.core.nav;

/**
 * Walking, with vanilla 1.7.10's reachability rules: a node is valid where the body fits and stands on something.
 * The body steps up one block where it has headroom, but never onto a fence or trapdoor; it drops at most
 * {@link #maxDrop()} blocks; it floats at the surface of water unless it avoids water or sinks. Unlike vanilla it also
 * moves diagonally
 * (without cutting corners) and charges for water and danger. Optionally it climbs ladders and walls, the way
 * vanilla spiders climb whatever they bump into. Immutable; the {@code with} methods return copies.
 */
public final class Ground implements Mobility {

    private static final double DIAGONAL = Math.sqrt(2);
    private static final double STEP_UP_EXTRA = 0.5;
    private static final double DROP_EXTRA_PER_BLOCK = 0.1;
    private static final int[][] ORTHOGONAL = { { 0, 1 }, { -1, 0 }, { 1, 0 }, { 0, -1 } };
    private static final int[][] DIAGONALS = { { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };

    private final int footprint;
    private final int height;
    private final int maxDrop;
    private final boolean avoidWater;
    private final boolean enterDoors;
    private final boolean passClosedDoors;
    private final boolean lavaSafe;
    private final boolean climbsLadders;
    private final boolean climbsWalls;
    private final boolean railsAllowed;
    private final boolean avoidSky;
    private final double waterCost;
    /** The last size asked for: bodies of one size share one instance, and with it what a cache knows of it. */
    private Ground resized;
    private final double dangerCost;
    private final boolean sinks;

    private Ground(int footprint, int height, int maxDrop, boolean avoidWater, boolean enterDoors,
        boolean passClosedDoors, boolean lavaSafe, boolean climbsLadders, boolean climbsWalls, boolean railsAllowed,
        boolean avoidSky, double waterCost, double dangerCost, boolean sinks) {
        if (footprint < 1 || height < 1 || maxDrop < 0) {
            throw new IllegalArgumentException("Footprint and height must be positive, drops non-negative");
        }
        this.footprint = footprint;
        this.height = height;
        this.maxDrop = maxDrop;
        this.avoidWater = avoidWater;
        this.enterDoors = enterDoors;
        this.passClosedDoors = passClosedDoors;
        this.lavaSafe = lavaSafe;
        this.climbsLadders = climbsLadders;
        this.climbsWalls = climbsWalls;
        this.railsAllowed = railsAllowed;
        this.avoidSky = avoidSky;
        this.waterCost = waterCost;
        this.dangerCost = dangerCost;
        this.sinks = sinks;
    }

    /** A 1x2 walker with vanilla's defaults: drops 3, swims, walks through open doors, avoids fire. */
    public static Ground walker() {
        return new Ground(1, 2, 3, false, true, false, false, false, false, false, false, 1.0, -1.0, false);
    }

    /** Footprint and height in cells, from the body's size in blocks, the way vanilla sizes path points. */
    public static int cells(float blocks) {
        return Math.max(1, (int) Math.floor(blocks + 1.0f));
    }

    public Ground sized(float width, float bodyHeight) {
        return withCells(cells(width), cells(bodyHeight));
    }

    @Override
    public Ground resized(float width, float bodyHeight) {
        return sized(width, bodyHeight);
    }

    public Ground withCells(int footprint, int height) {
        Ground last = resized;
        if (last != null && last.footprint == footprint && last.height == height) {
            return last;
        }
        return resized = new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    public Ground withMaxDrop(int blocks) {
        return new Ground(
            footprint,
            height,
            blocks,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    public Ground avoidingWater(boolean avoid) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoid,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    /** Vanilla's {@code setEnterDoors} (open wooden doors) and {@code setBreakDoors} (closed ones too). */
    public Ground withDoors(boolean enterOpen, boolean passClosed) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterOpen,
            passClosed,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    /** Whether it walks on and through lava as on ground, as striders do. */
    public boolean isLavaSafe() {
        return lavaSafe;
    }

    public Ground lavaSafe(boolean safe) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            safe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    public Ground climbing(boolean ladders, boolean walls) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            ladders,
            walls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    public Ground withRails(boolean allowed) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            allowed,
            avoidSky,
            waterCost,
            dangerCost,
            sinks);
    }

    /** Treats every node that sees the sky as blocked. Vanilla only does this for bodies starting in shade. */
    public Ground avoidingSky(boolean avoid) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoid,
            waterCost,
            dangerCost,
            sinks);
    }

    /**
     * For a body that sinks and walks along the bottom, as crabs and lobsters do: water is room to walk through, never
     * something to stand on or swim up, and drops through water have no limit.
     */
    public Ground sinking(boolean sink) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            waterCost,
            dangerCost,
            sink);
    }

    /**
     * @param water  cost multiplier for a step in or on water, 1 like vanilla
     * @param danger extra cost for a step into fire and the like, or negative to never enter
     */
    public Ground withCosts(double water, double danger) {
        return new Ground(
            footprint,
            height,
            maxDrop,
            avoidWater,
            enterDoors,
            passClosedDoors,
            lavaSafe,
            climbsLadders,
            climbsWalls,
            railsAllowed,
            avoidSky,
            water,
            danger,
            sinks);
    }

    @Override
    public int footprint() {
        return footprint;
    }

    @Override
    public int height() {
        return height;
    }

    public int maxDrop() {
        return maxDrop;
    }

    /** Whether paths go through closed wooden doors, for a body that opens or breaks them. */
    public boolean passesClosedDoors() {
        return enterDoors && passClosedDoors;
    }

    @Override
    public boolean climbsWalls() {
        return climbsWalls;
    }

    public boolean avoidsWater() {
        return avoidWater;
    }

    public boolean sinks() {
        return sinks;
    }

    public boolean avoidsSky() {
        return avoidSky;
    }

    @Override
    public boolean threeDimensional() {
        return false;
    }

    @Override
    public boolean passable(Cell cell) {
        switch (cell) {
            case OPEN:
            case CLIMBABLE:
                return true;
            case WOODEN_DOOR_OPEN:
                return enterDoors;
            case WOODEN_DOOR_CLOSED:
                return enterDoors && passClosedDoors;
            case WATER:
                return !avoidWater;
            case LAVA:
                return lavaSafe;
            case DANGER:
                return dangerCost >= 0;
            case RAIL:
                return railsAllowed;
            default:
                return false;
        }
    }

    /** Whether the body fits at the node, ignoring support. */
    public boolean fits(Terrain terrain, int x, int y, int z) {
        if (terrain instanceof SearchCache) {
            // One memo per position: bits 0-1 whether the body fits (0 unknown, 1 no, 2 yes), bits 2-4 its support.
            SearchCache cache = (SearchCache) terrain;
            int memo = Math.max(0, cache.recall(this, x, y, z));
            if ((memo & 3) != 0) {
                return (memo & 3) == 2;
            }
            boolean fits = checkFits(terrain, x, y, z);
            cache.remember(this, x, y, z, memo | (fits ? 2 : 1));
            return fits;
        }
        return checkFits(terrain, x, y, z);
    }

    private boolean checkFits(Terrain terrain, int x, int y, int z) {
        if (y < terrain.minY() || y + height - 1 > terrain.maxY()) {
            return false;
        }
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                for (int j = y; j < y + height; j++) {
                    if (!passable(terrain.cell(i, j, k))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** What holds the body up at a node it fits in, if anything. */
    private Support support(Terrain terrain, int x, int y, int z) {
        if (terrain instanceof SearchCache) {
            SearchCache cache = (SearchCache) terrain;
            int memo = Math.max(0, cache.recall(this, x, y, z));
            if (memo >> 2 != 0) {
                return SUPPORTS[(memo >> 2) - 1];
            }
            Support support = checkSupport(terrain, x, y, z);
            cache.remember(this, x, y, z, memo | (support.ordinal() + 1) << 2);
            return support;
        }
        return checkSupport(terrain, x, y, z);
    }

    private Support checkSupport(Terrain terrain, int x, int y, int z) {
        boolean floor = false;
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                Cell feet = terrain.cell(i, y, k);
                if (feet.isLiquid() && !(sinks && feet == Cell.WATER)) {
                    // A floating body rides at the surface: with water over its feet it would rise, so it is never
                    // deeper, and a path along the bottom would have it circle points straight below it.
                    if (feet == Cell.WATER && terrain.cell(i, y + 1, k) == Cell.WATER) {
                        return Support.NONE;
                    }
                    return Support.LIQUID;
                }
                Cell below = terrain.cell(i, y - 1, k);
                switch (below) {
                    case SOLID:
                    case TRAPDOOR:
                        floor = true;
                        break;
                    case WATER:
                        if (!avoidWater && !sinks) {
                            floor = true;
                        }
                        break;
                    case LAVA:
                        if (!lavaSafe) {
                            return Support.NONE;
                        }
                        floor = true;
                        break;
                    default:
                        break;
                }
            }
        }
        if (floor) {
            return Support.FLOOR;
        }
        return canClimb(terrain, x, y, z) ? Support.CLIMB : Support.NONE;
    }

    /** Whether the body touches a ladder or, for wall climbers, a wall. */
    private boolean canClimb(Terrain terrain, int x, int y, int z) {
        if (!climbsLadders && !climbsWalls) {
            return false;
        }
        for (int j = y; j < y + height; j++) {
            for (int i = x; i < x + footprint; i++) {
                for (int k = z; k < z + footprint; k++) {
                    if (climbsLadders && terrain.cell(i, j, k) == Cell.CLIMBABLE) {
                        return true;
                    }
                }
            }
            if (climbsWalls && touchesWall(terrain, x, j, z)) {
                return true;
            }
        }
        return false;
    }

    private boolean touchesWall(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            if (terrain.cell(i, y, z - 1) == Cell.SOLID || terrain.cell(i, y, z + footprint) == Cell.SOLID) {
                return true;
            }
        }
        for (int k = z; k < z + footprint; k++) {
            if (terrain.cell(x - 1, y, k) == Cell.SOLID || terrain.cell(x + footprint, y, k) == Cell.SOLID) {
                return true;
            }
        }
        return false;
    }

    private boolean exposed(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                if (terrain.seesSky(i, y, k)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * As vanilla's {@code getPathablePosY}: a body that floats starts its path at the surface of the water it is in.
     * No cell under the surface holds it, so from three or more blocks down the search would find no start.
     */
    @Override
    public long snap(Terrain terrain, double x, double y, double z) {
        long start = Mobility.super.snap(terrain, x, y, z);
        if (start != Long.MIN_VALUE || sinks) {
            return start;
        }
        int cx = Voxel.block(x - footprint / 2.0 + 0.5);
        int cz = Voxel.block(z - footprint / 2.0 + 0.5);
        for (int cy = Voxel.block(y + 0.5), top = cy + 16; cy < top && terrain.cell(cx, cy, cz) == Cell.WATER; cy++) {
            if (valid(terrain, cx, cy, cz)) {
                return Voxel.pack(cx, cy, cz);
            }
        }
        return start;
    }

    @Override
    public boolean valid(Terrain terrain, int x, int y, int z) {
        return fits(terrain, x, y, z) && support(terrain, x, y, z) != Support.NONE
            && !(avoidSky && exposed(terrain, x, y, z));
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        Support here = support(terrain, x, y, z);
        for (int[] d : ORTHOGONAL) {
            step(terrain, x, y, z, d[0], d[1], 1.0, true, out);
        }
        for (int[] d : DIAGONALS) {
            if (fits(terrain, x + d[0], y, z) && fits(terrain, x, y, z + d[1])) {
                step(terrain, x, y, z, d[0], d[1], DIAGONAL, false, out);
            }
        }
        // Swim up through water, climb up or down ladders and walls.
        boolean climbs = canClimb(terrain, x, y, z);
        if ((here == Support.LIQUID || climbs) && valid(terrain, x, y + 1, z)) {
            out.add(x, y + 1, z, here == Support.LIQUID ? waterCost : 1.0);
        }
        if (climbs && valid(terrain, x, y - 1, z) && support(terrain, x, y - 1, z) == Support.CLIMB) {
            out.add(x, y - 1, z, 1.0);
        }
    }

    private void step(Terrain terrain, int x, int y, int z, int dx, int dz, double length, boolean mayStepUp,
        Neighbors out) {
        int nx = x + dx;
        int nz = z + dz;
        if (fits(terrain, nx, y, nz)) {
            int limit = maxDrop;
            for (int drop = 0; drop <= limit; drop++) {
                int ny = y - drop;
                if (sinks && feetWet(terrain, nx, ny, nz)) {
                    // Sinking through water hurts nothing.
                    limit = Math.max(limit, drop + 1);
                }
                if (drop > 0 && !fits(terrain, nx, ny, nz)) {
                    return;
                }
                Support support = support(terrain, nx, ny, nz);
                if (support != Support.NONE) {
                    if (!(avoidSky && exposed(terrain, nx, ny, nz))) {
                        out.add(nx, ny, nz, cost(terrain, nx, ny, nz, length + drop * DROP_EXTRA_PER_BLOCK, support));
                    }
                    return;
                }
                if (ny - 1 < terrain.minY()) {
                    return;
                }
            }
            return;
        }
        if (mayStepUp && !blocksStepUp(terrain, nx, y, nz)
            && fits(terrain, x, y + 1, z)
            && valid(terrain, nx, y + 1, nz)) {
            out.add(
                nx,
                y + 1,
                nz,
                cost(terrain, nx, y + 1, nz, length + STEP_UP_EXTRA, support(terrain, nx, y + 1, nz)));
        }
    }

    /** Fences and closed trapdoors can't be stepped onto, as in vanilla. */
    private boolean blocksStepUp(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                Cell cell = terrain.cell(i, y, k);
                if (cell == Cell.FENCE || cell == Cell.TRAPDOOR) {
                    return true;
                }
            }
        }
        return false;
    }

    private double cost(Terrain terrain, int x, int y, int z, double base, Support support) {
        double cost = base;
        if (waterCost != 1.0 && wet(terrain, x, y, z, support)) {
            cost *= waterCost;
        }
        return dangerCost > 0 && danger(terrain, x, y, z) ? cost + dangerCost : cost;
    }

    private boolean danger(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                for (int j = y; j < y + height; j++) {
                    if (terrain.cell(i, j, k) == Cell.DANGER) return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean costsExtra(Terrain terrain, int x, int y, int z) {
        return waterCost > 1.0 && wet(terrain, x, y, z, support(terrain, x, y, z))
            || dangerCost > 0 && danger(terrain, x, y, z);
    }

    /** How far up or down from a point in the air or the ground a walker looks for somewhere to stand. */
    private static final int SETTLE = 7;

    /**
     * A sinking body aims for the floor under water it is sent into. Others aim for the nearest height they can stand
     * at, as for a player in mid-jump: no search reaches a goal in the air, but spends its whole budget on it.
     */
    @Override
    public double settle(Terrain terrain, double x, double y, double z) {
        if (!sinks) {
            int cx = Voxel.block(x - footprint / 2.0 + 0.5);
            int cy = Voxel.block(y + 0.5);
            int cz = Voxel.block(z - footprint / 2.0 + 0.5);
            for (int d = 0; d <= SETTLE; d++) {
                if (valid(terrain, cx, cy - d, cz)) {
                    return d == 0 ? y : cy - d;
                }
                if (d > 0 && valid(terrain, cx, cy + d, cz)) {
                    return cy + d;
                }
            }
            return y;
        }
        int bx = Voxel.block(x);
        int by = Voxel.block(y);
        int bz = Voxel.block(z);
        int floor = by;
        while (floor > terrain.minY() && terrain.cell(bx, floor, bz) == Cell.WATER
            && terrain.cell(bx, floor - 1, bz) == Cell.WATER) {
            floor--;
        }
        return floor == by ? y : floor;
    }

    /** Whether a step to the node is a step in or on water. */
    private boolean wet(Terrain terrain, int x, int y, int z, Support support) {
        return support == Support.LIQUID || wetBelow(terrain, x, y, z) || sinks && feetWet(terrain, x, y, z);
    }

    /** A floating walker can reach a node in the top water layer by standing on its surface. */
    boolean canStandOnWater(Terrain terrain, int x, int y, int z) {
        return !sinks && !avoidWater && feetWet(terrain, x, y, z) && valid(terrain, x, y + 1, z);
    }

    private boolean feetWet(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                if (terrain.cell(i, y, k) == Cell.WATER) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean wetBelow(Terrain terrain, int x, int y, int z) {
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                if (terrain.cell(i, y - 1, k) == Cell.WATER) {
                    return true;
                }
            }
        }
        return false;
    }

    private enum Support {
        NONE,
        FLOOR,
        LIQUID,
        CLIMB
    }

    private static final Support[] SUPPORTS = Support.values();
}
