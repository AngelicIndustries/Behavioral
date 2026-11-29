package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.List;

import net.minecraft.entity.passive.EntityAnimal;

import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIRideParent}: a baby walks to the nearest adult of its class within 8 blocks across and 4 up or
 * down that carries no one, and climbs on once within 2 blocks. No flags, as in Alex's Mobs.
 */
public class AnimalAIRideParent<E extends EntityAnimal> extends ModernGoal<E> {

    private final double moveSpeed;
    private EntityAnimal parent;
    private int delayCounter;

    public AnimalAIRideParent(String path, NavProfile nav, double moveSpeed) {
        super(path, nav);
        this.moveSpeed = moveSpeed;
    }

    @Override
    public boolean canUse() {
        if (mob.getGrowingAge() >= 0 || mob.ridingEntity != null) {
            return false;
        }
        List<?> list = mob.worldObj.getEntitiesWithinAABB(mob.getClass(), mob.boundingBox.expand(8.0D, 4.0D, 8.0D));
        EntityAnimal found = null;
        double best = Double.MAX_VALUE;
        for (Object o : list) {
            EntityAnimal other = (EntityAnimal) o;
            if (other.getGrowingAge() >= 0 && other.riddenByEntity == null) {
                double distance = mob.getDistanceSqToEntity(other);
                if (distance <= best) {
                    best = distance;
                    found = other;
                }
            }
        }
        if (found == null || best < 2.0D) {
            return false;
        }
        parent = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (mob.getGrowingAge() >= 0 || parent == null
            || !parent.isEntityAlive()
            || parent.riddenByEntity != null
            || mob.ridingEntity != null) {
            return false;
        }
        double distance = mob.getDistanceSqToEntity(parent);
        return distance >= 2.0D && distance <= 256.0D;
    }

    @Override
    public void start() {
        delayCounter = 0;
    }

    @Override
    public void stop() {
        parent = null;
    }

    @Override
    public void tick() {
        if (--delayCounter <= 0) {
            delayCounter = 10;
            navigation().moveTo(parent, moveSpeed);
        }
        if (mob.getDistanceToEntity(parent) < 2.0F && mob.ridingEntity == null && parent.riddenByEntity == null) {
            mob.mountEntity(parent);
            navigation().stop();
        }
    }
}
