package industries.angelic.behavioral.vanilla;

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

    private SquidBehavior() {}

    /** {@code EntitySquid.updateEntityActionState}: a new random direction now and then, none once idle. */
    private static final class Swim extends Task<EntitySquid> {

        private final float[] direction = new float[3];

        Swim(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntitySquid> agent) {
            EntitySquid squid = agent.host();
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
