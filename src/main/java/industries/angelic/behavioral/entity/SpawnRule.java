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

    SpawnRule(String mode, int bottom, int top) {
        this.mode = Mode.valueOf(
            mode.trim()
                .toUpperCase(Locale.ROOT));
        if (this.mode == Mode.BUILTIN && (bottom < 0 || top < -1 || top != -1 && bottom > top))
            throw new IllegalArgumentException("Invalid spawn range " + bottom + ".." + top);
        this.bottom = bottom;
        this.top = top;
    }

    boolean filters() {
        return mode == Mode.DISABLED || mode == Mode.BUILTIN && (bottom != 0 || top != -1);
    }

    boolean allows(int y) {
        return mode == Mode.EXTERNAL || mode == Mode.BUILTIN && y >= bottom && (top == -1 || y <= top);
    }
}
