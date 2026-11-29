package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.core.Agent;

/**
 * Decides that a blow doesn't land at all: a raised shield, armour plating on one side, an invulnerable phase. The
 * hit is cancelled before any damage, knockback or hurt animation, and a {@link DamageFilters.Blocked} event reaches
 * the brain. See {@link DamageFilters}.
 */
@FunctionalInterface
public interface DamageFilter<E extends EntityLiving> {

    boolean blocks(Agent<E> agent, DamageSource source, float amount);

    default DamageFilter<E> or(DamageFilter<E> other) {
        return (agent, source, amount) -> blocks(agent, source, amount) || other.blocks(agent, source, amount);
    }
}
