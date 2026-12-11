package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/**
 * Vanilla's {@code PathNavigate} for a goal: searches at once like {@code tryMoveToXYZ}, "has no path" once the end
 * is reached or nothing was found, and turns the path into move requests at the speed given. A long body's search,
 * which checks its whole outline at every pose, runs in slices instead, as the world's budget grants: it counts as a
 * path while it lasts, and {@link #failed} tells once it found none.
 */
public final class PathMover {

    /**
     * How close to a point counts as there. Vanilla's path only ends when the mob stands at its last node, so a
     * zombie pushing against a player keeps its path, and its attack goal, going.
     */
    private static final double ARRIVAL = 0.5;

    private final Navigator navigator;
    private float speed;

    public PathMover(NavProfile profile) {
        this.navigator = new Navigator(profile);
    }

    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, double x, double y, double z,
        double speed) {
        this.speed = (float) speed;
        navigator.goTo(x, y, z, ARRIVAL);
        return search(agent, source);
    }

    /** Paths to a point, arriving facing a way (Minecraft yaw) if the profile {@link NavProfile#turning turns}. */
    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, double x, double y, double z,
        double speed, float yaw) {
        this.speed = (float) speed;
        navigator.goTo(x, y, z, ARRIVAL, yaw);
        return search(agent, source);
    }

    /** The path to a point, searched for at once however long the body, or null; for {@code createPath}. */
    public Path pathNow(Agent<? extends EntityLiving> agent, String source, double x, double y, double z) {
        navigator.goTo(x, y, z, ARRIVAL);
        navigator.searchNow(agent, source);
        return navigator.path();
    }

    private boolean search(Agent<? extends EntityLiving> agent, String source) {
        return navigator.slices(agent.host()) || navigator.searchNow(agent, source) && !noPath();
    }

    /** Whether its last search found no path at all. */
    public boolean failed() {
        return navigator.state() == Navigator.State.FAILED;
    }

    /** Paths to where the entity is now; like vanilla, it doesn't follow it as it moves. */
    public boolean tryMoveTo(Agent<? extends EntityLiving> agent, String source, Entity target, double speed) {
        return tryMoveTo(agent, source, target.posX, target.boundingBox.minY, target.posZ, speed);
    }

    /** {@code setSpeed}: changes the speed of the path being followed. */
    public void setSpeed(double speed) {
        this.speed = (float) speed;
    }

    public boolean noPath() {
        return !navigator.isActive();
    }

    public void clear() {
        navigator.stop();
    }

    /** The path being followed, or null. */
    public Path path() {
        return navigator.path();
    }

    /** Follows the path for this tick and returns the move to request, or null. */
    public Move update(Agent<? extends EntityLiving> agent, String source) {
        navigator.update(agent, source);
        return navigator.move(speed);
    }

    @Override
    public String toString() {
        return navigator.toString();
    }
}
