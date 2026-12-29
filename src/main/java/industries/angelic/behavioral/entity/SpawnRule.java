package industries.angelic.behavioral.entity;

import java.util.Locale;

/** A restriction on natural spawn candidates. Unbounded means any world height. */
final class SpawnRule {

    enum Mode {
        BUILTIN,
        EXTERNAL,
        DISABLED
    }

    final Mode mode;
    final int bottom;
    final int top;

    // null keeps the species default. An empty array explicitly allows every dimension.
    private final int[] dimensions;

    SpawnRule(String mode, int bottom, int top) {
        this(mode, bottom, top, "default");
    }

    SpawnRule(String mode, int bottom, int top, String dimensions) {
        this.mode = Mode.valueOf(
            mode.trim()
                .toUpperCase(Locale.ROOT));
        if (this.mode == Mode.BUILTIN && (bottom < 0 || top < -1 || top != -1 && bottom > top))
            throw new IllegalArgumentException("Invalid spawn range " + bottom + ".." + top);
        this.bottom = bottom;
        this.top = top;
        this.dimensions = this.mode == Mode.BUILTIN ? parseDimensions(dimensions.trim()) : null;
    }

    private static int[] parseDimensions(String value) {
        if ("default".equalsIgnoreCase(value)) return null;
        if ("*".equals(value)) return new int[0];
        String[] ids = value.split(",", -1);
        int[] result = new int[ids.length];
        for (int i = 0; i < ids.length; i++) result[i] = Integer.parseInt(ids[i].trim());
        return result;
    }

    boolean allowsDimension(int id, boolean fallback) {
        if (dimensions == null) return fallback;
        for (int dimension : dimensions) if (dimension == id) return true;
        return dimensions.length == 0;
    }

    boolean filters() {
        return mode == Mode.DISABLED || mode == Mode.BUILTIN && (bottom != 0 || top != -1 || dimensions != null);
    }

    boolean allows(int y) {
        return mode == Mode.EXTERNAL || mode == Mode.BUILTIN && y >= bottom && (top == -1 || y <= top);
    }
}
