package industries.angelic.behavioral.core;

import java.util.Objects;
import java.util.Random;

import industries.angelic.behavioral.core.channel.Actuation;
import industries.angelic.behavioral.core.memory.Memory;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.trace.Trace;

/**
 * One entity's behaviour: its task tree, memory and channels. The host is whatever the tree acts on, normally the
 * entity itself. Each {@link #tick} runs in a fixed order: the tree decides and submits requests, then every bound
 * channel commits exactly once.
 */
public final class Agent<H> {

    private final H host;
    private final Trace trace;
    private final Memory memory;
    private final Actuation actuation;
    private final Random random;
    private final Task<H> root;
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

    public boolean isRunning() {
        return root.isRunning();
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
            actuation.open();
            Status status = root.tick(this);
            if (status == Status.FAILURE) {
                actuation.rollback(0, "root failed");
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
