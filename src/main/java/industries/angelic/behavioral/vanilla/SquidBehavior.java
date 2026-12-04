package industries.angelic.behavioral.vanilla;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntitySquid;

/**
 * The vanilla squid on Behavioral. Its AI only picks a swimming direction; the squid's own swim stroke turns that
 * into motion and turns the body, so the direction is the squid's one channel and the brain leaves its rotation
 * alone.
 */
public final class SquidBehavior {

    /** Which way to swim, before the stroke's speed; written into the squid's own swim direction. */
    public static final Channel<float[]> SWIM = Channel.highestPriority("swim", float[].class);

    public static final Behavior<EntitySquid> BEHAVIOR = Behavior.builder(Nodes.<EntitySquid>action("swim", Swim::new))
        .channel(SWIM, squid -> direction -> {
            if (direction != null) {
                AccessorEntitySquid swim = (AccessorEntitySquid) squid;
                swim.behavioral$setSwimX(direction[0]);
                swim.behavioral$setSwimY(direction[1]);
                swim.behavioral$setSwimZ(direction[2]);
            }
        })
        .rotationOwnedByMob()
        // Vanilla squids never jump; a floating walker's jumps would add to the swim stroke.
        .walk(WalkProfile.DEFAULT.sinking())
        .build();

    /** Pulls asked for this tick, which the squid's swim takes over its own direction. */
    private static final Map<EntitySquid, float[]> PULLS = new WeakHashMap<>();

    private SquidBehavior() {}

    /**
     * Sets a squid's swim direction, as modern {@code Squid.setMovementVector}: Alex's Mobs' frilled shark pulls its
     * prey into its mouth this way. A vanilla squid keeps it until its own AI picks another; a replaced one takes it
     * over its own for its next tick, so asked again each tick the squid keeps to it.
     */
    public static void drawToward(EntitySquid squid, float x, float y, float z) {
        AccessorEntitySquid swim = (AccessorEntitySquid) squid;
        swim.behavioral$setSwimX(x);
        swim.behavioral$setSwimY(y);
        swim.behavioral$setSwimZ(z);
        PULLS.put(squid, new float[] { x, y, z });
    }

    /** {@code EntitySquid.updateEntityActionState}: a new random direction now and then, none once idle. */
    private static final class Swim extends Task<EntitySquid> {

        private final float[] direction = new float[3];

        Swim(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntitySquid> agent) {
            EntitySquid squid = agent.host();
            float[] pull = PULLS.remove(squid);
            if (pull != null) {
                request(agent, SWIM, pull);
                return Status.RUNNING;
            }
            boolean still = direction[0] == 0.0F && direction[1] == 0.0F && direction[2] == 0.0F;
            if (squid.getAge() > 100) {
                direction[0] = direction[1] = direction[2] = 0.0F;
            } else if (squid.getRNG()
                .nextInt(50) == 0 || !squid.isInWater()
                || still) {
                    float angle = squid.getRNG()
                        .nextFloat() * (float) Math.PI
                        * 2.0F;
                    direction[0] = MathHelper.cos(angle) * 0.2F;
                    direction[1] = -0.1F + squid.getRNG()
                        .nextFloat() * 0.2F;
                    direction[2] = MathHelper.sin(angle) * 0.2F;
                }
            request(agent, SWIM, direction.clone());
            return Status.RUNNING;
        }
    }
}
