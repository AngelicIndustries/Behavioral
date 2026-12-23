package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathPoint;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.entity.OwnHelpers;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/**
 * Vanilla-style movement. A pending route counts as active. A goal can keep requesting
 * the same destination without restarting its search. Use pathNow only for a probe
 * whose result the caller inspects immediately.
 */
public final class PathMover {

    /**
     * How close to a point counts as there. Vanilla's path only ends when the mob stands at its last node, so a
     * zombie pushing against a player keeps its path, and its attack goal, going.
     */
    private static final double ARRIVAL = 0.5;

    private final Navigator navigator;
    private float speed;
    /** The mob's own navigator, if it moves by it, once asked for a way; its route is this mover's until cleared. */
    private PathNavigate own;
    private EntityLiving body;
    private PathEntity followed;
    /** Where to go once the own navigator has found the way it is searching for, or null. */
    private double[] next;

    public PathMover(NavProfile profile) {
        this.navigator = new Navigator(profile);
    }

    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, double x, double y, double z,
        double speed) {
        return tryMoveTo(agent, source, x, y, z, speed, Float.NaN);
    }

    /** Paths to a point, arriving facing a way (Minecraft yaw) if the profile {@link NavProfile#turning turns}. */
    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, double x, double y, double z,
        double speed, float yaw) {
        this.speed = (float) speed;
        body = agent.host();
        own = OwnHelpers.navigator(body);
        if (own != null) {
            navigator.stop();
            // A target on the move would otherwise start the search over each time, and none would ever finish.
            if (searching()) {
                next = new double[] { x, y, z };
                return true;
            }
            return ask(x, y, z);
        }
        return navigator.request(agent, source, x, y, z, ARRIVAL, yaw);
    }

    /** The path to a point, searched for at once however long the body, or null; for {@code createPath}. */
    public Path pathNow(Agent<? extends EntityLiving> agent, String source, double x, double y, double z) {
        PathNavigate helper = OwnHelpers.navigator(agent.host());
        if (helper != null) {
            return converted(helper.getPathToXYZ(x, y, z), agent.host(), x, y, z);
        }
        navigator.goTo(x, y, z, ARRIVAL);
        navigator.searchNow(agent, source);
        return navigator.path();
    }

    /** Whether its last search found no path at all. */
    public boolean failed() {
        if (own != null) {
            return noPath() && (followed == null || !followed.isFinished());
        }
        return navigator.state() == Navigator.State.FAILED;
    }

    /** Paths to where the entity is now; like vanilla, it doesn't follow it as it moves. */
    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, Entity target, double speed) {
        return tryMoveTo(agent, source, target.posX, target.boundingBox.minY, target.posZ, speed);
    }

    /** {@code setSpeed}: changes the speed of the path being followed. */
    public void setSpeed(double speed) {
        this.speed = (float) speed;
        if (own != null) {
            own.setSpeed(speed);
        }
    }

    public boolean noPath() {
        if (own != null) {
            return own != body.getNavigator() || next == null && own.noPath();
        }
        return !navigator.isActive();
    }

    public void clear() {
        if (own != null) {
            own.clearPathEntity();
            own = null;
            followed = null;
            next = null;
        }
        navigator.stop();
    }

    /** The path being followed, or null. */
    public Path path() {
        if (own != null) {
            PathEntity path = own.getPath();
            PathPoint end = path == null ? null : path.getFinalPathPoint();
            return end == null ? null : converted(path, body, end.xCoord, end.yCoord, end.zCoord);
        }
        return navigator.path();
    }

    /** Follows the path for this tick and returns the move to request, or null. */
    public Move update(Agent<? extends EntityLiving> agent, String source) {
        if (own != null) {
            return ownMove();
        }
        navigator.update(agent, source);
        return navigator.move(speed);
    }

    /** Whether it goes by the mob's own navigator; see {@link OwnHelpers}. */
    public boolean isOwn() {
        return own != null;
    }

    private boolean ask(double x, double y, double z) {
        next = null;
        followed = null;
        return own.tryMoveToXYZ(x, y, z, speed);
    }

    /** Whether the own navigator searches with nothing to follow meanwhile. */
    private boolean searching() {
        return !own.noPath() && own.getPath() == null;
    }

    private Move ownMove() {
        if (own != body.getNavigator()) {
            return null;
        }
        if (next != null && !searching()) {
            ask(next[0], next[1], next[2]);
        }
        own.onUpdateNavigation();
        PathEntity path = own.getPath();
        if (path != null) {
            followed = path;
        }
        if (path == null || path.isFinished()
            || !body.getMoveHelper()
                .isUpdating()) {
            return null;
        }
        // The helper knows better where to go; this is where the body heads between thoughts, and what traces show.
        PathPoint point = path.getPathPointFromIndex(path.getCurrentPathIndex());
        double half = Math.ceil(body.width) / 2;
        return Move.toward(point.xCoord + half, point.yCoord, point.zCoord + half, speed)
            .planned();
    }

    private static Path converted(PathEntity path, EntityLiving body, double x, double y, double z) {
        if (path == null || path.getCurrentPathLength() == 0) {
            return null;
        }
        long[] nodes = new long[path.getCurrentPathLength()];
        for (int i = 0; i < nodes.length; i++) {
            PathPoint point = path.getPathPointFromIndex(i);
            nodes[i] = Voxel.pack(point.xCoord, point.yCoord, point.zCoord);
        }
        int size = (int) Math.ceil(body.width);
        PathPoint end = path.getFinalPathPoint();
        double dx = end.xCoord + size / 2.0 - x, dy = end.yCoord - y, dz = end.zCoord + size / 2.0 - z;
        return new Path(nodes, size, dx * dx + dy * dy + dz * dz < 2.25);
    }

    @Override
    public String toString() {
        return navigator.toString();
    }
}
