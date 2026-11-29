package industries.angelic.behavioral.core.tune;

import java.util.Locale;

/**
 * One tunable number of a behaviour: a name, a default, a valid range and a unit. Code reads it with {@link #get}
 * each time, so a reloaded tuning file takes effect at once. Made by {@link Tuning}.
 */
public final class Param {

    private final String name;
    private final double defaultValue;
    private final double min;
    private final double max;
    private final String unit;
    private final boolean integer;
    private volatile double value;

    Param(String name, double defaultValue, double min, double max, String unit, boolean integer) {
        if (min > max || defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException(name + ": the default must be within [min, max]");
        }
        this.name = name;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.unit = unit;
        this.integer = integer;
        this.value = defaultValue;
    }

    public String name() {
        return name;
    }

    public double get() {
        return value;
    }

    public float getFloat() {
        return (float) value;
    }

    public int getInt() {
        return (int) Math.round(value);
    }

    public double defaultValue() {
        return defaultValue;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public String unit() {
        return unit;
    }

    public boolean isInteger() {
        return integer;
    }

    public boolean isDefault() {
        return value == defaultValue;
    }

    /** @return a problem, or null if the value was taken */
    String set(double candidate) {
        if (Double.isNaN(candidate) || candidate < min || candidate > max) {
            return String.format(
                Locale.ROOT,
                "%s = %s is outside [%s, %s] %s; keeping %s",
                name,
                format(candidate),
                format(min),
                format(max),
                unit,
                format(defaultValue));
        }
        if (integer && candidate != Math.rint(candidate)) {
            return name + " = " + format(candidate) + " must be a whole number; keeping " + format(defaultValue);
        }
        value = candidate;
        return null;
    }

    void reset() {
        value = defaultValue;
    }

    String format(double number) {
        return number == Math.rint(number) && Math.abs(number) < 1e9 ? Long.toString((long) number)
            : String.format(Locale.ROOT, "%.4g", number);
    }

    @Override
    public String toString() {
        return name + " = "
            + format(value)
            + (unit.isEmpty() ? "" : " " + unit)
            + (isDefault() ? "" : " (default " + format(defaultValue) + ")");
    }
}
