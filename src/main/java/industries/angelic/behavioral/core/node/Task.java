package industries.angelic.behavioral.core.node;

import java.util.Collections;
import java.util.List;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;

/**
 * The per-agent instance of a {@link Node}. It holds the agent-specific state; the node definition is shared.
 *
 * <p>
 * A task is running from the tick it returns {@link Status#RUNNING} until it returns something else or is halted.
 * The contract every subclass can rely on:
 * <ul>
 * <li>{@link #onStart} runs before the first {@link #onTick} of each run.</li>
 * <li>{@link #onHalt} runs exactly once when a running task stops being ticked, and never otherwise. A task that
 * finishes by returning SUCCESS or FAILURE cleans up in its own {@link #onTick}.</li>
 * <li>Only a task inside its own {@link #onTick} may submit channel requests. A halt must not move the body; when
 * nothing requests a channel, its sink brings the body to rest.</li>
 * </ul>
 */
public abstract class Task<H> {

    private final String path;
    private boolean running;
    private boolean ticking;

    protected Task(String path) {
        this.path = path;
    }

    /** Where this task sits in its tree, e.g. {@code root/flee/run}. Used as the request source in traces. */
    public final String path() {
        return path;
    }

    public final boolean isRunning() {
        return running;
    }

    /** Child tasks in priority order; empty for leaves. */
    public List<Task<H>> children() {
        return Collections.emptyList();
    }

    public final Status tick(Agent<H> agent) {
        if (ticking) {
            throw new IllegalStateException(path + " was ticked while already ticking");
        }
        ticking = true;
        Status status;
        try {
            if (!running) {
                onStart(agent);
            }
            status = onTick(agent);
        } finally {
            ticking = false;
        }
        if (status == null) {
            throw new IllegalStateException(path + " returned no status");
        }
        running = status == Status.RUNNING;
        agent.trace()
            .nodeTicked(path, status);
        return status;
    }

    /** Stops the task if it is running. Does nothing otherwise. */
    public final void halt(Agent<H> agent) {
        if (!running) {
            return;
        }
        running = false;
        onHalt(agent);
        agent.trace()
            .nodeHalted(path);
    }

    protected void onStart(Agent<H> agent) {}

    protected abstract Status onTick(Agent<H> agent);

    protected void onHalt(Agent<H> agent) {}

    /** Asks for control of a channel this tick. Only allowed from inside {@link #onTick}. */
    protected final <R> void request(Agent<H> agent, Channel<R> channel, int priority, R value) {
        if (!ticking) {
            throw new IllegalStateException(path + " requested " + channel + " outside its own tick");
        }
        agent.actuation()
            .submit(channel, path, priority, value);
    }

    protected final <R> void request(Agent<H> agent, Channel<R> channel, R value) {
        request(agent, channel, 0, value);
    }

    @Override
    public String toString() {
        return path;
    }
}
