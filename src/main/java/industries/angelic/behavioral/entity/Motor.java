package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.motion.Move;

/** The single writer of a body's locomotion: turns {@link Move} requests into the entity's inputs or motion. */
public interface Motor extends ChannelSink<Move> {

    /** Clears the inputs without moving, e.g. while NoAI is set. */
    void rest();

    /** Makes the motor for one body. */
    @FunctionalInterface
    interface Factory<E extends EntityLiving> {

        Motor create(E body, Behavior<E> behavior);
    }
}
