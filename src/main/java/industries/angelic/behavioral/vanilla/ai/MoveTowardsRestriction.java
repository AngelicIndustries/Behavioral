package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAIMoveTowardsRestriction}: outside its home area, walks back toward it. Flags: move. */
public class MoveTowardsRestriction<E extends EntityCreature> extends Goal<E> {

    private final PathMover mover;
    private final double speed;
    private Vec3 target;

    public MoveTowardsRestriction(String path, NavProfile nav, double speed) {
        super(path);
        this.mover = new PathMover(nav);
        this.speed = speed;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        if (entity.isWithinHomeDistanceCurrentPosition()) {
            return false;
        }
        ChunkCoordinates home = entity.getHomePosition();
        target = RandomPositions.towards(entity, 16, 7, Vec3.createVectorHelper(home.posX, home.posY, home.posZ));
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
