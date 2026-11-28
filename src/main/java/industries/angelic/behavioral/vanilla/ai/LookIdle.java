package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;

/** {@code EntityAILookIdle}: now and then looks a random way for one to two seconds. Flags: move and look. */
public class LookIdle<E extends EntityLiving> extends Goal<E> {

    private double lookX;
    private double lookZ;
    private int idleTime;

    public LookIdle(String path) {
        super(path);
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        return agent.host()
            .getRNG()
            .nextFloat() < 0.02F;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return idleTime >= 0;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        E entity = agent.host();
        double angle = (Math.PI * 2D) * entity.getRNG()
            .nextDouble();
        lookX = Math.cos(angle);
        lookZ = Math.sin(angle);
        idleTime = 20 + entity.getRNG()
            .nextInt(20);
    }

    @Override
    protected void update(Agent<E> agent) {
        E entity = agent.host();
        --idleTime;
        request(
            agent,
            Walker.LOOK,
            Look.at(entity.posX + lookX, entity.posY + entity.getEyeHeight(), entity.posZ + lookZ)
                .withRates(10.0F, entity.getVerticalFaceSpeed()));
    }
}
