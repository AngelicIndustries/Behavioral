package industries.angelic.behavioral.core.decide;

/**
 * Schmitt triggers for conditions on noisy physical quantities, so a value hovering at a threshold doesn't flip a
 * condition every tick.
 */
public final class Hysteresis {

    private Hysteresis() {}

    /** Turns on at or above {@code onAt} and off below {@code offAt}, which must be lower. */
    public static boolean above(boolean on, double value, double onAt, double offAt) {
        if (offAt > onAt) {
            throw new IllegalArgumentException("offAt must not exceed onAt");
        }
        return on ? value >= offAt : value >= onAt;
    }

    /** Turns on at or below {@code onAt} and off above {@code offAt}, which must be higher. */
    public static boolean below(boolean on, double value, double onAt, double offAt) {
        if (offAt < onAt) {
            throw new IllegalArgumentException("offAt must not be below onAt");
        }
        return on ? value <= offAt : value <= onAt;
    }
}
