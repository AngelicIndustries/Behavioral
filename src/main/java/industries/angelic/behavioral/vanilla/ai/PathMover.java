package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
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
        return navigator.request(agent, source, x, y, z, ARRIVAL, yaw);
    }

    /** The path to a point, searched for at once however long the body, or null; for {@code createPath}. */
    public Path pathNow(Agent<? extends EntityLiving> agent, String source, double x, double y, double z) {
        navigator.goTo(x, y, z, ARRIVAL);
        navigator.searchNow(agent, source);
        return navigator.path();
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
