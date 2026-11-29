package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** A goal that walks by path, like most vanilla goals: it owns a {@link PathMover} and requests its moves. */
public abstract class MoverGoal<E extends EntityLiving> extends Goal<E> {

    protected final PathMover mover;

    protected MoverGoal(String path, NavProfile nav) {
        super(path);
        this.mover = new PathMover(nav);
    }

    /** Follows the path for this tick; call from {@link #update}. */
    protected final void walk(Agent<E> agent) {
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
