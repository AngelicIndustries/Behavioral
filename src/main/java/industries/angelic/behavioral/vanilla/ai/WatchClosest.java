package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;

/** {@code EntityAIWatchClosest}: now and then looks at the nearest entity of a class for two to four seconds. */
public class WatchClosest<E extends EntityLiving> extends Goal<E> {

    private final Class<? extends Entity> watched;
    private final float maxDistance;
    private final float chance;
    /** What it looks at; a subclass that picks it itself sets this in {@code canStart}. */
    protected Entity closest;
    private int lookTime;

    public WatchClosest(String path, Class<? extends Entity> watched, float maxDistance) {
        this(path, watched, maxDistance, 0.02F);
    }

    public WatchClosest(String path, Class<? extends Entity> watched, float maxDistance, float chance) {
        super(path);
        this.watched = watched;
        this.maxDistance = maxDistance;
        this.chance = chance;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (entity.getRNG()
            .nextFloat() >= chance) {
            return false;
        }
        if (entity.getAttackTarget() != null) {
            closest = entity.getAttackTarget();
        }
        if (watched == EntityPlayer.class) {
            closest = entity.worldObj.getClosestPlayerToEntity(entity, maxDistance);
        } else {
            closest = entity.worldObj.findNearestEntityWithinAABB(
                watched,
                entity.boundingBox.expand(maxDistance, 3.0D, maxDistance),
                entity);
        }
        return closest != null;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return closest.isEntityAlive() && agent.host()
            .getDistanceSqToEntity(closest) <= maxDistance * maxDistance && lookTime > 0;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        lookTime = 40 + agent.host()
            .getRNG()
            .nextInt(40);
    }

    @Override
    protected void update(Agent<E> agent) {
        request(
            agent,
            Walker.LOOK,
            Look.at(closest.posX, closest.posY + closest.getEyeHeight(), closest.posZ)
                .withRates(
                    10.0F,
                    agent.host()
                        .getVerticalFaceSpeed()));
        --lookTime;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        closest = null;
    }
}
