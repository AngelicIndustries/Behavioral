package industries.angelic.behavioral.vanilla.ai;

import java.util.List;

import net.minecraft.entity.passive.EntityAnimal;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAIFollowParent}: a baby keeps within 3 to 16 blocks of the nearest adult of its kind. Flags: none. */
public class FollowParent<E extends EntityAnimal> extends MoverGoal<E> {

    private final double speed;
    private EntityAnimal parent;
    private int repath;

    public FollowParent(String path, NavProfile nav, double speed) {
        super(path, nav);
        this.speed = speed;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E child = agent.host();
        if (child.getGrowingAge() >= 0) {
            return false;
        }
        List<?> list = child.worldObj
            .getEntitiesWithinAABB(child.getClass(), child.boundingBox.expand(8.0D, 4.0D, 8.0D));
        EntityAnimal found = null;
        double best = Double.MAX_VALUE;
        for (Object o : list) {
            EntityAnimal adult = (EntityAnimal) o;
            if (adult.getGrowingAge() >= 0) {
                double distance = child.getDistanceSqToEntity(adult);
                if (distance <= best) {
                    best = distance;
                    found = adult;
                }
            }
        }
        if (found == null || best < 9.0D) {
            return false;
        }
        parent = found;
        return true;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        if (!parent.isEntityAlive()) {
            return false;
        }
        double distance = agent.host()
            .getDistanceSqToEntity(parent);
        return distance >= 9.0D && distance <= 256.0D;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        repath = 0;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        parent = null;
        super.onHalt(agent);
    }

    @Override
    protected void update(Agent<E> agent) {
        if (--repath <= 0) {
            repath = 10;
            mover.tryMoveTo(agent, path(), parent, speed);
        }
        walk(agent);
    }
}
