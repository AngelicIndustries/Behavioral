package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Walker;

/** Stands and looks about for a while. Succeeds when done. */
public class Idle<E extends EntityLiving> extends Task<E> {

    private final int minTicks;
    private final int maxTicks;
    private int ticksLeft;
    private float gaze;

    public Idle(String path, int minTicks, int maxTicks) {
        super(path);
        this.minTicks = minTicks;
        this.maxTicks = maxTicks;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        ticksLeft = minTicks + agent.random()
            .nextInt(Math.max(1, maxTicks - minTicks));
        gaze = agent.host().rotationYaw;
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        if (--ticksLeft <= 0) {
            return Status.SUCCESS;
        }
        if (ticksLeft % 30 == 0) {
            gaze = agent.host().rotationYaw + (agent.random()
                .nextFloat() - 0.5f) * 140f;
        }
        request(agent, Walker.LOOK, Look.direction(gaze, 0f));
        return Status.RUNNING;
    }
}
