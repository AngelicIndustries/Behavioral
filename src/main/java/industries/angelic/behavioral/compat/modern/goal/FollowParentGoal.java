package industries.angelic.behavioral.compat.modern.goal;

import java.util.List;

import net.minecraft.entity.passive.EntityAnimal;

import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code FollowParentGoal}: a baby walks to the nearest adult of its class within 8 blocks across and 4 up or down,
 * until it is within 3 blocks, and gives up past 16. No flags, as in modern versions.
 */
public class FollowParentGoal<E extends EntityAnimal> extends ModernGoal<E> {

    private final double speedModifier;
    private EntityAnimal parent;
    private int timeToRecalcPath;

    public FollowParentGoal(String path, NavProfile nav, double speedModifier) {
        super(path, nav);
        this.speedModifier = speedModifier;
    }

    @Override
    public boolean canUse() {
        if (mob.getGrowingAge() >= 0) {
            return false;
        }
        EntityAnimal found = nearestAdult();
        if (found == null || mob.getDistanceSqToEntity(found) < 9.0D) {
            return false;
        }
        parent = found;
        return true;
    }

    protected EntityAnimal nearestAdult() {
        List<?> list = mob.worldObj.getEntitiesWithinAABB(mob.getClass(), mob.boundingBox.expand(8.0D, 4.0D, 8.0D));
        EntityAnimal found = null;
        double best = Double.MAX_VALUE;
        for (Object o : list) {
            EntityAnimal other = (EntityAnimal) o;
            if (other.getGrowingAge() >= 0) {
                double distance = mob.getDistanceSqToEntity(other);
                if (distance <= best) {
                    best = distance;
                    found = other;
                }
            }
        }
        return found;
    }

    @Override
    public boolean canContinueToUse() {
        if (mob.getGrowingAge() >= 0 || !parent.isEntityAlive()) {
            return false;
        }
        double distance = mob.getDistanceSqToEntity(parent);
        return distance >= 9.0D && distance <= 256.0D;
    }

    @Override
    public void start() {
        timeToRecalcPath = 0;
    }

    @Override
    public void stop() {
        parent = null;
    }

    @Override
    public void tick() {
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = adjustedTickDelay(10);
            navigation().moveTo(parent, speedModifier);
        }
    }
}
