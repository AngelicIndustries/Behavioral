package industries.angelic.behavioral.entity.act;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.steer.ContextMap;
import industries.angelic.behavioral.core.steer.Flocking;
import industries.angelic.behavioral.entity.Walker;

/**
 * Moving as a herd: Couzin's zones choose a heading from the nearby kin, a context map steers it around what the
 * walker can't step on, and a little noise keeps it from looking scripted. Fails when no kin is in range, so a
 * selector can fall back to wandering alone.
 */
public class Herd<E extends EntityLiving> extends Task<E> {

    private final Flocking flocking;
    private final Predicate<Entity> kin;
    private final float speed;
    private final Ground ground;
    private final ContextMap map = new ContextMap(16);
    private final double[] desired = new double[3];
    private float heading;

    public Herd(String path, Flocking flocking, Predicate<Entity> kin, float speed, Ground ground) {
        super(path);
        this.flocking = flocking;
        this.kin = kin;
        this.speed = speed;
        this.ground = ground;
    }

    @Override
    protected void onStart(Agent<E> agent) {
        heading = agent.host().rotationYaw;
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        E body = agent.host();
        double range = flocking.range();
        List<?> found = body.worldObj.getEntitiesWithinAABBExcludingEntity(
            body,
            body.boundingBox.expand(range, range / 2, range),
            entity -> kin.test(entity));
        if (found.isEmpty()) {
            return Status.FAILURE;
        }
        double yaw = Math.toRadians(heading);
        Flocking.Neighbours neighbours = new Flocking.Neighbours() {

            @Override
            public int count() {
                return found.size();
            }

            private Entity at(int i) {
                return (Entity) found.get(i);
            }

            @Override
            public double x(int i) {
                return at(i).posX;
            }

            @Override
            public double y(int i) {
                return 0;
            }

            @Override
            public double z(int i) {
                return at(i).posZ;
            }

            @Override
            public double hx(int i) {
                return -Math.sin(Math.toRadians(at(i).rotationYaw));
            }

            @Override
            public double hy(int i) {
                return 0;
            }

            @Override
            public double hz(int i) {
                return Math.cos(Math.toRadians(at(i).rotationYaw));
            }
        };
        float wanted = heading;
        if (flocking.desired(body.posX, 0, body.posZ, -Math.sin(yaw), 0, Math.cos(yaw), neighbours, desired)) {
            wanted = Angles.yawToward(desired[0], desired[2]);
        }
        wanted += (float) agent.random()
            .nextGaussian() * 3f;
        map.clear();
        map.addInterest(wanted, 1f, 100f);
        Obstacles.mark(map, body, ground.resized(body.width, body.height), 1.2);
        float chosen = map.resolve(0.05f);
        if (Float.isNaN(chosen)) {
            request(agent, Walker.MOVE, Move.face(wanted));
            return Status.RUNNING;
        }
        heading = chosen;
        request(agent, Walker.MOVE, Move.heading(heading, speed));
        return Status.RUNNING;
    }
}
