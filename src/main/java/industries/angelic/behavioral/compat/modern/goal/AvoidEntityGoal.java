package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AvoidEntityGoal}: runs from the nearest visible entity of a class within {@code maxDist} (3 blocks up or
 * down) to a random spot up to 16 blocks farther from it, sprinting once it is within 7 blocks. Creative players
 * aren't feared unless the predicate on them says so.
 */
public class AvoidEntityGoal<E extends EntityLiving, T extends EntityLivingBase> extends ModernGoal<E> {

    protected final Class<T> avoidClass;
    protected final float maxDist;
    private final double walkSpeedModifier;
    private final double sprintSpeedModifier;
    private final Predicate<EntityLivingBase> avoidPredicate;
    protected T toAvoid;
    private Vec3 refuge;

    public AvoidEntityGoal(String path, NavProfile nav, Class<T> avoidClass, float maxDist, double walkSpeedModifier,
        double sprintSpeedModifier) {
        this(path, nav, avoidClass, maxDist, walkSpeedModifier, sprintSpeedModifier, AvoidEntityGoal::notCreative);
    }

    /** Modern's longest form: a condition on what to fear, and one on whether to fear it now. */
    public AvoidEntityGoal(String path, NavProfile nav, Class<T> avoidClass, Predicate<EntityLivingBase> avoidPredicate,
        float maxDist, double walkSpeedModifier, double sprintSpeedModifier,
        Predicate<EntityLivingBase> predicateOnAvoidEntity) {
        this(
            path,
            nav,
            avoidClass,
            maxDist,
            walkSpeedModifier,
            sprintSpeedModifier,
            avoidPredicate.and(predicateOnAvoidEntity));
    }

    public AvoidEntityGoal(String path, NavProfile nav, Class<T> avoidClass, float maxDist, double walkSpeedModifier,
        double sprintSpeedModifier, Predicate<EntityLivingBase> avoidPredicate) {
        super(path, nav);
        this.avoidClass = avoidClass;
        this.maxDist = maxDist;
        this.walkSpeedModifier = walkSpeedModifier;
        this.sprintSpeedModifier = sprintSpeedModifier;
        this.avoidPredicate = avoidPredicate;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    /** Modern's {@code EntitySelector.NO_CREATIVE_OR_SPECTATOR}. */
    public static boolean notCreative(EntityLivingBase entity) {
        return !(entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.disableDamage);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean canUse() {
        List<?> list = mob.worldObj.getEntitiesWithinAABB(avoidClass, mob.boundingBox.expand(maxDist, 3.0D, maxDist));
        toAvoid = null;
        double best = (double) maxDist * maxDist;
        for (Object o : list) {
            T candidate = (T) o;
            double distance = mob.getDistanceSqToEntity(candidate);
            if (candidate != mob && candidate.isEntityAlive()
                && distance < best
                && avoidPredicate.test(candidate)
                && mob.getEntitySenses()
                    .canSee(candidate)) {
                best = distance;
                toAvoid = candidate;
            }
        }
        if (toAvoid == null) {
            return false;
        }
        refuge = RandomPos.away(mob, navProfile(), 16, 7, RandomPos.Where.ANY, toAvoid.posX, toAvoid.posZ);
        return refuge != null
            && toAvoid.getDistanceSq(refuge.xCoord, refuge.yCoord, refuge.zCoord) >= toAvoid.getDistanceSqToEntity(mob);
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone();
    }

    @Override
    public void start() {
        navigation().moveTo(refuge.xCoord, refuge.yCoord, refuge.zCoord, walkSpeedModifier);
    }

    @Override
    public void stop() {
        toAvoid = null;
    }

    @Override
    public void tick() {
        navigation()
            .setSpeedModifier(mob.getDistanceSqToEntity(toAvoid) < 49.0D ? sprintSpeedModifier : walkSpeedModifier);
    }
}
