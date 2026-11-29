package industries.angelic.behavioral.entity.act;

import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.Sensor;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.steer.ContextMap;
import industries.angelic.behavioral.core.steer.Escape;
import industries.angelic.behavioral.entity.Walker;

/**
 * Prey that weighs a threat rather than counting blocks: a sense that remembers the nearest player as a threat
 * once they come inside the flight distance of {@link Escape}, given how fast and how directly they approach and how
 * much the prey has invested where it is, and a task that runs along a sampled escape heading, steering around
 * blocked ground and resampling now and then so the flight zig-zags.
 */
public final class Flee {

    private Flee() {}

    /**
     * @param threat         where the threat is remembered while it counts as one
     * @param flightDistance where the current flight distance is written, for traces and the inspector
     * @param investment     what the prey would give up by leaving now, 0 to 1, e.g. how hungry a grazer is
     */
    public static <E extends EntityLiving> Sensor<E> sense(Escape escape, double range, Key<Entity> threat,
        Key<Float> flightDistance, Function<Agent<E>, Float> investment) {
        double[] last = { Double.NaN };
        double[] closing = { 0 };
        return agent -> {
            E prey = agent.host();
            Entity current = agent.memory()
                .get(threat);
            EntityPlayer nearest = prey.worldObj.getClosestVulnerablePlayerToEntity(prey, range);
            Entity watched = current != null && !current.isDead ? current : nearest;
            if (watched == null) {
                last[0] = Double.NaN;
                agent.memory()
                    .remove(threat);
                return;
            }
            double distance = prey.getDistanceToEntity(watched);
            // Smoothed closing speed in blocks per tick; positions only move every tick or two.
            if (!Double.isNaN(last[0])) {
                closing[0] = closing[0] * 0.7 + (last[0] - distance) * 0.3;
            }
            last[0] = distance;
            double mx = watched.posX - watched.prevPosX;
            double mz = watched.posZ - watched.prevPosZ;
            double moved = Math.sqrt(mx * mx + mz * mz);
            double directness = 0;
            if (moved > 1e-3) {
                double tx = prey.posX - watched.posX;
                double tz = prey.posZ - watched.posZ;
                double length = Math.max(1e-6, Math.sqrt(tx * tx + tz * tz));
                directness = (mx * tx + mz * tz) / (moved * length);
            }
            double fid = escape.flightDistance(closing[0], directness, investment.apply(agent));
            agent.memory()
                .set(flightDistance, (float) Math.round(fid * 10) / 10f);
            if (escape.shouldFlee(current != null, distance, fid)) {
                if (current == null) {
                    agent.memory()
                        .set(threat, watched);
                }
            } else if (current != null) {
                agent.memory()
                    .remove(threat);
            }
        };
    }

    /** Runs from the remembered threat; fails once there is none. */
    public static class Run<E extends EntityLiving> extends Task<E> {

        private final Escape escape;
        private final Key<Entity> threat;
        private final float speed;
        private final int resampleTicks;
        private final Ground ground;
        private final ContextMap map = new ContextMap(16);
        private float heading;
        private int ticks;

        /** @param resampleTicks how often to pick a new escape heading; 0 to keep the first */
        public Run(String path, Escape escape, Key<Entity> threat, float speed, int resampleTicks, Ground ground) {
            super(path);
            this.escape = escape;
            this.threat = threat;
            this.speed = speed;
            this.resampleTicks = resampleTicks;
            this.ground = ground;
        }

        @Override
        protected void onStart(Agent<E> agent) {
            ticks = 0;
            heading = Float.NaN;
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            E prey = agent.host();
            Entity from = agent.memory()
                .get(threat);
            if (from == null) {
                return Status.FAILURE;
            }
            float bearing = Angles.yawToward(from.posX - prey.posX, from.posZ - prey.posZ);
            if (Float.isNaN(heading) || resampleTicks > 0 && ticks % resampleTicks == 0) {
                heading = escape.heading(bearing, agent.random());
            }
            ticks++;
            map.clear();
            map.addInterest(heading, 1f, 120f);
            map.addDanger(bearing, 0.5f, 60f);
            Obstacles.mark(map, prey, ground.resized(prey.width, prey.height), 1.2);
            float chosen = map.resolve(0.1f);
            if (!Float.isNaN(chosen)) {
                request(agent, Walker.MOVE, Move.heading(chosen, speed));
            }
            return Status.RUNNING;
        }
    }
}
