package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** The ocelot's own goals. */
public final class Ocelot {

    private Ocelot() {}

    /**
     * {@code EntityAIOcelotSit}: a tamed cat now and then goes and sits on a closed chest, a lit furnace or a bed
     * within 8 blocks, for one to two minutes. Flags: move and jump.
     */
    public static class SitOnBlock extends MoverGoal<EntityOcelot> {

        private final double speed;
        private int ticks;
        private int stuckTicks;
        private int maxTicks;
        private int x;
        private int y;
        private int z;

        public SitOnBlock(String path, NavProfile nav, double speed) {
            super(path, nav);
            this.speed = speed;
        }

        @Override
        public boolean canStart(Agent<EntityOcelot> agent) {
            EntityOcelot cat = agent.host();
            return cat.isTamed() && !cat.isSitting()
                && cat.getRNG()
                    .nextDouble() <= 0.006500000134110451D
                && findSeat(cat);
        }

        @Override
        public boolean canContinue(Agent<EntityOcelot> agent) {
            return ticks <= maxTicks && stuckTicks <= 60 && isSeat(agent.host().worldObj, x, y, z);
        }

        @Override
        protected void onStart(Agent<EntityOcelot> agent) {
            EntityOcelot cat = agent.host();
            mover.tryMoveTo(agent, path(), x + 0.5D, y + 1, z + 0.5D, speed);
            ticks = 0;
            stuckTicks = 0;
            maxTicks = cat.getRNG()
                .nextInt(
                    cat.getRNG()
                        .nextInt(1200) + 1200)
                + 1200;
            cat.func_70907_r()
                .setSitting(false);
        }

        @Override
        protected void onHalt(Agent<EntityOcelot> agent) {
            agent.host()
                .setSitting(false);
            super.onHalt(agent);
        }

        @Override
        protected void update(Agent<EntityOcelot> agent) {
            EntityOcelot cat = agent.host();
            ++ticks;
            cat.func_70907_r()
                .setSitting(false);
            if (cat.getDistanceSq(x, y + 1, z) > 1.0D) {
                cat.setSitting(false);
                mover.tryMoveTo(agent, path(), x + 0.5D, y + 1, z + 0.5D, speed);
                walk(agent);
                ++stuckTicks;
            } else if (!cat.isSitting()) {
                cat.setSitting(true);
            } else {
                --stuckTicks;
            }
        }

        private boolean findSeat(EntityOcelot cat) {
            int level = (int) cat.posY;
            double best = Double.MAX_VALUE;
            for (int i = (int) cat.posX - 8; i < cat.posX + 8.0D; ++i) {
                for (int k = (int) cat.posZ - 8; k < cat.posZ + 8.0D; ++k) {
                    if (isSeat(cat.worldObj, i, level, k) && cat.worldObj.isAirBlock(i, level + 1, k)) {
                        double distance = cat.getDistanceSq(i, level, k);
                        if (distance < best) {
                            x = i;
                            y = level;
                            z = k;
                            best = distance;
                        }
                    }
                }
            }
            return best < Double.MAX_VALUE;
        }

        private static boolean isSeat(World world, int x, int y, int z) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.chest) {
                TileEntityChest chest = (TileEntityChest) world.getTileEntity(x, y, z);
                return chest != null && chest.numPlayersUsing < 1;
            }
            return block == Blocks.lit_furnace
                || block == Blocks.bed && !BlockBed.isBlockHeadOfBed(world.getBlockMetadata(x, y, z));
        }
    }

    /**
     * {@code EntityAIOcelotAttack}: stalks its prey, sneaking up within 15 blocks and sprinting the last 4, and
     * pounces once a second within reach. Flags: move and look.
     */
    public static class Attack extends MoverGoal<EntityOcelot> {

        private EntityLivingBase victim;
        private int countdown;

        public Attack(String path, NavProfile nav) {
            super(path, nav);
        }

        @Override
        public boolean canStart(Agent<EntityOcelot> agent) {
            victim = agent.host()
                .getAttackTarget();
            return victim != null;
        }

        @Override
        public boolean canContinue(Agent<EntityOcelot> agent) {
            if (!victim.isEntityAlive() || agent.host()
                .getDistanceSqToEntity(victim) > 225.0D) {
                return false;
            }
            return !mover.noPath() || canStart(agent);
        }

        @Override
        protected void onHalt(Agent<EntityOcelot> agent) {
            victim = null;
            super.onHalt(agent);
        }

        @Override
        protected void update(Agent<EntityOcelot> agent) {
            EntityOcelot cat = agent.host();
            request(
                agent,
                Walker.LOOK,
                Look.at(victim.posX, victim.posY + victim.getEyeHeight(), victim.posZ)
                    .withRates(30.0F, 30.0F));
            double reach = cat.width * 2.0F * cat.width * 2.0F;
            double distance = cat.getDistanceSq(victim.posX, victim.boundingBox.minY, victim.posZ);
            double speed = 0.8D;
            if (distance > reach && distance < 16.0D) {
                speed = 1.33D;
                cat.setSprinting(true);
            } else if (distance < 225.0D) {
                speed = 0.6D;
                cat.setSneaking(true);
            }
            mover.tryMoveTo(agent, path(), victim, speed);
            walk(agent);
            countdown = Math.max(countdown - 1, 0);
            if (distance <= reach && countdown <= 0) {
                countdown = 20;
                cat.attackEntityAsMob(victim);
            }
        }
    }
}
