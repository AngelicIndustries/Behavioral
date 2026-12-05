package industries.angelic.behavioral.core.nav;

/**
 * Where a search should end. Positions are the body's feet centre at a node. The estimate must not exceed the real
 * cost to reach the goal (one per block walked) for the search to find the shortest path.
 */
public interface Goal {

    boolean reached(double x, double y, double z);

    double estimate(double x, double y, double z);

    /** Within {@code radius} of a point. */
    static Goal near(double gx, double gy, double gz, double radius) {
        double r2 = radius * radius;
        return new Goal() {

            @Override
            public boolean reached(double x, double y, double z) {
                double dx = x - gx;
                double dy = y - gy;
                double dz = z - gz;
                return dx * dx + dy * dy + dz * dz <= r2;
            }

            @Override
            public double estimate(double x, double y, double z) {
                double dx = x - gx;
                double dy = y - gy;
                double dz = z - gz;
                return Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - radius);
            }
        };
    }

    /**
     * The cell a point is in, for bodies that move in three dimensions: within {@code radius} across, and a node's
     * floor at most a block below the point, since a node is its cell's floor. Half a block below counts too.
     */
    static Goal inCell(double gx, double gy, double gz, double radius) {
        double r2 = radius * radius;
        return new Goal() {

            @Override
            public boolean reached(double x, double y, double z) {
                double dx = x - gx;
                double dz = z - gz;
                double up = gy - y;
                return dx * dx + dz * dz <= r2 && up >= -0.5 && up < 1.0;
            }

            @Override
            public double estimate(double x, double y, double z) {
                double dx = x - gx;
                double dy = y - gy;
                double dz = z - gz;
                return Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - radius - 1.0);
            }
        };
    }

    /** At least {@code distance} from a point, for fleeing. */
    static Goal awayFrom(double fx, double fy, double fz, double distance) {
        return new Goal() {

            @Override
            public boolean reached(double x, double y, double z) {
                return distance(x, y, z) >= distance;
            }

            @Override
            public double estimate(double x, double y, double z) {
                return Math.max(0, distance - distance(x, y, z));
            }

            private double distance(double x, double y, double z) {
                double dx = x - fx;
                double dy = y - fy;
                double dz = z - fz;
                return Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
        };
    }

    /** The nearest node passing a test, such as a shaded or dry one. Searches outward evenly. */
    static Goal matching(PositionTest test) {
        return new Goal() {

            @Override
            public boolean reached(double x, double y, double z) {
                return test.test(x, y, z);
            }

            @Override
            public double estimate(double x, double y, double z) {
                return 0;
            }
        };
    }

    @FunctionalInterface
    interface PositionTest {

        boolean test(double x, double y, double z);
    }
}
