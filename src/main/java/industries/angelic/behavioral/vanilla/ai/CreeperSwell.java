package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;

/**
 * {@code EntityAICreeperSwell}: within 3 blocks of its target, or once it has started, the creeper swells while it
 * sees the target within 7 blocks and shrinks back otherwise. The creeper's own fuse does the rest. Flags: move.
 */
public class CreeperSwell extends Goal<EntityCreeper> {

    private EntityLivingBase target;

    public CreeperSwell(String path) {
        super(path);
    }

    @Override
    public boolean canStart(Agent<EntityCreeper> agent) {
        EntityCreeper creeper = agent.host();
        EntityLivingBase found = creeper.getAttackTarget();
        return creeper.getCreeperState() > 0 || found != null && creeper.getDistanceSqToEntity(found) < 9.0D;
    }

    @Override
    public boolean canContinue(Agent<EntityCreeper> agent) {
        return canStart(agent);
    }

    @Override
    protected void onStart(Agent<EntityCreeper> agent) {
        target = agent.host()
            .getAttackTarget();
    }

    @Override
    protected void onHalt(Agent<EntityCreeper> agent) {
        target = null;
    }

    @Override
    protected void update(Agent<EntityCreeper> agent) {
        EntityCreeper creeper = agent.host();
        boolean swell = target != null && creeper.getDistanceSqToEntity(target) <= 49.0D
            && creeper.getEntitySenses()
                .canSee(target);
        creeper.setCreeperState(swell ? 1 : -1);
    }
}
