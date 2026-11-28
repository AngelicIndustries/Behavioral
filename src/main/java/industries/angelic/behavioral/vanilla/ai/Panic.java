package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAIPanic}: while hurt recently or burning, runs to random spots nearby. Flags: move. */
public class Panic<E extends EntityCreature> extends Goal<E> {

    private final PathMover mover;
    private final double speed;
    private Vec3 target;

    public Panic(String path, NavProfile nav, double speed) {
        super(path);
        this.mover = new PathMover(nav);
        this.speed = speed;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (entity.getAITarget() == null && !entity.isBurning()) {
            return false;
        }
        target = RandomPositions.anywhere(entity, 5, 4);
        return target != null;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        mover.tryMoveTo(agent, path(), target.xCoord, target.yCoord, target.zCoord, speed);
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return !mover.noPath();
    }

    @Override
    protected void update(Agent<E> agent) {
        Move move = mover.update(agent, path());
        if (move != null) {
            request(agent, Walker.MOVE, move);
        }
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        mover.clear();
    }
}
