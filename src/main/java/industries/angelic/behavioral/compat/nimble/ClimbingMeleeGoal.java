package industries.angelic.behavioral.compat.nimble;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.compat.modern.goal.MeleeAttackGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.nimblespiders.common.entity.mob.SpiderClimber;
import industries.angelic.nimblespiders.common.entity.movement.AdvancedWalkNodeProcessor;

/**
 * Melee for a mob that climbs with Nimble Spiders: from a ceiling it drops on a target below, as Nimble Spiders' own
 * attack does, and it bites only what it sees, not through the floor it hangs from.
 */
public class ClimbingMeleeGoal<E extends EntityCreature> extends MeleeAttackGoal<E> {

    public ClimbingMeleeGoal(String path, NavProfile nav, double speedModifier) {
        super(path, nav, speedModifier, true);
    }

    @Override
    public void tick() {
        SpiderClimber climber = SpiderClimber.get(mob);
        EntityLivingBase target = mob.getAttackTarget();
        if (climber != null && target != null) {
            if (dropsOn(climber, target)) {
                navigation().stop();
                climber.dropFromSurface();
            }
            if (climber.isDropping()) {
                lookControl().setLookAt(target, 30.0F, 30.0F);
                return;
            }
        }
        super.tick();
    }

    private boolean dropsOn(SpiderClimber climber, EntityLivingBase target) {
        double dx = target.posX - mob.posX, dz = target.posZ - mob.posZ, landing = target.boundingBox.minY;
        if (climber.isDropping() || climber.orientationNormal.y >= -0.7
            || mob.posY <= target.boundingBox.maxY
            || dx * dx + dz * dz >= 16) {
            return false;
        }
        AdvancedWalkNodeProcessor cells = new AdvancedWalkNodeProcessor(mob);
        return cells.canDropTo(mob.posX, mob.posY, mob.posZ, landing) && cells.canLandAt(mob.posX, landing, mob.posZ)
            && cells.canReachAfterLanding(mob.posX, landing, mob.posZ, target);
    }

    @Override
    protected void checkAndPerformAttack(EntityLivingBase target, double distanceSq) {
        if (distanceSq <= getAttackReachSqr(target) && mob.getEntitySenses()
            .canSee(target)) {
            super.checkAndPerformAttack(target, distanceSq);
        }
    }
}
