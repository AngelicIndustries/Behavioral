package industries.angelic.behavioral.compat.modern.goal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.NeutralMob;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code TargetGoal}, {@code HurtByTargetGoal}, {@code NearestAttackableTargetGoal}, {@code OwnerHurtByTargetGoal},
 * {@code OwnerHurtTargetGoal} and {@code ResetUniversalAngerTargetGoal}.
 */
public final class TargetGoals {

    private TargetGoals() {}

    /** {@code TargetGoal}: keeps a target while it lives, is in follow range and was seen in the last 3 seconds. */
    public abstract static class Target<E extends EntityCreature> extends ModernGoal<E> {

        protected final boolean mustSee;
        private final boolean mustReach;
        private int unseenTicks;
        private int reachCache;
        private int reachTargetId;
        private int reachCacheTime;

        protected Target(String path, NavProfile nav, boolean mustSee) {
            this(path, nav, mustSee, false);
        }

        /** {@code mustReach}: only targets a path ends within 1.5 blocks of, checked every 10 to 14 ticks. */
        protected Target(String path, NavProfile nav, boolean mustSee, boolean mustReach) {
            super(path, nav);
            this.mustSee = mustSee;
            this.mustReach = mustReach;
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
                } else if (++unseenTicks > reducedTickDelay(60)) {
                    return false;
                }
            }
            return !(target instanceof EntityPlayer) || !((EntityPlayer) target).capabilities.disableDamage;
        }

        @Override
        public void start() {
            unseenTicks = 0;
            reachCache = 0;
            reachCacheTime = 0;
        }

        @Override
        public void stop() {
            mob.setAttackTarget(null);
        }

        protected boolean canAttack(EntityLivingBase target) {
            return canAttack(target, mustSee);
        }

        protected boolean canAttack(EntityLivingBase target, boolean see) {
            if (target == null || target == mob
                || !target.isEntityAlive()
                || target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.disableDamage
                || mob.isOnSameTeam(target)
                || see && !mob.getEntitySenses()
                    .canSee(target)) {
                return false;
            }
            if (mustReach) {
                // A single scan can consider several candidates. A path to one says nothing about the next.
                if (reachCache == 0 || reachTargetId != target.getEntityId() || --reachCacheTime <= 0) {
                    reachTargetId = target.getEntityId();
                    reachCache = canReach(target) ? 1 : 2;
                }
                return reachCache == 1;
            }
            return true;
        }

        private boolean canReach(EntityLivingBase target) {
            reachCacheTime = reducedTickDelay(10 + random().nextInt(5));
            Path path = navigation().createPath(target);
            if (path == null) {
                return false;
            }
            // From where the body would stand at the end, as modern's node is the block under its middle; ours is
            // the corner of a wide body's footprint.
            int end = path.length() - 1;
            double dx = path.centerX(end) - target.posX;
            double dz = path.centerZ(end) - target.posZ;
            return dx * dx + dz * dz <= 2.25D;
        }
    }

    /**
     * {@code HurtByTargetGoal}: targets what last hurt it, unless that is of a class in {@code ignoreDamageFrom}, and
     * optionally alerts others of its class within the follow range (10 blocks up or down) that have no target.
     */
    public static class HurtBy<E extends EntityCreature> extends Target<E> {

        private final boolean alertOthers;
        private final Class<?>[] ignoreDamageFrom;
        private int timestamp;

        public HurtBy(String path, NavProfile nav, boolean alertOthers, Class<?>... ignoreDamageFrom) {
            super(path, nav, false);
            this.alertOthers = alertOthers;
            this.ignoreDamageFrom = ignoreDamageFrom;
        }

        @Override
        public boolean canUse() {
            EntityLivingBase attacker = mob.getAITarget();
            if (mob.func_142015_aE() == timestamp || attacker == null) {
                return false;
            }
            if (attacker instanceof EntityPlayer && NeutralMob.rule(mob.worldObj, "universalAnger", false)) {
                return false;
            }
            for (Class<?> ignored : ignoreDamageFrom) {
                if (ignored.isInstance(attacker)) {
                    return false;
                }
            }
            return canAttack(attacker, false);
        }

        @Override
        public void start() {
            mob.setAttackTarget(mob.getAITarget());
            timestamp = mob.func_142015_aE();
            if (alertOthers) {
                alertOthers();
            }
            super.start();
        }

        protected void alertOthers() {
            EntityLivingBase attacker = mob.getAITarget();
            double range = getFollowDistance();
            List<?> others = mob.worldObj.getEntitiesWithinAABB(
                mob.getClass(),
                AxisAlignedBB.getBoundingBox(mob.posX, mob.posY, mob.posZ, mob.posX + 1, mob.posY + 1, mob.posZ + 1)
                    .expand(range, 10.0D, range));
            for (Object o : others) {
                EntityCreature other = (EntityCreature) o;
                if (other != mob && other.getAttackTarget() == null
                    && !(mob instanceof EntityTameable
                        && ((EntityTameable) mob).getOwner() != ((EntityTameable) other).getOwner())
                    && !other.isOnSameTeam(attacker)) {
                    alertOther(other, attacker);
                }
            }
        }

        protected void alertOther(EntityCreature other, EntityLivingBase target) {
            other.setAttackTarget(target);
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
            this(path, nav, targetType, randomInterval, mustSee, false, condition);
        }

        public NearestAttackable(String path, NavProfile nav, Class<T> targetType, int randomInterval, boolean mustSee,
            boolean mustReach, Predicate<T> condition) {
            super(path, nav, mustSee, mustReach);
            this.targetType = targetType;
            this.randomInterval = randomInterval;
            this.condition = condition;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean canUse() {
            if (randomInterval > 0 && random().nextInt(reducedTickDelay(randomInterval)) != 0) {
                return false;
            }
            double range = getFollowDistance();
            List<?> candidates = mob.worldObj.getEntitiesWithinAABB(targetType, getTargetSearchArea(range));
            // TargetingConditions.range: the box reaches further than the follow range at its corners and up
            // and down, and a target beyond the range would be dropped at once.
            double reach = Math.max(range, 2.0D) * Math.max(range, 2.0D);
            List<T> suitable = new ArrayList<>();
            for (Object o : candidates) {
                T candidate = (T) o;
                if (mob.getDistanceSqToEntity(candidate) <= reach && candidate != mob
                    && candidate.isEntityAlive()
                    && condition.test(candidate)) {
                    suitable.add(candidate);
                }
            }
            // Nearest first: canAttack may cast a sight ray and search a path, so it stops at the first that passes.
            suitable.sort(Comparator.comparingDouble(mob::getDistanceSqToEntity));
            found = null;
            for (int i = 0; i < suitable.size() && found == null; i++) {
                if (canAttack(suitable.get(i))) {
                    found = suitable.get(i);
                }
            }
            return found != null;
        }

        /** Where to look: the follow range across and 4 blocks up or down. */
        protected AxisAlignedBB getTargetSearchArea(double range) {
            return mob.boundingBox.expand(range, 4.0D, range);
        }

        @Override
        public void start() {
            mob.setAttackTarget(found);
            super.start();
        }
    }

    /** {@code OwnerHurtByTargetGoal}: a tamed pet not told to sit targets what last hurt its owner. */
    public static class OwnerHurtBy<E extends EntityTameable> extends Target<E> {

        private EntityLivingBase attacker;
        private int timestamp;

        public OwnerHurtBy(String path, NavProfile nav) {
            super(path, nav, false);
        }

        @Override
        public boolean canUse() {
            if (!mob.isTamed() || SitWhenOrderedToGoal.isOrderedToSit(mob)) {
                return false;
            }
            EntityLivingBase owner = mob.getOwner();
            if (owner == null) {
                return false;
            }
            attacker = owner.getAITarget();
            return owner.func_142015_aE() != timestamp && canAttack(attacker, true)
                && mob.func_142018_a(attacker, owner);
        }

        @Override
        public void start() {
            mob.setAttackTarget(attacker);
            EntityLivingBase owner = mob.getOwner();
            if (owner != null) {
                timestamp = owner.func_142015_aE();
            }
            super.start();
        }
    }

    /** {@code OwnerHurtTargetGoal}: a tamed pet not told to sit targets what its owner last hit. */
    public static class OwnerHurt<E extends EntityTameable> extends Target<E> {

        private EntityLivingBase attacked;
        private int timestamp;

        public OwnerHurt(String path, NavProfile nav) {
            super(path, nav, false);
        }

        @Override
        public boolean canUse() {
            if (!mob.isTamed() || SitWhenOrderedToGoal.isOrderedToSit(mob)) {
                return false;
            }
            EntityLivingBase owner = mob.getOwner();
            if (owner == null) {
                return false;
            }
            attacked = owner.getLastAttacker();
            return owner.getLastAttackerTime() != timestamp && canAttack(attacked, true)
                && mob.func_142018_a(attacked, owner);
        }

        @Override
        public void start() {
            mob.setAttackTarget(attacked);
            EntityLivingBase owner = mob.getOwner();
            if (owner != null) {
                timestamp = owner.getLastAttackerTime();
            }
            super.start();
        }
    }

    /**
     * {@code ResetUniversalAngerTargetGoal}: under the {@code universalAnger} game rule, a neutral mob hit by a
     * player is angry at every player instead, and so are others of its kind nearby if {@code alertOthers}. Without
     * the rule it never runs.
     */
    public static class ResetUniversalAnger<E extends EntityCreature & NeutralMob> extends ModernGoal<E> {

        private final boolean alertOthers;
        private int lastHurtByPlayerTimestamp;

        public ResetUniversalAnger(String path, NavProfile nav, boolean alertOthers) {
            super(path, nav);
            this.alertOthers = alertOthers;
        }

        @Override
        public boolean canUse() {
            return NeutralMob.rule(mob.worldObj, "universalAnger", false) && mob.getAITarget() instanceof EntityPlayer
                && mob.func_142015_aE() > lastHurtByPlayerTimestamp;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void start() {
            lastHurtByPlayerTimestamp = mob.func_142015_aE();
            NeutralMob.forgetCurrentTargetAndRefreshUniversalAnger(mob);
            if (alertOthers) {
                IAttributeInstance follow = mob.getEntityAttribute(SharedMonsterAttributes.followRange);
                double range = follow == null ? 16 : follow.getAttributeValue();
                List<?> others = mob.worldObj.getEntitiesWithinAABB(
                    mob.getClass(),
                    AxisAlignedBB.getBoundingBox(mob.posX, mob.posY, mob.posZ, mob.posX + 1, mob.posY + 1, mob.posZ + 1)
                        .expand(range, 10.0D, range));
                for (Object o : others) {
                    if (o != mob) {
                        NeutralMob.forgetCurrentTargetAndRefreshUniversalAnger((E) o);
                    }
                }
            }
        }
    }

    /** {@code NonTameRandomTargetGoal}: {@code NearestAttackableTargetGoal} for a pet only while it is wild. */
    public static class NonTameRandom<E extends EntityTameable, T extends EntityLivingBase>
        extends NearestAttackable<E, T> {

        public NonTameRandom(String path, NavProfile nav, Class<T> targetType, boolean mustSee,
            Predicate<T> condition) {
            super(path, nav, targetType, 10, mustSee, condition);
        }

        @Override
        public boolean canUse() {
            return !mob.isTamed() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !mob.isTamed() && super.canContinueToUse();
        }
    }
}
