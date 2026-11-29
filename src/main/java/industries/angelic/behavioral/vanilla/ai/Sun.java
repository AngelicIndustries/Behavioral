package industries.angelic.behavioral.vanilla.ai;

import java.util.Random;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/** The goals of mobs that burn in daylight. */
public final class Sun {

    private Sun() {}

    /** {@code EntityAIRestrictSun}: by day, every path of the mob keeps to the shade. Flags: none. */
    public static class Restrict<E extends EntityCreature> extends Goal<E> {

        public Restrict(String path) {
            super(path);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            return agent.host().worldObj.isDaytime();
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return canStart(agent);
        }

        @Override
        protected void onStart(Agent<E> agent) {
            agent.memory()
                .set(Navigator.AVOID_SUN, true);
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            agent.memory()
                .remove(Navigator.AVOID_SUN);
        }
    }

    /** {@code EntityAIFleeSun}: burning under the open sky, runs to a dark spot within 10 blocks. Flags: move. */
    public static class Flee<E extends EntityCreature> extends MoverGoal<E> {

        private final double speed;
        private double shelterX;
        private double shelterY;
        private double shelterZ;

        public Flee(String path, NavProfile nav, double speed) {
            super(path, nav);
            this.speed = speed;
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            World world = entity.worldObj;
            if (!world.isDaytime() || !entity.isBurning()
                || !world.canBlockSeeTheSky(
                    MathHelper.floor_double(entity.posX),
                    (int) entity.boundingBox.minY,
                    MathHelper.floor_double(entity.posZ))) {
                return false;
            }
            Random random = entity.getRNG();
            for (int i = 0; i < 10; ++i) {
                int x = MathHelper.floor_double(entity.posX + random.nextInt(20) - 10.0D);
                int y = MathHelper.floor_double(entity.boundingBox.minY + random.nextInt(6) - 3.0D);
                int z = MathHelper.floor_double(entity.posZ + random.nextInt(20) - 10.0D);
                if (!world.canBlockSeeTheSky(x, y, z) && entity.getBlockPathWeight(x, y, z) < 0.0F) {
                    shelterX = x;
                    shelterY = y;
                    shelterZ = z;
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            mover.tryMoveTo(agent, path(), shelterX + 0.5, shelterY, shelterZ + 0.5, speed);
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return !mover.noPath();
        }

        @Override
        protected void update(Agent<E> agent) {
            walk(agent);
        }
    }
}
