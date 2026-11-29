package industries.angelic.behavioral.core.nav;

import java.util.Arrays;

/**
 * Shares one world's path search work out among its searches, so a crowd that starts searching at once spreads the
 * work over several ticks instead of spiking one. Each tick holds an allowance of nodes, split evenly among the
 * searches. When the allowance can't give every search its share, the ones that have waited longest go first, so
 * the crowd takes turns whatever order the world ticks them in, and none waits longer than the crowd's size makes
 * necessary. Searches that must finish at once are never refused; they are charged afterwards, up to a tick's
 * allowance carries over, and the sliced searches wait for them.
 */
public final class SearchBudget {

    /** The smallest share worth handing out. */
    public static final int MIN_SHARE = 16;

    private static final int MAX_WAIT = 63;

    private final int perTick;
    private long tick = Long.MIN_VALUE;
    private int remaining;
    private int share;
    private int threshold;
    /** How many of this tick's searches will have waited each number of ticks on the next one. */
    private int[] next = new int[MAX_WAIT + 1];
    private int[] now = new int[MAX_WAIT + 1];
    private int usedThisTick;
    private int peak;
    private int longestWait;
    private long deferred;

    /** @param perTick nodes per tick for the whole world, 0 for no limit */
    public SearchBudget(int perTick) {
        this.perTick = perTick;
    }

    public int perTick() {
        return perTick;
    }

    public boolean isLimited() {
        return perTick > 0;
    }

    /**
     * Nodes a sliced search may expand this tick: up to {@code asked} and its share, or none while longer-waiting
     * searches have the allowance. Give back what it didn't use with {@link #giveBack}.
     *
     * @param waited ticks in a row this search got nothing
     */
    public int grant(long tick, int asked, int waited) {
        roll(tick);
        if (!isLimited()) {
            usedThisTick += asked;
            return asked;
        }
        int w = Math.min(waited, MAX_WAIT);
        int granted = w < threshold ? 0 : Math.min(asked, Math.min(share, Math.max(0, remaining)));
        if (granted == 0) {
            deferred++;
            longestWait = Math.max(longestWait, w + 1);
            next[Math.min(w + 1, MAX_WAIT)]++;
            return 0;
        }
        next[0]++;
        remaining -= granted;
        usedThisTick += granted;
        return granted;
    }

    /** Returns nodes granted this tick that the search didn't expand. */
    public void giveBack(long tick, int unused) {
        if (unused <= 0 || tick != this.tick) {
            return;
        }
        remaining += unused;
        usedThisTick -= unused;
    }

    /** Charges nodes a search expanded without asking, because its caller needed the answer at once. */
    public void charge(long tick, int used) {
        roll(tick);
        remaining -= used;
        usedThisTick += used;
    }

    private void roll(long tick) {
        if (tick == this.tick) {
            return;
        }
        if (this.tick != Long.MIN_VALUE) {
            peak = Math.max(peak, usedThisTick);
        }
        boolean consecutive = tick == this.tick + 1;
        // Charged work carries over as debt, up to one tick's allowance; an unspent allowance doesn't.
        int debt = consecutive ? Math.max(-perTick, Math.min(0, remaining)) : 0;
        int[] swap = now;
        now = next;
        next = swap;
        Arrays.fill(next, 0);
        if (!consecutive) {
            Arrays.fill(now, 0);
        }
        this.tick = tick;
        remaining = perTick + debt;
        usedThisTick = 0;
        plan();
    }

    /**
     * Picks this tick's share and the shortest wait that still gets one: the longest waiters alone, if their shares
     * use up the allowance, otherwise everyone.
     */
    private void plan() {
        int askers = 0;
        for (int count : now) {
            askers += count;
        }
        if (askers == 0 || remaining <= 0) {
            share = Math.max(MIN_SHARE, perTick);
            threshold = 0;
            return;
        }
        int even = Math.max(MIN_SHARE, remaining / askers);
        threshold = 0;
        int eligible = 0;
        for (int w = MAX_WAIT; w >= 0; w--) {
            eligible += now[w];
            if ((long) eligible * even >= remaining) {
                threshold = w;
                break;
            }
        }
        if (threshold == 0) {
            eligible = askers;
        }
        share = Math.max(even, remaining / Math.max(1, eligible));
    }

    /** The most nodes expanded in any one finished tick. */
    public int peak() {
        return peak;
    }

    /** The longest any search has waited, in ticks. */
    public int longestWait() {
        return longestWait;
    }

    /** How many times a search was told to wait. */
    public long deferred() {
        return deferred;
    }

    public void resetStats() {
        peak = 0;
        longestWait = 0;
        deferred = 0;
    }

    @Override
    public String toString() {
        return (isLimited() ? perTick + " nodes a tick" : "unlimited") + ", peak "
            + peak
            + ", deferred "
            + deferred
            + ", longest wait "
            + longestWait;
    }
}
