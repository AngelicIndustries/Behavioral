package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code LookAtPlayerGoal} and {@code RandomLookAroundGoal}. */
public final class LookGoals {

    private LookGoals() {}

    public static class LookAtPlayer<E extends EntityLiving> extends ModernGoal<E> {

        private final Class<? extends Entity> lookAtType;
        private final float lookDistance;
        private final float probability;
        private Entity lookAt;
        private int lookTime;

        public LookAtPlayer(String path, NavProfile nav, Class<? extends Entity> lookAtType, float lookDistance) {
            this(path, nav, lookAtType, lookDistance, 0.02F);
        }

        public LookAtPlayer(String path, NavProfile nav, Class<? extends Entity> lookAtType, float lookDistance,
            float probability) {
            super(path, nav);
            this.lookAtType = lookAtType;
            this.lookDistance = lookDistance;
            this.probability = probability;
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (random().nextFloat() >= probability) {
                return false;
            }
            if (mob.getAttackTarget() != null) {
                lookAt = mob.getAttackTarget();
            } else if (lookAtType == EntityPlayer.class) {
                lookAt = mob.worldObj.getClosestPlayerToEntity(mob, lookDistance);
            } else {
                lookAt = mob.worldObj.findNearestEntityWithinAABB(
                    lookAtType,
                    mob.boundingBox.expand(lookDistance, 3.0D, lookDistance),
                    mob);
            }
            return lookAt != null;
        }

        @Override
        public boolean canContinueToUse() {
            return lookAt.isEntityAlive() && mob.getDistanceSqToEntity(lookAt) <= lookDistance * lookDistance
                && lookTime > 0;
        }

        @Override
        public void start() {
            lookTime = adjustedTickDelay(40 + random().nextInt(40));
        }

        @Override
        public void stop() {
            lookAt = null;
        }

        @Override
        public void tick() {
            lookControl().setLookAt(lookAt.posX, lookAt.posY + lookAt.getEyeHeight(), lookAt.posZ, 10f, 40f);
            --lookTime;
        }
    }

    public static class RandomLookAround<E extends EntityLiving> extends ModernGoal<E> {

        private double relX;
        private double relZ;
        private int lookTime;

        public RandomLookAround(String path, NavProfile nav) {
            super(path, nav);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return random().nextFloat() < 0.02F;
        }

        @Override
        public boolean canContinueToUse() {
            return lookTime >= 0;
        }

        @Override
        public void start() {
            double angle = Math.PI * 2 * random().nextDouble();
            relX = Math.cos(angle);
            relZ = Math.sin(angle);
            lookTime = 20 + random().nextInt(20);
        }

        @Override
        public void tick() {
            --lookTime;
            lookControl().setLookAt(mob.posX + relX, mob.posY + mob.getEyeHeight(), mob.posZ + relZ, 10f, 40f);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }
}
