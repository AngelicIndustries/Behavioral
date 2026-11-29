package industries.angelic.behavioral.compat.modern.brain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * A modern mob's {@code Brain} as one task: sensors that scan every so often, activities of prioritised tasks, the
 * core activity always on, and one other activity chosen each tick, by its memory requirements in a priority order
 * or by a daily schedule. Each tick runs as the modern one does: sensors, then every task of the active activities
 * that isn't running tries to start, in priority order, then every running task ticks or stops. Switching activity
 * erases the memories the old one listed; tasks still running from it run out on their own, as in vanilla.
 *
 * <p>
 * Tasks hold state, so build the brain inside the node factory, once per mob:
 * {@code Nodes.action("brain", p -> ModernBrain.<EntityFrog>builder()...build(p))}.
 */
public final class ModernBrain<H> extends Task<H> {

    public static final String CORE = "core";

    /** Picks the activity besides core, or null to keep the current one. */
    @FunctionalInterface
    public interface Chooser<H> {

        String choose(Agent<H> agent, ModernBrain<H> brain);
    }

    /** A sensor that scans every {@code scanRate} ticks, the first scan at a random tick, like modern sensors. */
    public abstract static class Sensor<H> {

        private final int scanRate;
        private int timeToTick = -1;

        protected Sensor(int scanRate) {
            this.scanRate = Math.max(1, scanRate);
        }

        final void tick(Agent<H> agent) {
            if (timeToTick < 0) {
                timeToTick = agent.random()
                    .nextInt(scanRate);
            }
            if (--timeToTick <= 0) {
                timeToTick = scanRate;
                scan(agent);
            }
        }

        protected abstract void scan(Agent<H> agent);
    }

    private static final class Entry<H> {

        final int priority;
        final ModernTask<H> task;
        final String activity;

        Entry(int priority, ModernTask<H> task, String activity) {
            this.priority = priority;
            this.task = task;
            this.activity = activity;
        }
    }

    private final List<Sensor<H>> sensors;
    private final List<Entry<H>> tasks;
    private final Map<String, Map<Key<?>, MemoryStatus>> requirements;
    private final Map<String, Set<Key<?>>> erasedOnExit;
    private final List<String> activities;
    private final Chooser<H> chooser;
    private String active;

    private ModernBrain(String path, Builder<H> builder) {
        super(path);
        this.sensors = new ArrayList<>(builder.sensors);
        List<Entry<H>> sorted = new ArrayList<>(builder.tasks);
        // Stable: equal priorities keep the order they were added in.
        sorted.sort((a, b) -> Integer.compare(a.priority, b.priority));
        this.tasks = sorted;
        this.requirements = builder.requirements;
        this.erasedOnExit = builder.erasedOnExit;
        this.activities = new ArrayList<>(builder.activities);
        this.chooser = builder.chooser != null ? builder.chooser : firstValid(activities.toArray(new String[0]));
        this.active = builder.initial;
        for (Entry<H> entry : sorted) {
            entry.task.bind(this);
        }
    }

    public static <H> Builder<H> builder() {
        return new Builder<>();
    }

    /** Picks the first activity, in the order given, whose memory requirements hold. */
    public static <H> Chooser<H> firstValid(String... order) {
        return (agent, brain) -> {
            for (String activity : order) {
                if (!CORE.equals(activity) && brain.isValid(agent, activity)) {
                    return activity;
                }
            }
            return null;
        };
    }

    /**
     * Follows a daily schedule, switching when the scheduled activity's requirements hold, like a villager's day of
     * work, meeting and rest.
     */
    public static <H> Chooser<H> bySchedule(Schedule schedule, ToLongFunction<Agent<H>> dayTime) {
        return (agent, brain) -> {
            String scheduled = schedule.activityAt(dayTime.applyAsLong(agent));
            return scheduled != null && brain.isValid(agent, scheduled) ? scheduled : null;
        };
    }

    /** The activity besides core that is on, or null. */
    public String activeActivity() {
        return active;
    }

    /** Whether an activity's memory requirements hold now. */
    public boolean isValid(Agent<H> agent, String activity) {
        Map<Key<?>, MemoryStatus> required = requirements.get(activity);
        if (required == null) {
            return true;
        }
        for (Map.Entry<Key<?>, MemoryStatus> condition : required.entrySet()) {
            boolean has = agent.memory()
                .has(condition.getKey());
            if (condition.getValue() == MemoryStatus.VALUE_PRESENT && !has
                || condition.getValue() == MemoryStatus.VALUE_ABSENT && has) {
                return false;
            }
        }
        return true;
    }

    /** Switches activity now, erasing the memories the old one lists, as {@code setActiveActivity} does. */
    public void setActiveActivity(Agent<H> agent, String activity) {
        if (activity == null || activity.equals(active)) {
            return;
        }
        if (active != null) {
            for (Key<?> key : erasedOnExit.getOrDefault(active, Collections.emptySet())) {
                agent.memory()
                    .remove(key);
            }
        }
        agent.trace()
            .decision(path(), "activity " + active + " -> " + activity);
        active = activity;
    }

    /** The tasks running now, in priority order. */
    public List<ModernTask<H>> running() {
        List<ModernTask<H>> running = new ArrayList<>();
        for (Entry<H> entry : tasks) {
            if (entry.task.state() == ModernTask.State.RUNNING) {
                running.add(entry.task);
            }
        }
        return running;
    }

    @Override
    protected Status onTick(Agent<H> agent) {
        long now = agent.currentTick();
        for (Sensor<H> sensor : sensors) {
            sensor.tick(agent);
        }
        for (Entry<H> entry : tasks) {
            if (entry.task.state() == ModernTask.State.STOPPED
                && (CORE.equals(entry.activity) || entry.activity.equals(active))) {
                entry.task.tryStart(agent, now);
            }
        }
        for (Entry<H> entry : tasks) {
            if (entry.task.state() == ModernTask.State.RUNNING) {
                entry.task.tickOrStop(agent, now);
            }
        }
        setActiveActivity(agent, chooser.choose(agent, this));
        return Status.RUNNING;
    }

    @Override
    protected void onHalt(Agent<H> agent) {
        long now = agent.currentTick();
        for (Entry<H> entry : tasks) {
            if (entry.task.state() == ModernTask.State.RUNNING) {
                entry.task.doStop(agent, now);
            }
        }
    }

    <R> void requestFor(Agent<H> agent, Channel<R> channel, R value) {
        request(agent, channel, value);
    }

    public static final class Builder<H> {

        private final List<Sensor<H>> sensors = new ArrayList<>();
        private final List<Entry<H>> tasks = new ArrayList<>();
        private final Map<String, Map<Key<?>, MemoryStatus>> requirements = new LinkedHashMap<>();
        private final Map<String, Set<Key<?>>> erasedOnExit = new LinkedHashMap<>();
        private final Set<String> activities = new LinkedHashSet<>();
        private Chooser<H> chooser;
        private String initial;

        private Builder() {}

        public Builder<H> sensor(Sensor<H> sensor) {
            sensors.add(sensor);
            return this;
        }

        /** Tasks that run whatever the activity, like swimming and the walk and look sinks. */
        @SafeVarargs
        public final Builder<H> core(int priority, ModernTask<H>... added) {
            return activity(CORE, priority, added);
        }

        /** Adds tasks to an activity, all at one priority; lower runs first. */
        @SafeVarargs
        public final Builder<H> activity(String activity, int priority, ModernTask<H>... added) {
            if (!CORE.equals(activity)) {
                activities.add(activity);
            }
            for (ModernTask<H> task : added) {
                tasks.add(new Entry<>(priority, task, activity));
            }
            return this;
        }

        /** Memories that must be set, or unset, for the activity to be chosen. */
        public Builder<H> requires(String activity, Map<Key<?>, MemoryStatus> conditions) {
            requirements.computeIfAbsent(activity, a -> new LinkedHashMap<>())
                .putAll(conditions);
            return this;
        }

        /** Memories forgotten when the activity ends, such as a panic's cause. */
        public Builder<H> erasesOnExit(String activity, Key<?>... keys) {
            Set<Key<?>> set = erasedOnExit.computeIfAbsent(activity, a -> new LinkedHashSet<>());
            Collections.addAll(set, keys);
            return this;
        }

        /** How the activity is chosen; by default the first valid one in the order they were added. */
        public Builder<H> choosing(Chooser<H> chooser) {
            this.chooser = chooser;
            return this;
        }

        /** The activity at the start, before anything is chosen; vanilla's {@code setDefaultActivity}. */
        public Builder<H> startingWith(String activity) {
            this.initial = activity;
            return this;
        }

        public ModernBrain<H> build(String path) {
            return new ModernBrain<>(path, this);
        }
    }
}
