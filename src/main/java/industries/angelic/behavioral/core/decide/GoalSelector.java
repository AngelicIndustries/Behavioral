package industries.angelic.behavioral.core.decide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * Runs {@link Goal}s the way vanilla 1.7.10's {@code EntityAITasks} does, so vanilla and modded goal lists port one
 * to one. Several goals run at once when their flags (vanilla's mutex bits) don't overlap. Every
 * {@link #evaluatingEvery} ticks (3, as in vanilla) each goal is checked in the order added: a running goal that
 * can't continue, or that a goal of higher priority now blocks, is halted; a goal that isn't blocked and can start
 * starts. In between, running goals only check whether they can continue; {@link #modern} has modern Minecraft's
 * cadence instead. A lower priority number is more
 * important; a goal blocks another unless their flags are disjoint, and a more important goal may stop an
 * interruptible less important one.
 *
 * <p>
 * The flags are also the goal's channel claims: a goal that requests a channel its flags don't name fails loudly.
 * The selector never finishes. It honours the per-agent off switches of {@link ActivitySelector#DISABLED}.
 */
public final class GoalSelector<H> extends Node<H> {

    private final List<Entry<H>> entries;
    private final int interval;
    private final ToIntFunction<Channel<?>> flagOf;
    private final BiFunction<Agent<H>, List<Goal<H>>, Found<H>> extras;
    private final boolean modern;

    private GoalSelector(String name, List<Entry<H>> entries, int interval, ToIntFunction<Channel<?>> flagOf,
        BiFunction<Agent<H>, List<Goal<H>>, Found<H>> extras, boolean modern) {
        super(name);
        Set<String> names = new HashSet<>();
        for (Entry<H> entry : entries) {
            if (!names.add(entry.name)) {
                throw new IllegalArgumentException("Two goals of " + name + " are both named " + entry.name);
            }
        }
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.interval = interval;
        this.flagOf = flagOf;
        this.extras = extras;
        this.modern = modern;
    }

    /**
     * @param flagOf the flag bit that claims a channel, or 0 for channels any goal may request
     */
    public static <H> GoalSelector<H> of(String name, ToIntFunction<Channel<?>> flagOf) {
        return new GoalSelector<>(name, Collections.emptyList(), 3, flagOf, null, false);
    }

    /** Adds a goal; earlier goals are checked first among equal priorities, as in vanilla. */
    public GoalSelector<H> add(int priority, int flags, String name, Function<String, ? extends Goal<H>> factory) {
        List<Entry<H>> more = new ArrayList<>(entries);
        more.add(new Entry<>(priority, flags, name, factory));
        return new GoalSelector<>(name(), more, interval, flagOf, extras, modern);
    }

    /**
     * Modern Minecraft's cadence instead of vanilla 1.7.10's: goals are checked every other tick, and in between they
     * neither check whether to continue nor tick, save goals that {@link Goal#ticksBetweenChecks tick every tick}.
     * Goals
     * turned off stop at once all the same.
     */
    public GoalSelector<H> modern() {
        return new GoalSelector<>(name(), entries, 2, flagOf, extras, true);
    }

    public GoalSelector<H> evaluatingEvery(int ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("The interval must be at least one tick");
        }
        return new GoalSelector<>(name(), entries, ticks, flagOf, extras, modern);
    }

    /**
     * Changes made per agent on its first tick, given its declared goals: goals to add after them, such as goals other
     * mods put into a mob's own task list, which a port would otherwise drop, and declared goals to keep off, such as
     * ones whose vanilla counterpart another mod removed.
     */
    public GoalSelector<H> withExtras(BiFunction<Agent<H>, List<Goal<H>>, Found<H>> source) {
        return new GoalSelector<>(name(), entries, interval, flagOf, Objects.requireNonNull(source, "source"), modern);
    }

    @Override
    protected Task<H> createTask(String path) {
        return new SelectorTask(path);
    }

    private static final class Entry<H> {

        final int priority;
        final int flags;
        final String name;
        final Function<String, ? extends Goal<H>> factory;

        Entry(int priority, int flags, String name, Function<String, ? extends Goal<H>> factory) {
            this.priority = priority;
            this.flags = flags;
            this.name = Objects.requireNonNull(name, "name");
            this.factory = Objects.requireNonNull(factory, "factory");
        }
    }

    /** A goal one agent adds to the selector at run time. */
    public static final class Extra<H> {

        final Entry<H> entry;

        public Extra(int priority, int flags, String name, Function<String, ? extends Goal<H>> factory) {
            this.entry = new Entry<>(priority, flags, name, factory);
        }
    }

    /** What {@link #withExtras} found for one agent: goals to add, and declared goals to keep off. */
    public static final class Found<H> {

        final List<Extra<H>> added;
        final Collection<Goal<H>> suppressed;

        public Found(List<Extra<H>> added, Collection<Goal<H>> suppressed) {
            this.added = added;
            this.suppressed = suppressed;
        }

        public static <H> Found<H> nothing() {
            return new Found<>(Collections.emptyList(), Collections.emptyList());
        }
    }

    private final class SelectorTask extends Task<H> implements ActivitySelector.Inspectable {

        private final List<Entry<H>> entries = new ArrayList<>();
        private final List<Goal<H>> goals = new ArrayList<>();
        private int[] flags = new int[0];
        private boolean[] running = new boolean[0];
        private long[] startedAt = new long[0];
        private boolean[] off = new boolean[0];
        /** Declared goals kept off for good, e.g. because another mod removed their vanilla counterpart. */
        private boolean[] suppressed = new boolean[0];
        /** Running goals in the order they started, as vanilla ticks them. */
        private final List<Integer> order = new ArrayList<>();
        private String offSource;
        private boolean extrasAdded;
        private int offNamesFor = -1;

        SelectorTask(String path) {
            super(path);
            addAll(GoalSelector.this.entries);
        }

        private void addAll(List<Entry<H>> added) {
            Set<String> names = new HashSet<>();
            for (Entry<H> entry : entries) {
                names.add(entry.name);
            }
            int from = entries.size();
            for (Entry<H> entry : added) {
                if (!names.add(entry.name)) {
                    throw new IllegalArgumentException("Two goals of " + path() + " are both named " + entry.name);
                }
                Goal<H> goal = entry.factory.apply(path() + "/" + entry.name);
                if (goal == null || !goal.path()
                    .equals(path() + "/" + entry.name)) {
                    throw new IllegalStateException("Goal " + entry.name + " must be created at its given path");
                }
                entries.add(entry);
                goals.add(goal);
            }
            int size = entries.size();
            flags = Arrays.copyOf(flags, size);
            running = Arrays.copyOf(running, size);
            startedAt = Arrays.copyOf(startedAt, size);
            off = Arrays.copyOf(off, size);
            suppressed = Arrays.copyOf(suppressed, size);
            for (int i = from; i < size; i++) {
                int own = goals.get(i)
                    .flags();
                flags[i] = own >= 0 ? own : entries.get(i).flags;
            }
        }

        @Override
        public List<Task<H>> children() {
            return Collections.unmodifiableList(new ArrayList<>(goals));
        }

        @Override
        protected Status onTick(Agent<H> agent) {
            long now = agent.currentTick();
            if (!extrasAdded) {
                extrasAdded = true;
                if (extras != null) {
                    Found<H> found = extras.apply(agent, Collections.unmodifiableList(new ArrayList<>(goals)));
                    for (Goal<H> goal : found.suppressed) {
                        int index = goals.indexOf(goal);
                        if (index >= 0) {
                            suppressed[index] = true;
                            agent.trace()
                                .decision(path(), "keeping " + entries.get(index).name + " off");
                        }
                    }
                    List<Entry<H>> added = new ArrayList<>();
                    for (Extra<H> extra : found.added) {
                        added.add(extra.entry);
                    }
                    if (!added.isEmpty()) {
                        addAll(added);
                        agent.trace()
                            .decision(path(), "added " + added.size() + " goals found at run time");
                    }
                    offNamesFor = -1;
                }
            }
            updateOff(agent);
            List<Integer> starting = Collections.emptyList();
            boolean checked = (now - 1) % interval == 0;
            if (checked) {
                for (int i = 0; i < goals.size(); i++) {
                    Goal<H> goal = goals.get(i);
                    if (running[i]) {
                        if (!off[i] && canUse(i) && goal.canContinue(agent)) {
                            continue;
                        }
                        stop(agent, i, off[i] ? "turned off" : "can't continue");
                    }
                    if (!off[i] && canUse(i) && goal.canStart(agent)) {
                        if (starting.isEmpty()) starting = new ArrayList<>();
                        starting.add(i);
                        running[i] = true;
                        startedAt[i] = now;
                        order.add(i);
                    }
                }
            } else {
                for (int i : new ArrayList<>(order)) {
                    if (off[i] || !modern && !goals.get(i)
                        .canContinue(agent)) {
                        stop(agent, i, off[i] ? "turned off" : "can't continue");
                    }
                }
            }
            if (!starting.isEmpty() && agent.trace()
                .enabled()) {
                StringBuilder started = new StringBuilder("start");
                for (int i : starting) {
                    started.append(' ')
                        .append(entries.get(i).name);
                }
                agent.trace()
                    .decision(path(), started.toString());
            }
            for (int i : new ArrayList<>(order)) {
                if (checked || !modern
                    || goals.get(i)
                        .ticksBetweenChecks()) {
                    tickGoal(agent, i);
                }
            }
            return Status.RUNNING;
        }

        private void tickGoal(Agent<H> agent, int i) {
            Goal<H> goal = goals.get(i);
            int mark = agent.actuation()
                .mark();
            Status status = goal.tick(agent);
            for (int k = mark; k < agent.actuation()
                .mark(); k++) {
                Channel<?> channel = agent.actuation()
                    .channel(k);
                int flag = flagOf.applyAsInt(channel);
                if (flag != 0 && (flags[i] & flag) == 0) {
                    throw new IllegalStateException(
                        goal.path() + " requested " + channel + " without claiming it in its flags");
                }
            }
            if (status == Status.FAILURE) {
                agent.actuation()
                    .rollback(mark, goal.path() + " failed");
            }
            if (status != Status.RUNNING) {
                running[i] = false;
                order.remove(Integer.valueOf(i));
            }
        }

        /** Vanilla's {@code canUse}: not blocked by a running goal of equal or higher priority. */
        private boolean canUse(int index) {
            Entry<H> entry = entries.get(index);
            for (int k = 0; k < order.size(); k++) {
                int j = order.get(k);
                if (j == index) {
                    continue;
                }
                Entry<H> other = entries.get(j);
                if (entry.priority >= other.priority) {
                    if ((flags[index] & flags[j]) != 0) {
                        return false;
                    }
                } else if (!goals.get(j)
                    .isInterruptible()) {
                        return false;
                    }
            }
            return true;
        }

        private void stop(Agent<H> agent, int i, String why) {
            running[i] = false;
            order.remove(Integer.valueOf(i));
            goals.get(i)
                .halt(agent);
            if (agent.trace()
                .enabled()) {
                agent.trace()
                    .decision(path(), "stop " + entries.get(i).name + ", " + why);
            }
        }

        private void updateOff(Agent<H> agent) {
            String disabled = agent.memory()
                .get(ActivitySelector.DISABLED);
            if (disabled != offSource || off.length != offNamesFor) {
                offNamesFor = off.length;
                offSource = disabled;
                Set<String> names = ActivitySelector.disabledNames(disabled);
                for (int i = 0; i < off.length; i++) {
                    off[i] = suppressed[i] || names.contains(entries.get(i).name);
                }
            }
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            for (int i : new ArrayList<>(order)) {
                running[i] = false;
                goals.get(i)
                    .halt(agent);
            }
            order.clear();
        }

        @Override
        public ActivitySelector.View view(long now) {
            List<ActivitySelector.Option> options = new ArrayList<>();
            int current = -1;
            for (int i = 0; i < entries.size(); i++) {
                options.add(
                    new ActivitySelector.Option(
                        entries.get(i).name,
                        -entries.get(i).priority,
                        running[i] ? 1f : 0f,
                        off[i]));
            }
            if (!order.isEmpty()) {
                current = order.get(0);
            }
            return new ActivitySelector.View(
                path(),
                Collections.unmodifiableList(options),
                current,
                current >= 0 ? now - startedAt[current] : 0);
        }
    }

    /** Flag bits as vanilla uses them. */
    public static final class Flags {

        public static final int MOVE = 1;
        public static final int LOOK = 2;
        /** Vanilla's swimming goal; jumping isn't a channel of its own here. */
        public static final int JUMP = 4;

        private Flags() {}

        public static int of(int... bits) {
            return Arrays.stream(bits)
                .reduce(0, (a, b) -> a | b);
        }
    }
}
