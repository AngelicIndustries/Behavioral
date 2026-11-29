package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Function;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.compat.alexsmobs.Follower;
import industries.angelic.behavioral.compat.modern.goal.FollowOwnerGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code TameableAIFollowOwnerWater}: a water pet's follow: like {@code TameableAIFollowOwner}, but it doesn't stop
 * for sitting, leads or rides, waits while it has a target, and teleports into water as well as onto land, which
 * the pet's navigation profile decides (give it an amphibious one).
 */
public class TameableAIFollowOwnerWater<E extends EntityTameable> extends FollowOwnerGoal<E> {

    private final Function<E, Follower> view;

    public TameableAIFollowOwnerWater(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves) {
        this(path, nav, speed, minDist, maxDist, teleportToLeaves, mob -> (Follower) mob);
    }

    public TameableAIFollowOwnerWater(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves, Function<E, Follower> view) {
        super(path, nav, speed, minDist, maxDist, teleportToLeaves);
        this.view = view;
    }

    @Override
    protected boolean unableToMove() {
        return false;
    }

    private boolean hasTarget() {
        EntityLivingBase target = mob.getAttackTarget();
        return target != null && target.isEntityAlive();
    }

    @Override
    public boolean canUse() {
        return view.apply(mob)
            .shouldFollow() && !TameableAIFollowOwner.isInCombat(mob)
            && !hasTarget()
            && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return view.apply(mob)
            .shouldFollow() && !TameableAIFollowOwner.isInCombat(mob)
            && !hasTarget()
            && super.canContinueToUse();
    }

    @Override
    public void tick() {
        lookControl().setLookAt(owner, 10.0F, mob.getVerticalFaceSpeed());
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = 10;
            if (!mob.getLeashed() && mob.ridingEntity == null) {
                if (mob.getDistanceSqToEntity(owner) >= 144.0D) {
                    teleportToOwner();
                } else {
                    navigation().moveTo(owner, speedModifier);
                }
            }
        }
    }
}
