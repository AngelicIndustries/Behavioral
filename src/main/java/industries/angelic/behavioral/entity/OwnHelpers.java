package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.pathfinding.PathNavigate;

import industries.angelic.behavioral.core.channel.ChannelSink;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.host.Hosts;

/**
 * Moves a mob by the navigator and the move and look helpers another mod gave it, such as Nimble Spiders', which walk
 * on walls and ceilings: its goals ask for paths, moves and looks as any other's do, and those helpers carry them out.
 * It asks each tick, so a mob may gain and lose such helpers as it goes; without them it moves by its usual motor. See
 * {@link Behavior.Builder#ownHelpers()}.
 */
public final class OwnHelpers {

    private static final float FLOAT_CHANCE = 0.8f;

    private OwnHelpers() {}

    /** The navigator of a mob whose brain moves it by its own helpers, or null if it has none now. */
    public static PathNavigate navigator(EntityLiving mob) {
        Brain<?> brain = Hosts.brainOf(mob);
        return brain != null && brain.behavior()
            .ownHelpers() && present(mob) ? mob.getNavigator() : null;
    }

    static boolean present(EntityLiving mob) {
        return mob.getNavigator()
            .getClass() != PathNavigate.class
            && mob.getMoveHelper()
                .getClass() != EntityMoveHelper.class;
    }

    static final class Moves implements Motor {

        private final EntityLiving body;
        private final Motor usual;
        private final boolean floats;

        Moves(EntityLiving body, Motor usual, boolean floats) {
            this.body = body;
            this.usual = usual;
            this.floats = floats;
        }

        @Override
        public void commit(Move move) {
            if (move == null || !move.isTowardPoint() || move.isArriving() || !present(body)) {
                usual.commit(move);
                return;
            }
            EntityMoveHelper helper = body.getMoveHelper();
            // Its navigator has already told the helper where to, more exactly than the request does.
            if (!move.isPlanned() || !helper.isUpdating()) {
                helper.setMoveTo(move.x(), move.y(), move.z(), move.speed());
            }
            body.moveStrafing = 0f;
            helper.onUpdateMoveHelper();
            body.getJumpHelper()
                .doJump();
            if (move.jump() || floats && (body.isInWater() || body.handleLavaMovement())
                && body.getRNG()
                    .nextFloat() < FLOAT_CHANCE) {
                body.setJumping(true);
            }
        }

        @Override
        public void rest() {
            usual.rest();
        }
    }

    static final class Looks implements ChannelSink<Look> {

        private final EntityLiving body;
        private final Behavior<?> behavior;
        private final ChannelSink<Look> usual;

        Looks(EntityLiving body, Behavior<?> behavior, ChannelSink<Look> usual) {
            this.body = body;
            this.behavior = behavior;
            this.usual = usual;
        }

        @Override
        public void commit(Look look) {
            if (!present(body)) {
                usual.commit(look);
                return;
            }
            if (look != null) {
                double eyeY = body.posY + body.getEyeHeight();
                double yaw = Math.toRadians(look.yawFrom(body.posX, body.posZ));
                double pitch = Math.toRadians(look.pitchFrom(body.posX, eyeY, body.posZ));
                body.getLookHelper()
                    .setLookPosition(
                        body.posX - Math.sin(yaw) * Math.cos(pitch),
                        eyeY - Math.sin(pitch),
                        body.posZ + Math.cos(yaw) * Math.cos(pitch),
                        look.yawRate() > 0f ? look.yawRate()
                            : behavior.walk()
                                .headYawRate(),
                        look.pitchRate() > 0f ? look.pitchRate()
                            : behavior.walk()
                                .headPitchRate());
            }
            body.getLookHelper()
                .onUpdateLook();
        }
    }
}
