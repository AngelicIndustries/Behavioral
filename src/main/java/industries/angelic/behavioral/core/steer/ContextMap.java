package industries.angelic.behavioral.core.steer;

import industries.angelic.behavioral.core.motion.Angles;

/**
 * Fray's context steering (Game AI Pro 2, ch. 18): behaviours write how interesting and how dangerous each heading
 * is, instead of each proposing one vector that then gets averaged. The resolver drops the headings more dangerous
 * than the safest ones and picks the most interesting of what is left, so "go there" and "but not into that wall"
 * combine without cancelling out. Headings are yaw in degrees, Minecraft-style. Reusable: {@link #clear} between
 * ticks.
 */
public final class ContextMap {

    private final int slots;
    private final float[] interest;
    private final float[] danger;

    public ContextMap(int slots) {
        if (slots < 4) {
            throw new IllegalArgumentException("Need at least 4 slots");
        }
        this.slots = slots;
        this.interest = new float[slots];
        this.danger = new float[slots];
    }

    public int slots() {
        return slots;
    }

    /** The heading of slot {@code i}; slot 0 faces yaw 0. */
    public float yawOf(int i) {
        return Angles.wrap(360f * i / slots);
    }

    public void clear() {
        java.util.Arrays.fill(interest, 0f);
        java.util.Arrays.fill(danger, 0f);
    }

    /** Adds interest around a heading, falling off with the angle to zero at {@code spread} degrees. */
    public void addInterest(float yaw, float weight, float spread) {
        add(interest, yaw, weight, spread);
    }

    public void addDanger(float yaw, float weight, float spread) {
        add(danger, yaw, weight, spread);
    }

    /** Sets the danger of one slot to at least {@code value}, e.g. a blocked heading. */
    public void markDanger(int slot, float value) {
        danger[slot] = Math.max(danger[slot], value);
    }

    public float interest(int slot) {
        return interest[slot];
    }

    public float danger(int slot) {
        return danger[slot];
    }

    private void add(float[] map, float yaw, float weight, float spread) {
        for (int i = 0; i < slots; i++) {
            float off = Math.abs(Angles.difference(yawOf(i), yaw));
            if (off < spread) {
                map[i] += weight * (float) Math.cos(off / spread * Math.PI / 2);
            }
        }
    }

    /**
     * The chosen heading: among the slots no more dangerous than the safest slot plus {@code tolerance}, the most
     * interesting one, refined between its neighbours. NaN if nothing is interesting.
     */
    public float resolve(float tolerance) {
        float safest = Float.MAX_VALUE;
        for (float d : danger) {
            safest = Math.min(safest, d);
        }
        int best = -1;
        for (int i = 0; i < slots; i++) {
            if (danger[i] <= safest + tolerance && interest[i] > 0f && (best < 0 || interest[i] > interest[best])) {
                best = i;
            }
        }
        if (best < 0) {
            return Float.NaN;
        }
        // A parabola through the best slot and its neighbours finds the peak between slots.
        float left = allowed(best - 1, safest, tolerance);
        float right = allowed(best + 1, safest, tolerance);
        float centre = interest[best];
        float denominator = left - 2 * centre + right;
        float shift = denominator < 0 ? 0.5f * (left - right) / denominator : 0f;
        shift = Math.max(-0.5f, Math.min(0.5f, shift));
        return Angles.wrap(360f * (best + shift) / slots);
    }

    private float allowed(int slot, float safest, float tolerance) {
        int i = Math.floorMod(slot, slots);
        return danger[i] <= safest + tolerance ? interest[i] : 0f;
    }
}
