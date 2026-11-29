package industries.angelic.behavioral.compat.modern.brain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.memory.Key;

/**
 * A modern brain's {@code Behavior}: starts when its entry conditions on memory hold and
 * {@link #checkExtraStartConditions} agrees, runs for a random duration between its minimum and maximum while
 * {@link #canStillUse} agrees, and stops. Like the modern ones, tasks mostly act through memories, such as setting a
 * walk or look target for the sinks to carry out; {@link #request} drives a channel directly.
 */
public abstract class ModernTask<H> {

    public enum State {
        STOPPED,
        RUNNING
    }

    private final Map<Key<?>, MemoryStatus> entryConditions;
    private final int minDuration;
    private final int maxDuration;
    private State state = State.STOPPED;
    private long endTimestamp;
    private ModernBrain<H> owner;

    /** A task that runs for vanilla's default of 60 ticks at most. */
    protected ModernTask(Map<Key<?>, MemoryStatus> entryConditions) {
        this(entryConditions, 60, 60);
    }

    protected ModernTask(Map<Key<?>, MemoryStatus> entryConditions, int minDuration, int maxDuration) {
        this.entryConditions = Collections.unmodifiableMap(new LinkedHashMap<>(entryConditions));
        this.minDuration = minDuration;
        this.maxDuration = maxDuration;
    }

    /** Entry conditions, e.g. {@code conditions(WALK_TARGET, VALUE_ABSENT, LOOK_TARGET, REGISTERED)}. */
    public static Map<Key<?>, MemoryStatus> conditions(Object... keysAndStatuses) {
        Map<Key<?>, MemoryStatus> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keysAndStatuses.length; i += 2) {
            map.put((Key<?>) keysAndStatuses[i], (MemoryStatus) keysAndStatuses[i + 1]);
        }
        return map;
    }

    public final State state() {
        return state;
    }

    public String name() {
        return getClass().getSimpleName();
    }

    final void bind(ModernBrain<H> brain) {
        if (owner != null && owner != brain) {
            throw new IllegalStateException(name() + " already belongs to another brain");
        }
        owner = brain;
        for (ModernTask<H> child : children()) {
            child.bind(brain);
        }
    }

    /** Tasks this one runs itself, such as a {@code RunOne}'s options. */
    protected java.util.List<ModernTask<H>> children() {
        return Collections.emptyList();
    }

    /** Starts the task if its entry conditions hold; returns whether it started. */
    public final boolean tryStart(Agent<H> agent, long now) {
        if (!hasRequiredMemories(agent) || !checkExtraStartConditions(agent)) {
            return false;
        }
        state = State.RUNNING;
        int duration = minDuration + agent.random()
            .nextInt(maxDuration + 1 - minDuration);
        endTimestamp = now + duration;
        start(agent, now);
        return true;
    }

    /** Ticks a running task, or stops it once it timed out or can't go on. */
    public final void tickOrStop(Agent<H> agent, long now) {
        if (!timedOut(now) && canStillUse(agent, now)) {
            tick(agent, now);
        } else {
            doStop(agent, now);
        }
    }

    public final void doStop(Agent<H> agent, long now) {
        state = State.STOPPED;
        stop(agent, now);
    }

    protected boolean timedOut(long now) {
        return now > endTimestamp;
    }

    protected boolean hasRequiredMemories(Agent<H> agent) {
        for (Map.Entry<Key<?>, MemoryStatus> condition : entryConditions.entrySet()) {
            boolean has = agent.memory()
                .has(condition.getKey());
            if (condition.getValue() == MemoryStatus.VALUE_PRESENT && !has
                || condition.getValue() == MemoryStatus.VALUE_ABSENT && has) {
                return false;
            }
        }
        return true;
    }

    protected boolean checkExtraStartConditions(Agent<H> agent) {
        return true;
    }

    /** Whether a running task goes on; most modern tasks are one-shot and stop the tick after they start. */
    protected boolean canStillUse(Agent<H> agent, long now) {
        return false;
    }

    protected void start(Agent<H> agent, long now) {}

    protected void tick(Agent<H> agent, long now) {}

    protected void stop(Agent<H> agent, long now) {}

    /** Drives a channel this tick, from {@link #start}, {@link #tick} or {@link #stop}. */
    protected final <R> void request(Agent<H> agent, Channel<R> channel, R value) {
        if (owner == null) {
            throw new IllegalStateException(name() + " isn't in a brain");
        }
        owner.requestFor(agent, channel, value);
    }

    @Override
    public String toString() {
        return name() + (state == State.RUNNING ? " (running)" : "");
    }
}
