package industries.angelic.behavioral.core.nav;

import java.util.Arrays;

/**
 * The rigid part of a long body seen from above, for planning: one or more rectangles along its heading, each reaching
 * so far ahead of the body's position and so far behind it, and so far to either side, e.g. a head and body, and the
 * fins out from them. A pose fits where its mobility can be in every cell under the rectangles' outlines, at the
 * bottom and top of the body: the pose's configuration-space test (Lozano-Perez 1983), cut down to what a wall
 * reaching in from the side crosses, as the body's own box is checked cell by cell; a lone block wholly inside a
 * rectangle and outside the box is missed. Tails and other parts that trail the body's path are left out, as they
 * follow wherever it goes. Immutable.
 */
public final class Footprint {

    private static final double STEP = 1.0;

    /** Per rectangle: blocks ahead (negative for one starting behind the body's position), behind, and to each side. */
    private final double[][] boxes;

    private Footprint(double[][] boxes) {
        this.boxes = boxes;
    }

    /** Blocks ahead of the body's position, behind it and to either side. */
    public static Footprint of(double ahead, double behind, double halfWidth) {
        return new Footprint(new double[0][]).and(ahead, behind, halfWidth);
    }

    /**
     * The same footprint with another rectangle, e.g. fins: {@code ahead} is negative for one that starts behind the
     * body's position, {@code behind} negative for one that ends ahead of it.
     */
    public Footprint and(double ahead, double behind, double halfWidth) {
        if (ahead + behind <= 0 || halfWidth <= 0) {
            throw new IllegalArgumentException("A footprint's rectangle has a length and a width");
        }
        double[][] more = Arrays.copyOf(boxes, boxes.length + 1);
        more[boxes.length] = new double[] { ahead, behind, halfWidth };
        return new Footprint(more);
    }

    /** How far its farthest corner is from the body's position: within that of every wall, any heading fits. */
    public double radius() {
        double radius = 0;
        for (double[] box : boxes) {
            double reach = Math.max(Math.abs(box[0]), Math.abs(box[1]));
            radius = Math.max(radius, Math.sqrt(reach * reach + box[2] * box[2]));
        }
        return radius;
    }

    /**
     * Whether the rectangles fit with the body's position at (x, y, z), its feet's height, facing a heading in radians
     * measured as {@link TurningSearch} does: 0 along +x, turning toward +z.
     */
    public boolean fits(Mobility mobility, Terrain terrain, double x, int y, double z, double heading) {
        return blocked(mobility, terrain, x, y, z, heading, 1) == 0;
    }

    /**
     * How many points of the rectangles' outlines are in blocks with the body posed so, counting up to {@code most}:
     * how far it is in them, for a body that starts in blocks and may move only no further in.
     */
    public int blocked(Mobility mobility, Terrain terrain, double x, int y, double z, double heading, int most) {
        double fx = Math.cos(heading);
        double fz = Math.sin(heading);
        int top = y + mobility.height() - 1;
        int blocked = 0;
        for (double[] box : boxes) {
            double front = box[0], back = -box[1], side = box[2];
            int along = (int) Math.ceil((front - back) / STEP);
            int across = (int) Math.ceil(2 * side / STEP);
            // Both long sides, then both ends.
            for (int i = 0; i <= along && blocked < most; i++) {
                double a = back + (front - back) * i / along;
                blocked += clear(mobility, terrain, x, z, fx, fz, a, -side, y, top) ? 0 : 1;
                blocked += clear(mobility, terrain, x, z, fx, fz, a, side, y, top) ? 0 : 1;
            }
            for (int j = 1; j < across && blocked < most; j++) {
                double s = -side + 2 * side * j / across;
                blocked += clear(mobility, terrain, x, z, fx, fz, back, s, y, top) ? 0 : 1;
                blocked += clear(mobility, terrain, x, z, fx, fz, front, s, y, top) ? 0 : 1;
            }
        }
        return Math.min(blocked, most);
    }

    /** Whether the cell {@code a} ahead and {@code s} to the side is clear at the body's bottom and top. */
    private static boolean clear(Mobility mobility, Terrain terrain, double x, double z, double fx, double fz, double a,
        double s, int bottom, int top) {
        int cx = Voxel.block(x + fx * a - fz * s);
        int cz = Voxel.block(z + fz * a + fx * s);
        return mobility.passable(terrain.cell(cx, bottom, cz)) && mobility.passable(terrain.cell(cx, top, cz));
    }
}
