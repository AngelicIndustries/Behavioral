package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;

/**
 * The single writer of a flyer's or swimmer's motion and body yaw. Each tick it changes the velocity toward the
 * requested one (direction times speed) by at most {@link Profile#acceleration}, the way vanilla's ghast, bat and
 * squid write their motion, and turns the body toward where it goes or toward the request's facing. A swimmer's
 * motor only steers in water; out of it the body falls as usual, though launches still apply.
 */
public final class SteerMotor implements Motor {

    private final EntityLiving body;
    private final Profile profile;

    public SteerMotor(EntityLiving body, Profile profile) {
        this.body = body;
        this.profile = profile;
    }

    public static <E extends EntityLiving> Motor.Factory<E> of(Profile profile) {
        return (body, behavior) -> new SteerMotor(body, profile);
    }

    @Override
    public void commit(Move move) {
        // The walking inputs are this motor's too: a jump flag left from the mob's own AI would keep a swimmer
        // rising through 1.7.10's swim-up impulse.
        rest();
        // A launch is an impulse, so a swimmer can still hop or leap out of the water.
        if (move != null && move.isLaunch()) {
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            turn(move);
            return;
        }
        if (profile.waterOnly && !body.isInWater()) {
            return;
        }
        double tx = 0;
        double ty = 0;
        double tz = 0;
        if (move != null && move.speed() > 0f && !move.isArriving()) {
            double dx;
            double dy;
            double dz;
            if (move.isTowardPoint()) {
                dx = move.x() - body.posX;
                dy = move.y() - body.posY;
                dz = move.z() - body.posZ;
            } else {
                double yaw = Math.toRadians(move.yawFrom(body.posX, body.posZ));
                double pitch = Math.toRadians(move.pitchFrom(body.posX, body.posY, body.posZ));
                dx = -Math.sin(yaw) * Math.cos(pitch);
                dy = -Math.sin(pitch);
                dz = Math.cos(yaw) * Math.cos(pitch);
            }
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length > 1e-6) {
                double speed = move.speed() * speedAttribute();
                // Slow down on arrival instead of overshooting a point.
                if (move.isTowardPoint()) {
                    speed = Math.min(speed, length * profile.arrivalGain);
                }
                tx = dx / length * speed;
                ty = dy / length * speed;
                tz = dz / length * speed;
            }
        } else if (!profile.hovers) {
            // Nothing requested: keep drifting under the body's own physics.
            turn(move);
            return;
        }
        double ax = tx - body.motionX;
        double ay = ty - body.motionY;
        double az = tz - body.motionZ;
        double change = Math.sqrt(ax * ax + ay * ay + az * az);
        if (change > profile.acceleration) {
            double scale = profile.acceleration / change;
            ax *= scale;
            ay *= scale;
            az *= scale;
        }
        body.motionX += ax;
        body.motionY += ay;
        body.motionZ += az;
        turn(move);
    }

    private void turn(Move move) {
        float target;
        if (move != null && move.hasFacing()) {
            target = move.facingYaw();
        } else if (body.motionX * body.motionX + body.motionZ * body.motionZ > 1e-4) {
            target = Angles.yawToward(body.motionX, body.motionZ);
        } else if (move != null) {
            // A vertical waypoint has no bearing. Inventing one here turns a flyer
            // into the wall it is trying to climb past. A raw impulse has no yaw either.
            if (move.isLaunch()) return;
            if (move.isTowardPoint()) {
                double dx = move.x() - body.posX, dz = move.z() - body.posZ;
                if (dx * dx + dz * dz < 1e-12) return;
            }
            target = move.yawFrom(body.posX, body.posZ);
        } else {
            return;
        }
        body.rotationYaw = Angles.approach(body.rotationYaw, target, profile.turnRate);
        if (profile.bodyFollowsYaw) {
            body.renderYawOffset = body.rotationYaw;
        }
    }

    private double speedAttribute() {
        IAttributeInstance speed = body.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        return speed == null ? 0.1 : speed.getAttributeValue();
    }

    @Override
    public void rest() {
        body.moveForward = 0f;
        body.moveStrafing = 0f;
        body.setJumping(false);
    }

    /** How a flyer or swimmer steers. Immutable; the {@code with} methods return copies. */
    public static final class Profile {

        /** A flyer that hovers in place when nothing is requested, like a blaze or a bat. */
        public static final Profile FLYER = new Profile(0.1, 20f, 0.5, true, false, true);
        /**
         * A swimmer that only steers in water and holds its depth when nothing is requested, as modern fish do;
         * {@link #drifting()} for one that sinks and drifts, like a squid.
         */
        public static final Profile SWIMMER = new Profile(0.05, 10f, 0.5, true, true, true);

        private final double acceleration;
        private final float turnRate;
        private final double arrivalGain;
        private final boolean hovers;
        private final boolean waterOnly;
        private final boolean bodyFollowsYaw;

        private Profile(double acceleration, float turnRate, double arrivalGain, boolean hovers, boolean waterOnly,
            boolean bodyFollowsYaw) {
            this.acceleration = acceleration;
            this.turnRate = turnRate;
            this.arrivalGain = arrivalGain;
            this.hovers = hovers;
            this.waterOnly = waterOnly;
            this.bodyFollowsYaw = bodyFollowsYaw;
        }

        /** The most the velocity changes in one tick, in blocks per tick. */
        public Profile withAcceleration(double blocksPerTick) {
            return new Profile(blocksPerTick, turnRate, arrivalGain, hovers, waterOnly, bodyFollowsYaw);
        }

        public Profile withTurnRate(float degreesPerTick) {
            return new Profile(acceleration, degreesPerTick, arrivalGain, hovers, waterOnly, bodyFollowsYaw);
        }

        /** Without a request, keep drifting rather than braking to a hover. */
        public Profile drifting() {
            return new Profile(acceleration, turnRate, arrivalGain, false, waterOnly, bodyFollowsYaw);
        }
    }
}
