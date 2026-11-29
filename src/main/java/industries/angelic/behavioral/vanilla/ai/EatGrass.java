package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;

/**
 * {@code EntityAIEatGrass}: now and then (often for lambs) lowers its head for two seconds and eats the grass it
 * stands on or in, which regrows a sheep's wool. Flags: move, look and jump.
 */
public class EatGrass<E extends EntityLiving> extends Goal<E> {

    private int timer;

    public EatGrass(String path) {
        super(path);
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (entity.getRNG()
            .nextInt(entity.isChild() ? 50 : 1000) != 0) {
            return false;
        }
        World world = entity.worldObj;
        int x = MathHelper.floor_double(entity.posX);
        int y = MathHelper.floor_double(entity.posY);
        int z = MathHelper.floor_double(entity.posZ);
        return world.getBlock(x, y, z) == Blocks.tallgrass && world.getBlockMetadata(x, y, z) == 1
            || world.getBlock(x, y - 1, z) == Blocks.grass;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return timer > 0;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        timer = 40;
        // The client plays the eating animation on this status.
        agent.host().worldObj.setEntityState(agent.host(), (byte) 10);
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        timer = 0;
    }

    /** Ticks of eating left, for mobs that animate from it. */
    public int timer() {
        return timer;
    }

    @Override
    protected void update(Agent<E> agent) {
        timer = Math.max(0, timer - 1);
        if (timer != 4) {
            return;
        }
        E entity = agent.host();
        World world = entity.worldObj;
        int x = MathHelper.floor_double(entity.posX);
        int y = MathHelper.floor_double(entity.posY);
        int z = MathHelper.floor_double(entity.posZ);
        boolean griefing = world.getGameRules()
            .getGameRuleBooleanValue("mobGriefing");
        if (world.getBlock(x, y, z) == Blocks.tallgrass) {
            if (griefing) {
                world.func_147480_a(x, y, z, false);
            }
            entity.eatGrassBonus();
        } else if (world.getBlock(x, y - 1, z) == Blocks.grass) {
            if (griefing) {
                world.playAuxSFX(2001, x, y - 1, z, Block.getIdFromBlock(Blocks.grass));
                world.setBlock(x, y - 1, z, Blocks.dirt, 0, 2);
            }
            entity.eatGrassBonus();
        }
    }
}
