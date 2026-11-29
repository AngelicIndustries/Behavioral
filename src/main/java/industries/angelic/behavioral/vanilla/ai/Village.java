package industries.angelic.behavioral.vanilla.ai;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.village.VillageDoorInfo;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** Goals around villages: zombies and golems walking through them, golems guarding them. */
public final class Village {

    private Village() {}

    /**
     * {@code EntityAIMoveThroughVillage}: walks to the nearest village door it hasn't visited lately (only at
     * night if nocturnal), without breaking doors on the way. Flags: move.
     */
    public static class MoveThrough<E extends EntityCreature> extends MoverGoal<E> {

        private final double speed;
        private final boolean nocturnal;
        private final List<VillageDoorInfo> visited = new ArrayList<>();
        private VillageDoorInfo door;

        public MoveThrough(String path, NavProfile nav, double speed, boolean nocturnal) {
            // Vanilla turns door breaking off while it plans this path.
            super(
                path,
                nav.mobility() instanceof Ground ? nav.with(((Ground) nav.mobility()).withDoors(true, false)) : nav);
            this.speed = speed;
            this.nocturnal = nocturnal;
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            if (visited.size() > 15) {
                visited.remove(0);
            }
            if (nocturnal && entity.worldObj.isDaytime()) {
                return false;
            }
            net.minecraft.village.Village village = entity.worldObj.villageCollectionObj.findNearestVillage(
                MathHelper.floor_double(entity.posX),
                MathHelper.floor_double(entity.posY),
                MathHelper.floor_double(entity.posZ),
                0);
            if (village == null) {
                return false;
            }
            door = nearestUnvisited(entity, village);
            if (door == null) {
                return false;
            }
            if (mover.tryMoveTo(agent, path(), door.posX, door.posY, door.posZ, speed)) {
                return true;
            }
            Vec3 toward = RandomPositions
                .towards(entity, 10, 7, Vec3.createVectorHelper(door.posX, door.posY, door.posZ));
            return toward != null && mover.tryMoveTo(agent, path(), toward.xCoord, toward.yCoord, toward.zCoord, speed);
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            if (mover.noPath()) {
                return false;
            }
            float f = agent.host().width + 4.0F;
            return agent.host()
                .getDistanceSq(door.posX, door.posY, door.posZ) > f * f;
        }

        @Override
        protected void update(Agent<E> agent) {
            walk(agent);
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            if (mover.noPath() || agent.host()
                .getDistanceSq(door.posX, door.posY, door.posZ) < 16.0D) {
                visited.add(door);
            }
            super.onHalt(agent);
        }

        private VillageDoorInfo nearestUnvisited(E entity, net.minecraft.village.Village village) {
            VillageDoorInfo best = null;
            int bestDistance = Integer.MAX_VALUE;
            for (Object o : village.getVillageDoorInfoList()) {
                VillageDoorInfo candidate = (VillageDoorInfo) o;
                int distance = candidate.getDistanceSquared(
                    MathHelper.floor_double(entity.posX),
                    MathHelper.floor_double(entity.posY),
                    MathHelper.floor_double(entity.posZ));
                if (distance < bestDistance && !wasVisited(candidate)) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
            return best;
        }

        private boolean wasVisited(VillageDoorInfo door) {
            for (VillageDoorInfo seen : visited) {
                if (seen.posX == door.posX && seen.posY == door.posY && seen.posZ == door.posZ) {
                    return true;
                }
            }
            return false;
        }
    }

    /** {@code EntityAIMoveTowardsTarget}: closes in on a target within range. Flags: move. */
    public static class MoveTowardsTarget<E extends EntityCreature> extends MoverGoal<E> {

        private final double speed;
        private final float maxDistance;
        private EntityLivingBase target;
        private Vec3 toward;

        public MoveTowardsTarget(String path, NavProfile nav, double speed, float maxDistance) {
            super(path, nav);
            this.speed = speed;
            this.maxDistance = maxDistance;
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            target = entity.getAttackTarget();
            if (target == null || target.getDistanceSqToEntity(entity) > maxDistance * maxDistance) {
                return false;
            }
            toward = RandomPositions
                .towards(entity, 16, 7, Vec3.createVectorHelper(target.posX, target.posY, target.posZ));
            return toward != null;
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return !mover.noPath() && target.isEntityAlive()
                && target.getDistanceSqToEntity(agent.host()) < maxDistance * maxDistance;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            mover.tryMoveTo(agent, path(), toward.xCoord, toward.yCoord, toward.zCoord, speed);
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            target = null;
            super.onHalt(agent);
        }

        @Override
        protected void update(Agent<E> agent) {
            walk(agent);
        }
    }

    /** {@code EntityAILookAtVillager}: by day, rarely, a golem offers a villager a poppy for 20 seconds. */
    public static class OfferFlower extends Goal<EntityIronGolem> {

        private EntityVillager villager;
        private int lookTime;

        public OfferFlower(String path) {
            super(path);
        }

        @Override
        public boolean canStart(Agent<EntityIronGolem> agent) {
            EntityIronGolem golem = agent.host();
            if (!golem.worldObj.isDaytime() || golem.getRNG()
                .nextInt(8000) != 0) {
                return false;
            }
            villager = (EntityVillager) golem.worldObj
                .findNearestEntityWithinAABB(EntityVillager.class, golem.boundingBox.expand(6.0D, 2.0D, 6.0D), golem);
            return villager != null;
        }

        @Override
        public boolean canContinue(Agent<EntityIronGolem> agent) {
            return lookTime > 0;
        }

        @Override
        protected void onStart(Agent<EntityIronGolem> agent) {
            lookTime = 400;
            agent.host()
                .setHoldingRose(true);
        }

        @Override
        protected void onHalt(Agent<EntityIronGolem> agent) {
            agent.host()
                .setHoldingRose(false);
            villager = null;
        }

        @Override
        protected void update(Agent<EntityIronGolem> agent) {
            request(
                agent,
                Walker.LOOK,
                Look.at(villager.posX, villager.posY + villager.getEyeHeight(), villager.posZ)
                    .withRates(30.0F, 30.0F));
            --lookTime;
        }
    }

    /** {@code EntityAIDefendVillage}: targets whoever attacked the golem's village, or a player it hates. */
    public static class Defend extends TargetGoal<EntityIronGolem> {

        private EntityLivingBase aggressor;

        public Defend(String path, NavProfile nav) {
            super(path, nav, false, true);
        }

        @Override
        public boolean canStart(Agent<EntityIronGolem> agent) {
            EntityIronGolem golem = agent.host();
            net.minecraft.village.Village village = golem.getVillage();
            if (village == null) {
                return false;
            }
            aggressor = village.findNearestVillageAggressor(golem);
            if (isSuitableTarget(agent, aggressor, false)) {
                return true;
            }
            if (golem.getRNG()
                .nextInt(20) == 0) {
                aggressor = village.func_82685_c(golem);
                return isSuitableTarget(agent, aggressor, false);
            }
            return false;
        }

        @Override
        protected void onStart(Agent<EntityIronGolem> agent) {
            agent.host()
                .setAttackTarget(aggressor);
            super.onStart(agent);
        }
    }
}
