package industries.angelic.behavioral.core.nav;

/**
 * A part of the world a body is kept to: a boss's arena, a territory, a pen. Tested on the body's feet centre.
 * Combine with {@link #and} and {@link #or}.
 */
@FunctionalInterface
public interface Region {

    boolean contains(double x, double y, double z);

    static Region sphere(double cx, double cy, double cz, double radius) {
        double r2 = radius * radius;
        return (x, y, z) -> (x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz) <= r2;
    }

    /** A vertical cylinder, like vanilla's home area but with a height range. */
    static Region cylinder(double cx, double cz, double radius, double minY, double maxY) {
        double r2 = radius * radius;
        return (x, y, z) -> y >= minY && y <= maxY && (x - cx) * (x - cx) + (z - cz) * (z - cz) <= r2;
    }

    static Region box(double x1, double y1, double z1, double x2, double y2, double z2) {
        double minX = Math.min(x1, x2);
        double minY = Math.min(y1, y2);
        double minZ = Math.min(z1, z2);
        double maxX = Math.max(x1, x2);
        double maxY = Math.max(y1, y2);
        double maxZ = Math.max(z1, z2);
        return (x, y, z) -> x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    default Region and(Region other) {
        return (x, y, z) -> contains(x, y, z) && other.contains(x, y, z);
    }

    default Region or(Region other) {
        return (x, y, z) -> contains(x, y, z) || other.contains(x, y, z);
    }
}
