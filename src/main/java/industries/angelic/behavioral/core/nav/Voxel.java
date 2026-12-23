package industries.angelic.behavioral.core.nav;

/** Packs block coordinates into one long: 26 bits each for x and z, 12 for y. */
public final class Voxel {

    private static final long XZ_MASK = (1L << 26) - 1;
    private static final long Y_MASK = (1L << 12) - 1;

    private Voxel() {}

    public static long pack(int x, int y, int z) {
        return ((x & XZ_MASK) << 38) | ((z & XZ_MASK) << 12) | (y & Y_MASK);
    }

    public static int x(long packed) {
        return (int) (packed >> 38);
    }

    public static int y(long packed) {
        return (int) (packed << 52 >> 52);
    }

    public static int z(long packed) {
        return (int) (packed << 26 >> 38);
    }

    /** Spreads nearby positions over a hash table's low bits. */
    static int hash(long packed) {
        long h = packed * 0x9e3779b97f4a7c15L;
        return (int) (h >>> 32 ^ h >>> 48);
    }

    /** The cell holding a coordinate. */
    public static int block(double coordinate) {
        int i = (int) coordinate;
        return coordinate < i ? i - 1 : i;
    }
}
