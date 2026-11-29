package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Function;

import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.compat.alexsmobs.Follower;
import industries.angelic.behavioral.compat.modern.goal.FollowOwnerGoal;
import industries.angelic.behavioral.compat.modern.goal.SitWhenOrderedToGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code FlyingAIFollowOwner}: a flying pet that {@code shouldFollow} keeps after its owner, its own way through
 * {@link Follower#followEntity} or else by path, and teleports to them, air spots included, from 12 blocks behind.
 * Give it a flyer's navigation profile.
 */
public class FlyingAIFollowOwner<E extends EntityTameable> extends FollowOwnerGoal<E> {

    private final Function<E, Follower> view;

    public FlyingAIFollowOwner(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves) {
        this(path, nav, speed, minDist, maxDist, teleportToLeaves, mob -> (Follower) mob);
    }

    public FlyingAIFollowOwner(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves, Function<E, Follower> view) {
        super(path, nav, speed, minDist, maxDist, teleportToLeaves);
        this.view = view;
    }

    @Override
    public boolean canUse() {
        return !SitWhenOrderedToGoal.isOrderedToSit(mob) && !TameableAIFollowOwner.isInCombat(mob)
            && super.canUse()
            && view.apply(mob)
                .shouldFollow();
    }

    @Override
    public boolean canContinueToUse() {
        return !SitWhenOrderedToGoal.isOrderedToSit(mob) && !TameableAIFollowOwner.isInCombat(mob)
            && owner != null
            && mob.getDistanceSqToEntity(owner) > stopDistance * stopDistance;
    }

    @Override
    public void tick() {
        lookControl().setLookAt(owner, 10.0F, mob.getVerticalFaceSpeed());
        if (--timeToRecalcPath <= 0) {
            timeToRecalcPath = 10;
            if (!mob.getLeashed() && mob.ridingEntity == null) {
                if (mob.getDistanceSqToEntity(owner) >= 144.0D) {
                    teleportToOwner();
                }
                if (!view.apply(mob)
                    .followEntity(mob, owner, speedModifier, controls())) {
                    navigation().moveTo(owner, speedModifier);
                }
            }
        }
    }
}
