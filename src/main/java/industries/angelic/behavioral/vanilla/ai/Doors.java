package industries.angelic.behavioral.vanilla.ai;

import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.Navigator;

/** Goals at wooden doors on the path a mob follows: villagers opening them, zombies breaking them. */
public final class Doors {

    private Doors() {}

    /**
     * {@code EntityAIDoorInteract}: starts when the mob bumps into something with a wooden door on the next nodes of
     * the path it follows ({@link Navigator#following}), or where it stands, and that path may pass closed doors;
     * it lasts until the mob has gone past the door. Flags: none.
     */
    public abstract static class Interact<E extends EntityLiving> extends Goal<E> {

        protected int doorX;
        protected int doorY;
        protected int doorZ;
        protected BlockDoor door;
        private boolean passed;
        private float startX;
        private float startZ;

        protected Interact(String path) {
            super(path);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            if (!entity.isCollidedHorizontally) {
                return false;
            }
            Navigator navigator = Navigator.following(agent);
            Path path = navigator == null ? null : navigator.path();
            if (path == null || !navigator.passesClosedDoors()) {
                return false;
            }
            for (int i = 0; i < Math.min(navigator.pathIndex() + 2, path.length()); i++) {
                doorX = path.x(i);
                doorY = path.y(i) + 1;
                doorZ = path.z(i);
                if (entity.getDistanceSq(doorX, entity.posY, doorZ) <= 2.25D) {
                    door = doorAt(entity, doorX, doorY, doorZ);
                    if (door != null) {
                        return true;
                    }
                }
            }
            doorX = MathHelper.floor_double(entity.posX);
            doorY = MathHelper.floor_double(entity.posY + 1.0D);
            doorZ = MathHelper.floor_double(entity.posZ);
            door = doorAt(entity, doorX, doorY, doorZ);
            return door != null;
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return !passed;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            E entity = agent.host();
            passed = false;
            startX = (float) (doorX + 0.5F - entity.posX);
            startZ = (float) (doorZ + 0.5F - entity.posZ);
        }

        @Override
        protected void update(Agent<E> agent) {
            E entity = agent.host();
            float dx = (float) (doorX + 0.5F - entity.posX);
            float dz = (float) (doorZ + 0.5F - entity.posZ);
            if (startX * dx + startZ * dz < 0.0F) {
                passed = true;
            }
        }

        /** Whether the door is open now. */
        protected boolean isOpen(E entity) {
            return door.func_150015_f(entity.worldObj, doorX, doorY, doorZ);
        }

        private static BlockDoor doorAt(EntityLiving entity, int x, int y, int z) {
            Block block = entity.worldObj.getBlock(x, y, z);
            if (block == Blocks.wooden_door) return (BlockDoor) block;
            if (block instanceof BlockDoor && block.getMaterial() == net.minecraft.block.material.Material.wood
                && block.getClass()
                    .getName()
                    .equals("ganymedes01.etfuturum.blocks.BaseDoor"))
                return (BlockDoor) block;
            return null;
        }
    }

    /**
     * {@code EntityAIOpenDoor}: opens the door, and if {@code closeAfter}, shuts it again a second later or once
     * past it.
     */
    public static class Open<E extends EntityLiving> extends Interact<E> {

        private final boolean closeAfter;
        private int ticks;

        public Open(String path, boolean closeAfter) {
            super(path);
            this.closeAfter = closeAfter;
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return closeAfter && ticks > 0 && super.canContinue(agent);
        }

        @Override
        protected void onStart(Agent<E> agent) {
            super.onStart(agent);
            ticks = 20;
            door.func_150014_a(agent.host().worldObj, doorX, doorY, doorZ, true);
        }

        @Override
        protected void update(Agent<E> agent) {
            --ticks;
            super.update(agent);
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            if (closeAfter && door != null) {
                door.func_150014_a(agent.host().worldObj, doorX, doorY, doorZ, false);
            }
        }
    }

    /**
     * {@code EntityAIBreakDoor}: hammers at a closed door for twelve seconds while next to it, with the cracks
     * showing, and on hard difficulty breaks it. Only where mob griefing is on, and only for mobs that {@code can}
     * break doors, e.g. the zombies that spawned able to.
     */
    public static class Break<E extends EntityLiving> extends Interact<E> {

        private final Predicate<E> can;
        private int breakingTime;
        private int shownProgress = -1;

        public Break(String path, Predicate<E> can) {
            super(path);
            this.can = can;
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E entity = agent.host();
            return can.test(entity) && super.canStart(agent)
                && entity.worldObj.getGameRules()
                    .getGameRuleBooleanValue("mobGriefing")
                && !isOpen(entity);
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            E entity = agent.host();
            return breakingTime <= 240 && !isOpen(entity) && entity.getDistanceSq(doorX, doorY, doorZ) < 4.0D;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            super.onStart(agent);
            breakingTime = 0;
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            E entity = agent.host();
            entity.worldObj.destroyBlockInWorldPartially(entity.getEntityId(), doorX, doorY, doorZ, -1);
        }

        @Override
        protected void update(Agent<E> agent) {
            super.update(agent);
            E entity = agent.host();
            if (entity.getRNG()
                .nextInt(20) == 0) {
                entity.worldObj.playAuxSFX(1010, doorX, doorY, doorZ, 0);
            }
            ++breakingTime;
            int progress = (int) (breakingTime / 240.0F * 10.0F);
            if (progress != shownProgress) {
                entity.worldObj.destroyBlockInWorldPartially(entity.getEntityId(), doorX, doorY, doorZ, progress);
                shownProgress = progress;
            }
            if (breakingTime == 240 && entity.worldObj.difficultySetting == EnumDifficulty.HARD) {
                entity.worldObj.setBlockToAir(doorX, doorY, doorZ);
                entity.worldObj.playAuxSFX(1012, doorX, doorY, doorZ, 0);
                entity.worldObj.playAuxSFX(2001, doorX, doorY, doorZ, Block.getIdFromBlock(door));
            }
        }
    }
}
