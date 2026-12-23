package industries.angelic.behavioral.entity;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;

/**
 * Ready-made event senses. The mob owns the memory key, so its lifetime is part of the mob's description:
 *
 * <pre>
 * static final Key&lt;EntityLivingBase&gt; ATTACKER = Key.of("attacker", EntityLivingBase.class, Persistence.REDERIVE)
 *     .forgetAfter(200);
 * ...
 * .sense(Senses.hurtBy(ATTACKER).only(Senses::vulnerablePlayer))
 * </pre>
 */
public final class Senses {

    private Senses() {}

    /** Remembers who hurt the entity. Every hit rewrites the entry, so its age is the time since the last hit. */
    public static <E extends EntityLiving> HurtBy<E> hurtBy(Key<EntityLivingBase> key) {
        return new HurtBy<>(key, attacker -> true);
    }

    /**
     * Whether an entity met before is still in the world: not dead, and not unloaded with its chunk either, which
     * leaves it looking alive for good.
     */
    public static boolean present(Entity entity) {
        return !entity.isDead && entity.worldObj.getEntityByID(entity.getEntityId()) == entity;
    }

    /** A player who can actually be hurt: not in creative mode. */
    public static boolean vulnerablePlayer(EntityLivingBase entity) {
        return entity instanceof EntityPlayer && !((EntityPlayer) entity).capabilities.disableDamage;
    }

    public static final class HurtBy<E extends EntityLiving> implements EventSense<E> {

        private final Key<EntityLivingBase> key;
        private final Predicate<EntityLivingBase> filter;

        private HurtBy(Key<EntityLivingBase> key, Predicate<EntityLivingBase> filter) {
            this.key = Objects.requireNonNull(key, "key");
            this.filter = Objects.requireNonNull(filter, "filter");
        }

        /** Only remembers attackers that pass {@code filter}, e.g. {@code Senses::vulnerablePlayer}. */
        public HurtBy<E> only(Predicate<EntityLivingBase> filter) {
            return new HurtBy<>(key, filter);
        }

        @Override
        public void sense(Agent<E> agent, Object event) {
            if (event instanceof Hurt) {
                EntityLivingBase attacker = ((Hurt) event).attacker;
                if (attacker != null && attacker != agent.host() && filter.test(attacker)) {
                    agent.memory()
                        .set(key, attacker);
                }
            }
        }
    }
}
