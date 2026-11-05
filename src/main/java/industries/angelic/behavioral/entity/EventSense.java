package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;

/**
 * Turns events that happened to the entity, such as being hurt, into memory. Events are queued as they happen and
 * sensed at the start of the brain's next tick, before the behaviour decides.
 */
@FunctionalInterface
public interface EventSense<E extends EntityLiving> {

    /** Called once per queued event, in the order they happened. Ignore events of other types. */
    void sense(Agent<E> agent, Object event);
}
