package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAIRunAroundLikeCrazy}: an untamed horse with a rider bolts about, and now and then either accepts
 * the rider, more likely the more often it has thrown them, or rears and throws them off. Flags: move.
 */
public class RunAroundLikeCrazy extends MoverGoal<EntityHorse> {

    private final double speed;
    private Vec3 target;

    public RunAroundLikeCrazy(String path, NavProfile nav, double speed) {
        super(path, nav);
        this.speed = speed;
    }

    @Override
    public boolean canStart(Agent<EntityHorse> agent) {
        EntityHorse horse = agent.host();
        if (horse.isTame() || horse.riddenByEntity == null) {
            return false;
        }
        target = RandomPositions.anywhere(horse, 5, 4);
        return target != null;
    }

    @Override
    protected void onStart(Agent<EntityHorse> agent) {
        mover.tryMoveTo(agent, path(), target.xCoord, target.yCoord, target.zCoord, speed);
    }

    @Override
    public boolean canContinue(Agent<EntityHorse> agent) {
        return !mover.noPath() && agent.host().riddenByEntity != null;
    }

    @Override
    protected void update(Agent<EntityHorse> agent) {
        walk(agent);
        EntityHorse horse = agent.host();
        if (horse.getRNG()
            .nextInt(50) != 0 || !(horse.riddenByEntity instanceof EntityPlayer)) {
            return;
        }
        int temper = horse.getTemper();
        int maxTemper = horse.getMaxTemper();
        if (maxTemper > 0 && horse.getRNG()
            .nextInt(maxTemper) < temper) {
            horse.setTamedBy((EntityPlayer) horse.riddenByEntity);
            horse.worldObj.setEntityState(horse, (byte) 7);
            return;
        }
        horse.increaseTemper(5);
        horse.riddenByEntity.mountEntity((Entity) null);
        horse.riddenByEntity = null;
        horse.makeHorseRearWithSound();
        horse.worldObj.setEntityState(horse, (byte) 6);
    }
}
