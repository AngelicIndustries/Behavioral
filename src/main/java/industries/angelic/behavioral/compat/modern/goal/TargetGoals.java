package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code TargetGoal}, {@code HurtByTargetGoal} and {@code NearestAttackableTargetGoal}. */
public final class TargetGoals {

    private TargetGoals() {}

    /** {@code TargetGoal}: keeps a target while it lives, is in follow range and was seen in the last 3 seconds. */
    public abstract static class Target<E extends EntityCreature> extends ModernGoal<E> {

        protected final boolean mustSee;
        private int unseenTicks;

        protected Target(String path, NavProfile nav, boolean mustSee) {
            super(path, nav);
            this.mustSee = mustSee;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        protected double getFollowDistance() {
            IAttributeInstance range = mob.getEntityAttribute(SharedMonsterAttributes.followRange);
            return range == null ? 16 : range.getAttributeValue();
        }

        @Override
        public boolean canContinueToUse() {
            EntityLivingBase target = mob.getAttackTarget();
            if (target == null || !target.isEntityAlive()) {
                return false;
            }
            double range = getFollowDistance();
            if (mob.getDistanceSqToEntity(target) > range * range) {
                return false;
            }
            if (mustSee) {
                if (mob.getEntitySenses()
                    .canSee(target)) {
                    unseenTicks = 0;
                } else if (++unseenTicks > 60) {
                    return false;
                }
            }
            return !(target instanceof EntityPlayer) || !((EntityPlayer) target).capabilities.disableDamage;
        }

        @Override
        public void start() {
            unseenTicks = 0;
        }

        @Override
        public void stop() {
            mob.setAttackTarget(null);
        }

        protected boolean canAttack(EntityLivingBase target) {
            return target != null && target != mob
                && target.isEntityAlive()
                && !(target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.disableDamage)
                && (!mustSee || mob.getEntitySenses()
                    .canSee(target));
        }
    }

    /** {@code HurtByTargetGoal}, optionally alerting others of the same class. */
    public static class HurtBy<E extends EntityCreature> extends Target<E> {

        private final boolean alertOthers;
        private int timestamp;

        public HurtBy(String path, NavProfile nav, boolean alertOthers) {
            super(path, nav, false);
            this.alertOthers = alertOthers;
        }

        @Override
        public boolean canUse() {
            return mob.func_142015_aE() != timestamp && canAttack(mob.getAITarget());
        }

        @Override
        public void start() {
            EntityLivingBase attacker = mob.getAITarget();
            mob.setAttackTarget(attacker);
            timestamp = mob.func_142015_aE();
            if (alertOthers) {
                double range = getFollowDistance();
                List<?> others = mob.worldObj.getEntitiesWithinAABB(
                    mob.getClass(),
                    AxisAlignedBB.getBoundingBox(mob.posX, mob.posY, mob.posZ, mob.posX + 1, mob.posY + 1, mob.posZ + 1)
                        .expand(range, 10.0D, range));
                for (Object o : others) {
                    EntityCreature other = (EntityCreature) o;
                    if (other != mob && other.getAttackTarget() == null && !other.isOnSameTeam(attacker)) {
                        other.setAttackTarget(attacker);
                    }
                }
            }
            super.start();
        }
    }

    /** {@code NearestAttackableTargetGoal}: one chance in {@code randomInterval} to target the nearest match. */
    public static class NearestAttackable<E extends EntityCreature, T extends EntityLivingBase> extends Target<E> {

        private final Class<T> targetType;
        private final int randomInterval;
        private final Predicate<T> condition;
        private T found;

        public NearestAttackable(String path, NavProfile nav, Class<T> targetType, boolean mustSee) {
            this(path, nav, targetType, 10, mustSee, target -> true);
        }

        public NearestAttackable(String path, NavProfile nav, Class<T> targetType, int randomInterval, boolean mustSee,
            Predicate<T> condition) {
            super(path, nav, mustSee);
            this.targetType = targetType;
            this.randomInterval = randomInterval;
            this.condition = condition;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean canUse() {
            if (randomInterval > 0 && random().nextInt(randomInterval) != 0) {
                return false;
            }
            double range = getFollowDistance();
            List<?> candidates = mob.worldObj
                .getEntitiesWithinAABB(targetType, mob.boundingBox.expand(range, 4.0D, range));
            double best = Double.MAX_VALUE;
            found = null;
            for (Object o : candidates) {
                T candidate = (T) o;
                double distance = mob.getDistanceSqToEntity(candidate);
                if (distance < best && canAttack(candidate) && condition.test(candidate)) {
                    best = distance;
                    found = candidate;
                }
            }
            return found != null;
        }

        @Override
        public void start() {
            mob.setAttackTarget(found);
            super.start();
        }
    }
}
