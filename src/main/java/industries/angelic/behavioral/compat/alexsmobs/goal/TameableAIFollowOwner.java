package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Function;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.compat.alexsmobs.Follower;
import industries.angelic.behavioral.compat.modern.goal.FollowOwnerGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code TameableAIFollowOwner}: {@code FollowOwnerGoal} while the pet {@code shouldFollow} and isn't fighting near its
 * owner.
 */
public class TameableAIFollowOwner<E extends EntityTameable> extends FollowOwnerGoal<E> {

    private final Function<E, Follower> view;

    public TameableAIFollowOwner(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves) {
        this(path, nav, speed, minDist, maxDist, teleportToLeaves, mob -> (Follower) mob);
    }

    public TameableAIFollowOwner(String path, NavProfile nav, double speed, float minDist, float maxDist,
        boolean teleportToLeaves, Function<E, Follower> view) {
        super(path, nav, speed, minDist, maxDist, teleportToLeaves);
        this.view = view;
    }

    @Override
    public boolean canUse() {
        return super.canUse() && view.apply(mob)
            .shouldFollow() && !isInCombat(mob);
    }

    @Override
    public boolean canContinueToUse() {
        return super.canContinueToUse() && view.apply(mob)
            .shouldFollow() && !isInCombat(mob);
    }

    /** Fighting within 30 blocks of its owner. */
    static boolean isInCombat(EntityTameable pet) {
        EntityLivingBase owner = pet.getOwner();
        EntityLivingBase target = pet.getAttackTarget();
        return owner != null && pet.getDistanceToEntity(owner) < 30.0F && target != null && target.isEntityAlive();
    }
}
