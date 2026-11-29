package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.steer.ContextMap;
import industries.angelic.behavioral.core.steer.CorrelatedWalk;
import industries.angelic.behavioral.entity.Walker;

/**
 * A correlated random walk (Kareiva and Shigesada 1983): a bout of walking that keeps its heading but turns a little
 * every tick, the step pattern of grazing animals, steered around ground the walker can't step on. Succeeds after
 * the bout.
 */
public class RandomWalk<E extends EntityLiving> extends Task<E> {

    private final float speed;
    private final float turnSigma;
    private final int minTicks;
    private final int maxTicks;
    private final Ground ground;
    private final ContextMap map = new ContextMap(16);
    private float heading;
    private int ticksLeft;

    /** @param turnSigma the standard deviation of the turn each tick, degrees */
    public RandomWalk(String path, float speed, float turnSigma, int minTicks, int maxTicks, Ground ground) {
        super(path);
        this.speed = speed;
        this.turnSigma = turnSigma;
        this.minTicks = minTicks;
        this.maxTicks = maxTicks;
        this.ground = ground;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        heading = agent.host().rotationYaw + (agent.random()
            .nextFloat() - 0.5f) * 90f;
        ticksLeft = minTicks + agent.random()
            .nextInt(Math.max(1, maxTicks - minTicks));
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        if (--ticksLeft <= 0) {
            return Status.SUCCESS;
        }
        E body = agent.host();
        heading = CorrelatedWalk.turn(heading, turnSigma, agent.random());
        map.clear();
        map.addInterest(heading, 1f, 90f);
        Obstacles.mark(map, body, ground.resized(body.width, body.height), 1.2);
        float chosen = map.resolve(0.05f);
        if (Float.isNaN(chosen)) {
            return Status.FAILURE;
        }
        heading = chosen;
        request(agent, Walker.MOVE, Move.heading(heading, speed));
        return Status.RUNNING;
    }
}
