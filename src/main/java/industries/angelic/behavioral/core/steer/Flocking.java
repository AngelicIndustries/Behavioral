package industries.angelic.behavioral.core.steer;

/**
 * Couzin et al. (2002) "Collective memory and spatial sorting in animal groups": each animal keeps clear of
 * neighbours within the zone of repulsion, aligns with those in the zone of orientation and moves toward those in
 * the zone of attraction, and doesn't see behind it. The zone widths alone switch a group between a loose swarm,
 * a milling torus and parallel travel, so one primitive covers herds, schools and flocks by parameters. Immutable.
 */
public final class Flocking {

    private final double repulsion;
    private final double orientation;
    private final double attraction;
    private final double blindCos;

    /**
     * @param repulsion   zone of repulsion radius, blocks
     * @param orientation outer radius of the zone of orientation; equal to {@code repulsion} for none
     * @param attraction  outer radius of the zone of attraction
     * @param fieldOfView degrees the animal sees, 360 for all round; neighbours behind it are ignored
     */
    public Flocking(double repulsion, double orientation, double attraction, double fieldOfView) {
        if (repulsion <= 0 || orientation < repulsion || attraction < orientation) {
            throw new IllegalArgumentException("Need 0 < repulsion <= orientation <= attraction");
        }
        this.repulsion = repulsion;
        this.orientation = orientation;
        this.attraction = attraction;
        this.blindCos = Math.cos(Math.toRadians(fieldOfView / 2));
    }

    public double range() {
        return attraction;
    }

    /** One neighbour as the animal perceives it. */
    public interface Neighbours {

        int count();

        double x(int i);

        double y(int i);

        double z(int i);

        /** Its heading, a unit vector. */
        double hx(int i);

        double hy(int i);

        double hz(int i);
    }

    /**
     * The desired heading, a unit vector written into {@code out}, from the animal at (x, y, z) heading (hx, hy, hz).
     *
     * @return false when no neighbour is in range, so the animal keeps its own heading
     */
    public boolean desired(double x, double y, double z, double hx, double hy, double hz, Neighbours neighbours,
        double[] out) {
        double rx = 0;
        double ry = 0;
        double rz = 0;
        int repelled = 0;
        double ox = hx;
        double oy = hy;
        double oz = hz;
        int oriented = 0;
        double ax = 0;
        double ay = 0;
        double az = 0;
        int attracted = 0;
        for (int i = 0; i < neighbours.count(); i++) {
            double dx = neighbours.x(i) - x;
            double dy = neighbours.y(i) - y;
            double dz = neighbours.z(i) - z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance < 1e-9 || distance > attraction) {
                continue;
            }
            dx /= distance;
            dy /= distance;
            dz /= distance;
            if (distance < repulsion) {
                // Too close: always noticed, whatever the direction.
                rx -= dx;
                ry -= dy;
                rz -= dz;
                repelled++;
                continue;
            }
            if (dx * hx + dy * hy + dz * hz < blindCos) {
                continue;
            }
            if (distance < orientation) {
                ox += neighbours.hx(i);
                oy += neighbours.hy(i);
                oz += neighbours.hz(i);
                oriented++;
            } else {
                ax += dx;
                ay += dy;
                az += dz;
                attracted++;
            }
        }
        if (repelled > 0) {
            return normalise(rx, ry, rz, out);
        }
        if (oriented == 0 && attracted == 0) {
            return false;
        }
        if (oriented > 0 && attracted > 0) {
            double[] o = new double[3];
            double[] a = new double[3];
            boolean hasO = normalise(ox, oy, oz, o);
            boolean hasA = normalise(ax, ay, az, a);
            if (hasO && hasA) {
                return normalise((o[0] + a[0]) / 2, (o[1] + a[1]) / 2, (o[2] + a[2]) / 2, out);
            }
            return hasO ? normalise(o[0], o[1], o[2], out) : normalise(a[0], a[1], a[2], out);
        }
        return oriented > 0 ? normalise(ox, oy, oz, out) : normalise(ax, ay, az, out);
    }

    private static boolean normalise(double x, double y, double z, double[] out) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < 1e-9) {
            return false;
        }
        out[0] = x / length;
        out[1] = y / length;
        out[2] = z / length;
        return true;
    }
}
