package industries.angelic.behavioral.testmob;

import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;

/**
 * The test cow flees from nearby players and otherwise roams: it walks, grazes and looks around. Deliberately small;
 * it exists to exercise the runtime, not to be a good cow.
 */
public final class TestCowBehavior {

    static final Key<EntityPlayer> THREAT = Key.of("threat", EntityPlayer.class, Persistence.REDERIVE);
    static final Key<Integer> GRAZES = Key.of("grazes", Integer.class, Persistence.PERSIST);

    private static final double NOTICE_RANGE = 7;
    private static final double FORGET_RANGE = 12;
    private static final float FLEE_SPEED = 1.6f;

    public static final Behavior<EntityTestCow> BEHAVIOR = Behavior
        .builder(
            Nodes.<EntityTestCow>fallback(
                "root",
                Nodes.sequence(
                    "flee",
                    Nodes.condition(
                        "threatened",
                        a -> a.memory()
                            .has(THREAT)),
                    Nodes.action("run", Flee::new)),
                Nodes.action("roam", Roam::new)))
        .walk(WalkProfile.DEFAULT.withTurnRate(15f))
        .sensor(TestCowBehavior::senseThreat)
        .persist(GRAZES)
        .build();

    private TestCowBehavior() {}

    /** Notices a player within 7 blocks and keeps fleeing until they are 12 blocks away. */
    private static void senseThreat(Agent<EntityTestCow> agent) {
        EntityTestCow cow = agent.host();
        EntityPlayer current = agent.memory()
            .get(THREAT);
        if (current != null && current.isEntityAlive()
            && !current.capabilities.disableDamage
            && current.worldObj == cow.worldObj
            && cow.getDistanceSqToEntity(current) < FORGET_RANGE * FORGET_RANGE) {
            return;
        }
        agent.memory()
            .set(THREAT, cow.worldObj.getClosestVulnerablePlayerToEntity(cow, NOTICE_RANGE));
    }

    static final class Flee extends Task<EntityTestCow> {

        Flee(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityPlayer threat = agent.memory()
                .get(THREAT);
            if (threat == null) {
                return Status.FAILURE;
            }
            EntityTestCow cow = agent.host();
            float away = Angles.yawToward(cow.posX - threat.posX, cow.posZ - threat.posZ);
            request(agent, Walker.MOVE, Move.heading(away, FLEE_SPEED));
            return Status.RUNNING;
        }
    }

    static final class Roam extends Task<EntityTestCow> {

        private enum Mode {
            WALK,
            GRAZE,
            GAZE
        }

        private Mode mode;
        private int ticksLeft;
        private float heading;
        private float gazeYaw;
        private int stuckTicks;

        Roam(String path) {
            super(path);
        }

        @Override
        protected void onStart(Agent<EntityTestCow> agent) {
            choose(agent);
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            if (--ticksLeft <= 0) {
                if (mode == Mode.GRAZE) {
                    agent.memory()
                        .set(
                            GRAZES,
                            agent.memory()
                                .get(GRAZES, 0) + 1);
                }
                choose(agent);
            }
            EntityTestCow cow = agent.host();
            Random random = agent.random();
            switch (mode) {
                case WALK:
                    // A correlated random walk: keep the heading, nudge it a little every tick.
                    heading += (float) random.nextGaussian() * 4f;
                    if (cow.isCollidedHorizontally && ++stuckTicks > 10) {
                        heading += 135f + random.nextFloat() * 90f;
                        stuckTicks = 0;
                    } else if (!cow.isCollidedHorizontally) {
                        stuckTicks = 0;
                    }
                    request(agent, Walker.MOVE, Move.heading(heading, 1f));
                    break;
                case GRAZE:
                    request(agent, Walker.LOOK, Look.direction(cow.rotationYaw, 55f));
                    break;
                case GAZE:
                    if (ticksLeft % 30 == 0) {
                        gazeYaw = cow.rotationYaw + (random.nextFloat() - 0.5f) * 140f;
                    }
                    request(agent, Walker.LOOK, Look.direction(gazeYaw, 0f));
                    break;
                default:
                    break;
            }
            return Status.RUNNING;
        }

        private void choose(Agent<EntityTestCow> agent) {
            Random random = agent.random();
            float bodyYaw = agent.host().rotationYaw;
            float roll = random.nextFloat();
            if (roll < 0.5f) {
                mode = Mode.WALK;
                ticksLeft = 60 + random.nextInt(100);
                heading = bodyYaw + (random.nextFloat() - 0.5f) * 90f;
            } else if (roll < 0.8f) {
                mode = Mode.GRAZE;
                ticksLeft = 40 + random.nextInt(60);
            } else {
                mode = Mode.GAZE;
                ticksLeft = 40 + random.nextInt(60);
                gazeYaw = bodyYaw;
            }
            stuckTicks = 0;
        }
    }
}
