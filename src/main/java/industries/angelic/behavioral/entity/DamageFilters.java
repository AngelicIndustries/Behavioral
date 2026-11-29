package industries.angelic.behavioral.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.motion.Angles;

/**
 * Ready-made {@link DamageFilter}s: shields that block blows from the front, invulnerable phases, immunities.
 * Combine them with {@link DamageFilter#or}.
 */
public final class DamageFilters {

    private DamageFilters() {}

    /** Blocks blows whose attacker stands within {@code arc} degrees in front of the mob's body. */
    public static <E extends EntityLiving> DamageFilter<E> fromFront(float arc) {
        return (agent, source, amount) -> {
            Entity attacker = source.getSourceOfDamage();
            if (attacker == null) {
                return false;
            }
            E mob = agent.host();
            float bearing = Angles.yawToward(attacker.posX - mob.posX, attacker.posZ - mob.posZ);
            return Math.abs(Angles.difference(mob.renderYawOffset, bearing)) <= arc / 2;
        };
    }

    /** Blocks everything while the mob remembers {@code key}, e.g. a shield raised by a boss phase. */
    public static <E extends EntityLiving> DamageFilter<E> whileRemembering(Key<?> key) {
        return (agent, source, amount) -> agent.memory()
            .has(key);
    }

    /** Blocks one kind of damage, by vanilla's damage type, such as "arrow" or "inFire". */
    public static <E extends EntityLiving> DamageFilter<E> immuneTo(String damageType) {
        return (agent, source, amount) -> damageType.equals(source.getDamageType());
    }

    /** A blow a filter stopped, posted to the brain's event senses so the mob can react, e.g. with a clang. */
    public static final class Blocked {

        public final DamageSource source;
        public final float amount;

        public Blocked(DamageSource source, float amount) {
            this.source = source;
            this.amount = amount;
        }
    }

    /** For tests and tools: whether a filter would block this blow now. */
    public static <E extends EntityLiving> boolean blocks(DamageFilter<E> filter, Agent<E> agent, DamageSource source,
        float amount) {
        return filter.blocks(agent, source, amount);
    }
}
