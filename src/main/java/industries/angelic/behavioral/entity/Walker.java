package industries.angelic.behavioral.entity;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;

/** The channels of a walking body. */
public final class Walker {

    /** Body yaw, locomotion and jumping. Written only by the body's {@link Motor}. */
    public static final Channel<Move> MOVE = Channel.highestPriority("move", Move.class);

    /** Head yaw and pitch. Written only by {@link LookController}. */
    public static final Channel<Look> LOOK = Channel.highestPriority("look", Look.class);

    private Walker() {}
}
