package industries.angelic.behavioral.core.nav;

/** The world as navigation sees it. Implementations should cache, since searches ask for the same cells often. */
public interface Terrain {

    Cell cell(int x, int y, int z);

    /** Whether the sky is visible from this cell, for bodies that avoid the sun. */
    default boolean seesSky(int x, int y, int z) {
        return false;
    }

    /** The lowest and highest y a body can be at; outside them every cell is solid. */
    default int minY() {
        return 0;
    }

    default int maxY() {
        return 255;
    }
}
