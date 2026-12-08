package industries.angelic.behavioral.core.nav;

/**
 * A mobility kept inside a {@link Region}: nodes outside it are invalid, so every path stays in. A body already
 * outside can still path back in, since the start node is exempt.
 */
public final class Restricted implements Mobility {

    private final Mobility inner;
    private final Region region;

    private Restricted(Mobility inner, Region region) {
        this.inner = inner;
        this.region = region;
    }

    public static Mobility to(Mobility inner, Region region) {
        return new Restricted(inner, region);
    }

    private boolean inside(int x, int y, int z) {
        return region.contains(x + inner.footprint() / 2.0, y, z + inner.footprint() / 2.0);
    }

    @Override
    public int footprint() {
        return inner.footprint();
    }

    @Override
    public int height() {
        return inner.height();
    }

    @Override
    public boolean climbsWalls() {
        return inner.climbsWalls();
    }

    @Override
    public boolean climbsFreely() {
        return inner.climbsFreely();
    }

    @Override
    public boolean costsExtra(Terrain terrain, int x, int y, int z) {
        return inner.costsExtra(terrain, x, y, z);
    }

    @Override
    public double settle(Terrain terrain, double x, double y, double z) {
        return inner.settle(terrain, x, y, z);
    }

    @Override
    public boolean valid(Terrain terrain, int x, int y, int z) {
        return inner.valid(terrain, x, y, z);
    }

    @Override
    public long snap(Terrain terrain, double x, double y, double z) {
        return inner.snap(terrain, x, y, z);
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        boolean here = inside(x, y, z);
        inner.neighbors(terrain, x, y, z, (nx, ny, nz, cost) -> {
            // Outside, any step is allowed only if it doesn't lead farther out than staying in would; inside, no
            // step may leave.
            if (inside(nx, ny, nz) || !here) {
                out.add(nx, ny, nz, cost);
            }
        });
    }

    @Override
    public boolean threeDimensional() {
        return inner.threeDimensional();
    }

    @Override
    public boolean passable(Cell cell) {
        return inner.passable(cell);
    }

    @Override
    public Mobility resized(float width, float bodyHeight) {
        return new Restricted(inner.resized(width, bodyHeight), region);
    }
}
