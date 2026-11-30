package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code MeleeAttackGoal} as modern Minecraft has it: chase the target, re-pathing every 4 to 10 ticks, and hit it
 * within reach once the 20-tick cooldown is over. Subclasses override {@link #checkAndPerformAttack} and
 * {@link #getAttackReachSqr} as modern mobs do.
 */
public class MeleeAttackGoal<E extends EntityCreature> extends ModernGoal<E> {

    protected final double speedModifier;
    private final boolean followingTargetEvenIfNotSeen;
    private double pathedTargetX;
    private double pathedTargetY;
    private double pathedTargetZ;
    private int ticksUntilNextPathRecalculation;
    private int ticksUntilNextAttack;
    private long lastCanUseCheck;

    public MeleeAttackGoal(String path, NavProfile nav, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.followingTargetEvenIfNotSeen = followingTargetEvenIfNotSeen;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        long time = mob.worldObj.getTotalWorldTime();
        if (time - lastCanUseCheck < 20L) {
            return false;
        }
        lastCanUseCheck = time;
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (navigation().moveTo(target, speedModifier)) {
            return true;
        }
        return getAttackReachSqr(target) >= distanceSq(target);
    }

    @Override
    public boolean canContinueToUse() {
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (!followingTargetEvenIfNotSeen) {
            return !navigation().isDone();
        }
        if (!mob.isWithinHomeDistance(
            MathHelper.floor_double(target.posX),
            MathHelper.floor_double(target.posY),
            MathHelper.floor_double(target.posZ))) {
            return false;
        }
        return !(target instanceof EntityPlayer) || !((EntityPlayer) target).capabilities.disableDamage;
    }

    @Override
    public void start() {
        EntityLivingBase target = mob.getAttackTarget();
        if (navigation().isDone() && target != null) {
            navigation().moveTo(target, speedModifier);
        }
        ticksUntilNextPathRecalculation = 0;
        ticksUntilNextAttack = 0;
    }

    @Override
    public void stop() {
        EntityLivingBase target = mob.getAttackTarget();
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.disableDamage) {
            mob.setAttackTarget(null);
        }
        navigation().stop();
    }

    @Override
    public void tick() {
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null) {
            return;
        }
        lookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = distanceSq(target);
        ticksUntilNextPathRecalculation = Math.max(ticksUntilNextPathRecalculation - 1, 0);
        boolean moved = pathedTargetX == 0.0D && pathedTargetY == 0.0D && pathedTargetZ == 0.0D
            || target.getDistanceSq(pathedTargetX, pathedTargetY, pathedTargetZ) >= 1.0D
            || random().nextFloat() < 0.05F;
        if ((followingTargetEvenIfNotSeen || mob.getEntitySenses()
            .canSee(target)) && ticksUntilNextPathRecalculation <= 0 && moved) {
            pathedTargetX = target.posX;
            pathedTargetY = target.boundingBox.minY;
            pathedTargetZ = target.posZ;
            ticksUntilNextPathRecalculation = 4 + random().nextInt(7);
            if (distance > 1024.0D) {
                ticksUntilNextPathRecalculation += 10;
            } else if (distance > 256.0D) {
                ticksUntilNextPathRecalculation += 5;
            }
            if (!navigation().moveTo(target, speedModifier)) {
                ticksUntilNextPathRecalculation += 15;
            }
        }
        ticksUntilNextAttack = Math.max(ticksUntilNextAttack - 1, 0);
        checkAndPerformAttack(target, distance);
    }

    protected void checkAndPerformAttack(EntityLivingBase target, double distanceSq) {
        if (distanceSq <= getAttackReachSqr(target) && ticksUntilNextAttack <= 0) {
            resetAttackCooldown();
            mob.swingItem();
            mob.attackEntityAsMob(target);
        }
    }

    protected void resetAttackCooldown() {
        ticksUntilNextAttack = 20;
    }

    protected double getAttackReachSqr(EntityLivingBase target) {
        return mob.width * 2.0F * mob.width * 2.0F + target.width;
    }

    private double distanceSq(EntityLivingBase target) {
        return mob.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
