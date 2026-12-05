package industries.angelic.behavioral.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

import industries.angelic.behavioral.core.channel.Actuation;
import industries.angelic.behavioral.core.memory.Memory;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.trace.Trace;

/**
 * One entity's behaviour: its task tree, memory and channels. The host is whatever the tree acts on, normally the
 * entity itself. Each {@link #tick} runs in a fixed order: sensors update memory, the tree decides and submits
 * requests, overrides add theirs, then every bound channel commits exactly once.
 */
public final class Agent<H> {

    private final H host;
    private final Trace trace;
    private final Memory memory;
    private final Actuation actuation;
    private final Random random;
    private final Task<H> root;
    private final List<Sensor<H>> sensors = new ArrayList<>();
    private final List<Consumer<Agent<H>>> overrides = new ArrayList<>();
    private long tick;
    private boolean ticking;

    public Agent(H host, Node<H> root, long seed, Trace trace) {
        this.host = Objects.requireNonNull(host, "host");
        this.trace = Objects.requireNonNull(trace, "trace");
        this.memory = new Memory(trace);
        this.actuation = new Actuation(trace);
        this.random = new Random(seed);
        this.root = root.instantiate();
    }

    public H host() {
        return host;
    }

    public Trace trace() {
        return trace;
    }

    public Memory memory() {
        return memory;
    }

    public Actuation actuation() {
        return actuation;
    }

    /** Seeded per agent, so a recorded scenario replays identically. */
    public Random random() {
        return random;
    }

    /** The number of ticks run so far; during a tick, that tick's number (starting at 1). */
    public long currentTick() {
        return tick;
    }

    /** Sensors run in the order they were added. */
    /**
     * Adds requests the host makes over its behaviour each tick, after the tree and before the channels commit, such
     * as a leash's pull. They submit straight to {@link #actuation()} and win by priority.
     */
    public void addOverride(Consumer<Agent<H>> override) {
        overrides.add(Objects.requireNonNull(override, "override"));
    }

    public void addSensor(Sensor<H> sensor) {
        sensors.add(Objects.requireNonNull(sensor, "sensor"));
    }

    public boolean isRunning() {
        return root.isRunning();
    }

    /** The root of this agent's task tree, for inspection tools. */
    public Task<H> rootTask() {
        return root;
    }

    /** The paths of the running tasks that have no running children, i.e. what the agent is doing right now. */
    public List<String> runningLeaves() {
        List<String> leaves = new ArrayList<>();
        collectRunningLeaves(root, leaves);
        return leaves;
    }

    private static <H> void collectRunningLeaves(Task<H> task, List<String> leaves) {
        if (!task.isRunning()) {
            return;
        }
        boolean runningChild = false;
        for (Task<H> child : task.children()) {
            if (child.isRunning()) {
                runningChild = true;
                collectRunningLeaves(child, leaves);
            }
        }
        if (!runningChild) {
            leaves.add(task.path());
        }
    }

    public Status tick() {
        if (ticking) {
            throw new IllegalStateException("Agent ticked from inside its own tick");
        }
        ticking = true;
        try {
            tick++;
            trace.beginTick(tick);
            memory.advance(tick);
            for (Sensor<H> sensor : sensors) {
                sensor.sense(this);
            }
            actuation.open();
            Status status = root.tick(this);
            if (status == Status.FAILURE) {
                actuation.rollback(0, "root failed");
            }
            for (Consumer<Agent<H>> override : overrides) {
                override.accept(this);
            }
            actuation.commit();
            return status;
        } finally {
            ticking = false;
            trace.end();
        }
    }

    /** Stops whatever is running, e.g. on NoAI, death or unload. Doesn't touch the body or memory. */
    public void halt(String reason) {
        stop(reason, false);
    }

    /** Halts and forgets everything that isn't persisted, as after a reload. */
    public void reset(String reason) {
        stop(reason, true);
    }

    private void stop(String reason, boolean forget) {
        if (ticking) {
            throw new IllegalStateException("Agent stopped from inside its own tick");
        }
        trace.beginHalt(tick, reason);
        try {
            root.halt(this);
            if (forget) {
                memory.forgetUnpersisted();
            }
        } finally {
            trace.end();
        }
    }
}
