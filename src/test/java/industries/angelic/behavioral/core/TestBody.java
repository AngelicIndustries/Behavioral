package industries.angelic.behavioral.core;

import industries.angelic.behavioral.core.channel.Channel;

/** A stand-in for an entity. */
final class TestBody {

    static final Channel<Float> YAW = Channel.highestPriority("yaw", Float.class);
    static final Channel<Float> SPEED = Channel.highestPriority("speed", Float.class);

    boolean threatened;
    boolean inRange;
}
