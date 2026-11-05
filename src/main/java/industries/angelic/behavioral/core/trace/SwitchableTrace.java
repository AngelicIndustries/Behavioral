package industries.angelic.behavioral.core.trace;

import java.util.List;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.channel.Request;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;

/** Forwards to a trace that can be swapped at any time, so recording costs nothing until someone watches. */
public final class SwitchableTrace implements Trace {

    private Trace target = Trace.NONE;

    public Trace target() {
        return target;
    }

    /** Takes effect from the next record; a record in progress is finished on the old target. */
    public void setTarget(Trace target) {
        this.target = target == null ? Trace.NONE : target;
    }

    @Override
    public boolean enabled() {
        return target.enabled();
    }

    @Override
    public void beginTick(long tick) {
        target.beginTick(tick);
    }

    @Override
    public void beginHalt(long tick, String reason) {
        target.beginHalt(tick, reason);
    }

    @Override
    public void nodeTicked(String path, Status status) {
        target.nodeTicked(path, status);
    }

    @Override
    public void nodeHalted(String path) {
        target.nodeHalted(path);
    }

    @Override
    public void requestSubmitted(Request<?> request) {
        target.requestSubmitted(request);
    }

    @Override
    public void requestsDiscarded(List<? extends Request<?>> requests, String reason) {
        target.requestsDiscarded(requests, reason);
    }

    @Override
    public void channelCommitted(Channel<?> channel, Request<?> winner, List<? extends Request<?>> candidates) {
        target.channelCommitted(channel, winner, candidates);
    }

    @Override
    public void memoryWritten(Key<?> key, Object value) {
        target.memoryWritten(key, value);
    }

    @Override
    public void memoryForgotten(Key<?> key, long age) {
        target.memoryForgotten(key, age);
    }

    @Override
    public void decision(String path, String detail) {
        target.decision(path, detail);
    }

    @Override
    public void foreignWrite(String field, String detail) {
        target.foreignWrite(field, detail);
    }

    @Override
    public void end() {
        target.end();
    }
}
