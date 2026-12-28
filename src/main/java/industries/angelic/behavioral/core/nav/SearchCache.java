package industries.angelic.behavioral.core.nav;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A terrain for the length of one search: remembers every cell it was asked about, and lets a mobility remember
 * what it worked out about a position, such as whether a body fits there, since a search asks the same of a position
 * from each of its neighbours. Assumes the world doesn't change during the search.
 */
public final class SearchCache implements Terrain {

    private static final Cell[] CELLS = Cell.values();

    private final Terrain terrain;
    private final LongByteMap cells = new LongByteMap(128);
    private final Map<Object, LongByteMap> memos = new IdentityHashMap<>();
    private Map<SearchCache, Boolean> comparisons;
    private Object lastOwner;
    private LongByteMap lastMemo;

    private SearchCache(Terrain terrain) {
        this.terrain = terrain;
    }

    /** The terrain with a cache in front, or itself if it already has one. */
    public static SearchCache of(Terrain terrain) {
        return terrain instanceof SearchCache ? (SearchCache) terrain : new SearchCache(terrain);
    }

    /**
     * A failed search can miss an opening in cells it already inspected. Compare the shared snapshot only once
     * per fresh terrain, so a crowd finishing together does not reread the same search area for every body.
     * Keep the reference on the new cache: the old one can be in use for many more ticks.
     */
    boolean differsFrom(SearchCache earlier) {
        if (earlier == this) return false;
        if (comparisons == null) comparisons = new WeakHashMap<>();
        return comparisons.computeIfAbsent(
            earlier,
            old -> old.cells.differs(key -> cell(Voxel.x(key), Voxel.y(key), Voxel.z(key)).ordinal()));
    }

    @Override
    public Cell cell(int x, int y, int z) {
        long key = Voxel.pack(x, y, z);
        int known = cells.get(key);
        if (known >= 0) {
            return CELLS[known];
        }
        Cell cell = terrain.cell(x, y, z);
        cells.put(key, cell.ordinal());
        return cell;
    }

    @Override
    public boolean seesSky(int x, int y, int z) {
        return terrain.seesSky(x, y, z);
    }

    @Override
    public int minY() {
        return terrain.minY();
    }

    @Override
    public int maxY() {
        return terrain.maxY();
    }

    /** What {@code owner} remembered for the position, or -1. Owners keep their own memos, by identity. */
    public int recall(Object owner, int x, int y, int z) {
        LongByteMap memo = memo(owner, false);
        return memo == null ? -1 : memo.get(Voxel.pack(x, y, z));
    }

    /** Remembers a value from 0 to 126 that {@code owner} worked out for the position. */
    public void remember(Object owner, int x, int y, int z, int value) {
        memo(owner, true).put(Voxel.pack(x, y, z), value);
    }

    private LongByteMap memo(Object owner, boolean create) {
        if (owner != lastOwner) {
            LongByteMap memo = memos.get(owner);
            if (memo == null) {
                if (!create) {
                    return null;
                }
                memo = new LongByteMap(64);
                memos.put(owner, memo);
            }
            lastOwner = owner;
            lastMemo = memo;
        }
        return lastMemo;
    }
}
