package industries.angelic.behavioral.core.nav;

/** A path search run in slices: over cells, as {@link PathSearch}, or over poses, as {@link TurningSearch}. */
public interface Search {

    PathSearch.State state();

    default boolean isDone() {
        return state() != PathSearch.State.SEARCHING;
    }

    /** The result once done, or null if it failed. */
    Path path();

    /** Whether any previously observed cell has changed since it was inspected. */
    default boolean terrainChanged(Terrain current) {
        return false;
    }

    /** Nodes expanded so far. */
    int expanded();

    /** Expands up to {@code budget} nodes. */
    PathSearch.State step(int budget);

    /** Runs to the end. */
    PathSearch.State run();
}
