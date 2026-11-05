package industries.angelic.behavioral.core.trace;

import java.util.List;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.channel.Request;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Status;

/** Receives everything an agent decides, for the debug overlay, file dumps and tests. */
public interface Trace {

    /** Records nothing. */
    Trace NONE = new Trace() {};

    /** False when nothing is recorded, so callers can skip building expensive details. */
    default boolean enabled() {
        return false;
    }

    default void beginTick(long tick) {}

    /** Starts a record for a halt outside a tick, such as NoAI, death or unload. */
    default void beginHalt(long tick, String reason) {}

    default void nodeTicked(String path, Status status) {}

    default void nodeHalted(String path) {}

    default void requestSubmitted(Request<?> request) {}

    default void requestsDiscarded(List<? extends Request<?>> requests, String reason) {}

    /** {@code winner} is null when nothing was requested or the arbiter chose nothing. */
    default void channelCommitted(Channel<?> channel, Request<?> winner, List<? extends Request<?>> candidates) {}

    /** {@code value} is null when the entry was removed. */
    default void memoryWritten(Key<?> key, Object value) {}

    /** An entry with a lifetime was forgotten after {@code age} ticks without a write. */
    default void memoryForgotten(Key<?> key, long age) {}

    /** Why a selector chose, kept or switched what it runs. */
    default void decision(String path, String detail) {}

    /** A body field changed although its channel didn't write it, e.g. another mod setting the yaw. */
    default void foreignWrite(String field, String detail) {}

    default void end() {}
}
