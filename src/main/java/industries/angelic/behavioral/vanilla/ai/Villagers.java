package industries.angelic.behavioral.vanilla.ai;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/** The villager's own goals: trading, going indoors at night, mating, children playing and taking golems' flowers. */
public final class Villagers {

    private Villagers() {}

    private static Look lookAt(Entity entity, float yawRate, float pitchRate) {
        double eyes = entity instanceof EntityLivingBase ? entity.posY + entity.getEyeHeight()
            : (entity.boundingBox.minY + entity.boundingBox.maxY) / 2.0D;
        return Look.at(entity.posX, eyes, entity.posZ)
            .withRates(yawRate, pitchRate);
    }

    private static Village nearestVillage(EntityCreature entity, int radius) {
        return entity.worldObj.villageCollectionObj.findNearestVillage(
            MathHelper.floor_double(entity.posX),
            MathHelper.floor_double(entity.posY),
            MathHelper.floor_double(entity.posZ),
            radius);
    }

    /**
     * {@code EntityAITradePlayer}: stands still while a player within 4 blocks has its trading screen open, and
     * forgets the customer afterwards. Flags: move and jump.
     */
    public static class TradePlayer extends Goal<EntityVillager> {

        public TradePlayer(String path) {
            super(path);
        }

        @Override
        public boolean canStart(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            if (!villager.isEntityAlive() || villager.isInWater() || !villager.onGround || villager.velocityChanged) {
                return false;
            }
            EntityPlayer customer = villager.getCustomer();
            return customer != null && villager.getDistanceSqToEntity(customer) <= 16.0D
                && customer.openContainer instanceof Container;
        }

        @Override
        protected void onHalt(Agent<EntityVillager> agent) {
            agent.host()
                .setCustomer(null);
        }
    }

    /** {@code EntityAILookAtTradePlayer}: looks at its customer while trading. Flags: look. */
    public static class LookAtTradePlayer extends WatchClosest<EntityVillager> {

        public LookAtTradePlayer(String path) {
            super(path, EntityPlayer.class, 8.0F);
        }

        @Override
        public boolean canStart(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            if (!villager.isTrading()) {
                return false;
            }
            closest = villager.getCustomer();
            return true;
        }
    }

    /**
     * {@code EntityAIMoveIndoors}: at night, in rain, or in a biome without lightning, now and then walks to the
     * inside of the nearest village door, heading that way first if it is more than 16 blocks off. Flags: move.
     */
    public static class MoveIndoors<E extends EntityCreature> extends MoverGoal<E> {

        private VillageDoorInfo door;
        private int insideX = -1;
        private int insideZ = -1;

        public MoveIndoors(String path, NavProfile nav) {
            super(path, nav);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            int x = MathHelper.floor_double(entity.posX);
            int y = MathHelper.floor_double(entity.posY);
            int z = MathHelper.floor_double(entity.posZ);
            boolean shelter = !entity.worldObj.isDaytime() || entity.worldObj.isRaining()
                || !entity.worldObj.getBiomeGenForCoords(x, z)
                    .canSpawnLightningBolt();
            if (!shelter || entity.worldObj.provider.hasNoSky) {
                return false;
            }
            if (entity.getRNG()
                .nextInt(50) != 0) {
                return false;
            }
            if (insideX != -1 && entity.getDistanceSq(insideX, entity.posY, insideZ) < 4.0D) {
                return false;
            }
            Village village = entity.worldObj.villageCollectionObj.findNearestVillage(x, y, z, 14);
            if (village == null) {
                return false;
            }
            door = village.findNearestDoorUnrestricted(x, y, z);
            return door != null;
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return !mover.noPath();
        }

        @Override
        protected void onStart(Agent<E> agent) {
            E entity = agent.host();
            insideX = -1;
            double tx = door.getInsidePosX() + 0.5D;
            double ty = door.getInsidePosY();
            double tz = door.getInsidePosZ() + 0.5D;
            if (entity.getDistanceSq(door.getInsidePosX(), door.posY, door.getInsidePosZ()) > 256.0D) {
                Vec3 toward = RandomPositions.towards(entity, 14, 3, Vec3.createVectorHelper(tx, ty, tz));
                if (toward != null) {
                    mover.tryMoveTo(agent, path(), toward.xCoord, toward.yCoord, toward.zCoord, 1.0D);
                }
            } else {
                mover.tryMoveTo(agent, path(), tx, ty, tz, 1.0D);
            }
        }

        @Override
        protected void update(Agent<E> agent) {
            walk(agent);
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            super.onHalt(agent);
            if (door != null) {
                insideX = door.getInsidePosX();
                insideZ = door.getInsidePosZ();
                door = null;
            }
        }
    }

    /**
     * {@code EntityAIRestrictOpenDoor}: at night, once inside a house by its door, keeps to its side of every door
     * ({@link Navigator#DOORS_SHUT}) until morning, and tells the village the door is in use. Flags: none.
     */
    public static class RestrictOpenDoor<E extends EntityCreature> extends Goal<E> {

        private VillageDoorInfo door;

        public RestrictOpenDoor(String path) {
            super(path);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            if (entity.worldObj.isDaytime()) {
                return false;
            }
            Village village = nearestVillage(entity, 16);
            if (village == null) {
                return false;
            }
            int x = MathHelper.floor_double(entity.posX);
            int y = MathHelper.floor_double(entity.posY);
            int z = MathHelper.floor_double(entity.posZ);
            door = village.findNearestDoor(x, y, z);
            return door != null && door.getInsideDistanceSquare(x, y, z) < 2.25D;
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            E entity = agent.host();
            return !entity.worldObj.isDaytime() && !door.isDetachedFromVillageFlag
                && door.isInside(MathHelper.floor_double(entity.posX), MathHelper.floor_double(entity.posZ));
        }

        @Override
        protected void onStart(Agent<E> agent) {
            agent.memory()
                .set(Navigator.DOORS_SHUT, true);
        }

        @Override
        protected void update(Agent<E> agent) {
            door.incrementDoorOpeningRestrictionCounter();
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            agent.memory()
                .remove(Navigator.DOORS_SHUT);
            door = null;
        }
    }

    /**
     * {@code EntityAIVillagerMate}: in the village's mating season, while it has fewer villagers than 35% of its
     * doors, an adult now and then courts the nearest adult villager for 15 seconds and, if both are courting,
     * has a child. Flags: move and look.
     *
     * <p>
     * Vanilla searches a path to the mate every tick of the courtship; this one searches again when the path ends
     * or every half second.
     */
    public static class Mate extends MoverGoal<EntityVillager> {

        private EntityVillager mate;
        private Village village;
        private int timeout;

        public Mate(String path, NavProfile nav) {
            super(path, nav);
        }

        @Override
        public boolean canStart(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            if (villager.getGrowingAge() != 0 || villager.getRNG()
                .nextInt(500) != 0) {
                return false;
            }
            village = nearestVillage(villager, 0);
            if (village == null || !roomForAChild()) {
                return false;
            }
            Entity nearest = villager.worldObj.findNearestEntityWithinAABB(
                EntityVillager.class,
                villager.boundingBox.expand(8.0D, 3.0D, 8.0D),
                villager);
            if (nearest == null) {
                return false;
            }
            mate = (EntityVillager) nearest;
            return mate.getGrowingAge() == 0;
        }

        @Override
        public boolean canContinue(Agent<EntityVillager> agent) {
            return timeout >= 0 && roomForAChild()
                && agent.host()
                    .getGrowingAge() == 0;
        }

        @Override
        protected void onStart(Agent<EntityVillager> agent) {
            timeout = 300;
            agent.host()
                .setMating(true);
        }

        @Override
        protected void onHalt(Agent<EntityVillager> agent) {
            super.onHalt(agent);
            village = null;
            mate = null;
            agent.host()
                .setMating(false);
        }

        @Override
        protected void update(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            --timeout;
            request(agent, Walker.LOOK, lookAt(mate, 10.0F, 30.0F));
            if (villager.getDistanceSqToEntity(mate) > 2.25D) {
                if (mover.noPath() || timeout % 10 == 0) {
                    mover.tryMoveTo(agent, path(), mate, 0.25D);
                }
                walk(agent);
            } else {
                mover.clear();
                if (timeout == 0 && mate.isMating()) {
                    giveBirth(villager);
                }
            }
            if (villager.getRNG()
                .nextInt(35) == 0) {
                villager.worldObj.setEntityState(villager, (byte) 12);
            }
        }

        private boolean roomForAChild() {
            return village.isMatingSeason() && village.getNumVillagers() < (int) (village.getNumVillageDoors() * 0.35D);
        }

        private void giveBirth(EntityVillager villager) {
            EntityVillager child = villager.createChild(mate);
            mate.setGrowingAge(6000);
            villager.setGrowingAge(6000);
            child.setGrowingAge(-24000);
            child.setLocationAndAngles(villager.posX, villager.posY, villager.posZ, 0.0F, 0.0F);
            villager.worldObj.spawnEntityInWorld(child);
            villager.worldObj.setEntityState(child, (byte) 12);
        }
    }

    /**
     * {@code EntityAIFollowGolem}: by day, a child near an iron golem holding out a poppy watches it, and at a
     * random moment walks up and takes the flower. Flags: move and look.
     */
    public static class FollowGolem extends MoverGoal<EntityVillager> {

        private EntityIronGolem golem;
        private int takeAt;
        private boolean going;

        public FollowGolem(String path, NavProfile nav) {
            super(path, nav);
        }

        @Override
        public boolean canStart(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            if (villager.getGrowingAge() >= 0 || !villager.worldObj.isDaytime()) {
                return false;
            }
            List<?> golems = villager.worldObj
                .getEntitiesWithinAABB(EntityIronGolem.class, villager.boundingBox.expand(6.0D, 2.0D, 6.0D));
            for (Object o : golems) {
                EntityIronGolem candidate = (EntityIronGolem) o;
                if (candidate.getHoldRoseTick() > 0) {
                    golem = candidate;
                    break;
                }
            }
            return golem != null;
        }

        @Override
        public boolean canContinue(Agent<EntityVillager> agent) {
            return golem.getHoldRoseTick() > 0;
        }

        @Override
        protected void onStart(Agent<EntityVillager> agent) {
            takeAt = agent.host()
                .getRNG()
                .nextInt(320);
            going = false;
        }

        @Override
        protected void onHalt(Agent<EntityVillager> agent) {
            super.onHalt(agent);
            golem = null;
        }

        @Override
        protected void update(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            request(agent, Walker.LOOK, lookAt(golem, 30.0F, 30.0F));
            if (golem.getHoldRoseTick() == takeAt) {
                mover.tryMoveTo(agent, path(), golem, 0.5D);
                going = true;
            }
            if (going && villager.getDistanceSqToEntity(golem) < 4.0D) {
                golem.setHoldingRose(false);
                mover.clear();
            }
            walk(agent);
        }
    }

    /**
     * {@code EntityAIPlay}: a child now and then plays for 50 seconds, chasing the nearest other child that isn't
     * playing, or running about on its own. Flags: move.
     */
    public static class Play extends MoverGoal<EntityVillager> {

        private final double speed;
        private EntityLivingBase friend;
        private int playTime;

        public Play(String path, NavProfile nav, double speed) {
            super(path, nav);
            this.speed = speed;
        }

        @Override
        public boolean canStart(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            if (villager.getGrowingAge() >= 0 || villager.getRNG()
                .nextInt(400) != 0) {
                return false;
            }
            List<?> villagers = villager.worldObj
                .getEntitiesWithinAABB(EntityVillager.class, villager.boundingBox.expand(6.0D, 3.0D, 6.0D));
            friend = null;
            double best = Double.MAX_VALUE;
            for (Object o : villagers) {
                EntityVillager other = (EntityVillager) o;
                if (other != villager && !other.isPlaying() && other.getGrowingAge() < 0) {
                    double distance = other.getDistanceSqToEntity(villager);
                    if (distance <= best) {
                        best = distance;
                        friend = other;
                    }
                }
            }
            return friend != null || RandomPositions.anywhere(villager, 16, 3) != null;
        }

        @Override
        public boolean canContinue(Agent<EntityVillager> agent) {
            return playTime > 0;
        }

        @Override
        protected void onStart(Agent<EntityVillager> agent) {
            if (friend != null) {
                agent.host()
                    .setPlaying(true);
            }
            playTime = 1000;
        }

        @Override
        protected void onHalt(Agent<EntityVillager> agent) {
            super.onHalt(agent);
            agent.host()
                .setPlaying(false);
            friend = null;
        }

        @Override
        protected void update(Agent<EntityVillager> agent) {
            EntityVillager villager = agent.host();
            --playTime;
            if (friend != null) {
                if (villager.getDistanceSqToEntity(friend) > 4.0D && (mover.noPath() || playTime % 10 == 0)) {
                    mover.tryMoveTo(agent, path(), friend, speed);
                }
            } else if (mover.noPath()) {
                Vec3 target = RandomPositions.anywhere(villager, 16, 3);
                if (target != null) {
                    mover.tryMoveTo(agent, path(), target.xCoord, target.yCoord, target.zCoord, speed);
                }
            }
            walk(agent);
        }
    }
}
