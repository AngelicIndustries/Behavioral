package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.entity.passive.EntityAnimal;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.Mate;

/**
 * {@code BreedGoal}: an animal in love walks to the nearest partner in love within 8 blocks and, after 3 seconds
 * within 3 blocks of it, has a baby. Subclasses override {@link #breed()}, as modern mobs do for eggs.
 */
public class BreedGoal<E extends EntityAnimal> extends ModernGoal<E> {

    private final double speedModifier;
    private final Class<? extends EntityAnimal> partnerClass;
    protected EntityAnimal partner;
    private int loveTime;

    public BreedGoal(String path, NavProfile nav, double speedModifier) {
        this(path, nav, speedModifier, null);
    }

    /** A partner of another class, or of the mob's own class when null. */
    public BreedGoal(String path, NavProfile nav, double speedModifier, Class<? extends EntityAnimal> partnerClass) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.partnerClass = partnerClass;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!mob.isInLove()) {
            return false;
        }
        partner = getFreePartner();
        return partner != null;
    }

    @Override
    public boolean canContinueToUse() {
        return partner.isEntityAlive() && partner.isInLove() && loveTime < 60;
    }

    @Override
    public void stop() {
        partner = null;
        loveTime = 0;
        navigation().stop();
    }

    @Override
    public void tick() {
        lookControl().setLookAt(partner, 10.0F, mob.getVerticalFaceSpeed());
        navigation().moveTo(partner, speedModifier);
        ++loveTime;
        if (loveTime >= adjustedTickDelay(60) && mob.getDistanceSqToEntity(partner) < 9.0D) {
            breed();
        }
    }

    private EntityAnimal getFreePartner() {
        Class<? extends EntityAnimal> type = partnerClass != null ? partnerClass : mob.getClass();
        List<?> list = mob.worldObj.getEntitiesWithinAABB(type, mob.boundingBox.expand(8.0D, 8.0D, 8.0D));
        double best = Double.MAX_VALUE;
        EntityAnimal found = null;
        for (Object o : list) {
            EntityAnimal other = (EntityAnimal) o;
            double distance = mob.getDistanceSqToEntity(other);
            if (other != mob && mob.canMateWith(other) && distance < best) {
                found = other;
                best = distance;
            }
        }
        return found;
    }

    /** {@code spawnChildFromBreeding}. */
    protected void breed() {
        Mate.breed(mob, partner);
    }
}
