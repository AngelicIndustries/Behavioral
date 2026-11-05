package industries.angelic.behavioral.core.decide;

/** Maps an input value to a score, normally within [0, 1]. */
@FunctionalInterface
public interface Curve {

    float apply(double x);

    /** 0 at {@code zeroAt}, 1 at {@code oneAt}, straight in between and clamped outside. Falls if zeroAt > oneAt. */
    static Curve linear(double zeroAt, double oneAt) {
        if (zeroAt == oneAt) {
            throw new IllegalArgumentException("A linear curve needs two different points");
        }
        return x -> {
            double t = (x - zeroAt) / (oneAt - zeroAt);
            return (float) Math.max(0.0, Math.min(1.0, t));
        };
    }

    /** An S-curve through 0.5 at {@code midpoint}. A negative {@code width} makes it fall instead of rise. */
    static Curve logistic(double midpoint, double width) {
        if (width == 0) {
            throw new IllegalArgumentException("A logistic curve needs a non-zero width");
        }
        return x -> (float) (1.0 / (1.0 + Math.exp(-(x - midpoint) / width)));
    }

    /** 1 at or above {@code threshold}, 0 below. */
    static Curve step(double threshold) {
        return x -> x >= threshold ? 1f : 0f;
    }
}
