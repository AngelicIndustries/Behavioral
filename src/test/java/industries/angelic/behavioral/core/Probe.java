package industries.angelic.behavioral.core;

import java.util.HashMap;
import java.util.Map;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/** A scripted action that counts its lifecycle calls and can request a channel every tick. */
final class Probe extends Task<TestBody> {

    int starts;
    int ticks;
    int halts;
    Status next = Status.RUNNING;
    private Channel<Float> channel;
    private int priority;
    private float value;

    Probe(String path) {
        super(path);
    }

    Probe requesting(Channel<Float> channel, int priority, float value) {
        this.channel = channel;
        this.priority = priority;
        this.value = value;
        return this;
    }

    Probe returning(Status status) {
        next = status;
        return this;
    }

    @Override
    protected void onStart(Agent<TestBody> agent) {
        starts++;
    }

    @Override
    protected Status onTick(Agent<TestBody> agent) {
        ticks++;
        if (channel != null) {
            request(agent, channel, priority, value);
        }
        return next;
    }

    @Override
    protected void onHalt(Agent<TestBody> agent) {
        halts++;
    }

    /** Hands out probe actions and keeps the instances so tests can script and inspect them. */
    static final class Probes {

        private final Map<String, Probe> byName = new HashMap<>();

        Node<TestBody> action(String name) {
            return Nodes.action(name, path -> {
                Probe probe = new Probe(path);
                byName.put(name, probe);
                return probe;
            });
        }

        Probe get(String name) {
            Probe probe = byName.get(name);
            if (probe == null) {
                throw new IllegalArgumentException("No probe named " + name);
            }
            return probe;
        }
    }
}
