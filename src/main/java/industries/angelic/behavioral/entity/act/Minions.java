package industries.angelic.behavioral.entity.act;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;

/**
 * A master's summoned minions: spawned on open ground nearby, capped in number, sent after the master's target, and
 * dismissed when the master dies (register {@link #dismissOnDeath} as a death hook). Kept in the master's memory.
 */
public final class Minions {

    private final List<EntityLiving> alive = new ArrayList<>();

    /** A memory key for one kind of minion; transient, since minions don't outlive a reload. */
    public static Key<Minions> key(String name) {
        return Key.of(name, Minions.class, Persistence.TRANSIENT);
    }

    /** The minions under {@code key}, made on first use. */
    public static Minions of(Agent<?> agent, Key<Minions> key) {
        Minions minions = agent.memory()
            .get(key);
        if (minions == null) {
            minions = new Minions();
            agent.memory()
                .set(key, minions);
        }
        return minions;
    }

    /** How many are still alive. */
    public int count() {
        Iterator<EntityLiving> it = alive.iterator();
        while (it.hasNext()) {
            if (!it.next()
                .isEntityAlive()) {
                it.remove();
            }
        }
        return alive.size();
    }

    /**
     * Summons up to {@code count} minions within {@code radius} of the master, never more than {@code cap} alive.
     *
     * @return how many were summoned
     */
    public int summon(EntityLiving master, Function<World, ? extends EntityLiving> factory, int count, int cap,
        double radius) {
        int room = Math.min(count, cap - count());
        int summoned = 0;
        Random random = master.getRNG();
        for (int i = 0; i < room; i++) {
            EntityLiving minion = factory.apply(master.worldObj);
            for (int attempt = 0; attempt < 10; attempt++) {
                double x = master.posX + (random.nextDouble() * 2 - 1) * radius;
                double z = master.posZ + (random.nextDouble() * 2 - 1) * radius;
                int y = MathHelper.floor_double(master.boundingBox.minY);
                minion.setLocationAndAngles(x, y, z, random.nextFloat() * 360f, 0f);
                if (minion.worldObj.getCollidingBoundingBoxes(minion, minion.boundingBox)
                    .isEmpty()
                    && !minion.worldObj.isAnyLiquid(minion.boundingBox)
                    && minion.worldObj.getBlock(MathHelper.floor_double(x), y - 1, MathHelper.floor_double(z))
                        .getMaterial()
                        .blocksMovement()) {
                    master.worldObj.spawnEntityInWorld(minion);
                    minion.spawnExplosionParticle();
                    if (master.getAttackTarget() != null) {
                        minion.setAttackTarget(master.getAttackTarget());
                    }
                    alive.add(minion);
                    summoned++;
                    break;
                }
            }
        }
        return summoned;
    }

    /** Sends every minion after a target. */
    public void attack(EntityLivingBase target) {
        for (EntityLiving minion : alive) {
            if (minion.isEntityAlive()) {
                minion.setAttackTarget(target);
            }
        }
    }

    /** Removes every minion, with a puff. */
    public void dismiss() {
        for (Entity minion : alive) {
            if (minion.isEntityAlive() && minion instanceof EntityLiving) {
                ((EntityLiving) minion).spawnExplosionParticle();
                minion.setDead();
            }
        }
        alive.clear();
    }

    /** A death hook that dismisses the minions under {@code key}. */
    public static <E extends EntityLiving> java.util.function.Consumer<Agent<E>> dismissOnDeath(Key<Minions> key) {
        return agent -> {
            Minions minions = agent.memory()
                .get(key);
            if (minions != null) {
                minions.dismiss();
            }
        };
    }
}
