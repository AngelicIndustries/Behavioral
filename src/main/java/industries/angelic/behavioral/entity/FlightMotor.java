package industries.angelic.behavioral.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.entity.body.WingFlight;

/**
 * The single writer of a flyer's motion and yaw, flying as modern flyers do: each tick it pushes the body toward
 * where it goes and leaves the body to slow itself, so a flyer swings wide, overshoots and drifts as the originals
 * do, where {@link SteerMotor} brakes onto its course. {@link Profile#hovering} flies as vanilla's
 * {@code FlyingMoveControl} does, for bees, parrots and Alex's Mobs' fly: it turns toward the point and pushes
 * forward, and straight up or down, at its flying speed. {@link Profile#thrust} flies as Alex's Mobs'
 * {@code FlightMoveController} does: it pushes straight at the point, faces where it goes or its target, and halves
 * its speed when it gets there. Both turn no faster than the body's size allows.
 *
 * <p>
 * While it flies the body must move by its motion without gravity: call {@link #travel} from its
 * {@code moveEntityWithHeading} then, and vanilla's otherwise.
 */
public final class FlightMotor implements Motor {

    private final EntityLiving body;
    private final Profile profile;

    public FlightMotor(EntityLiving body, Profile profile) {
        this.body = body;
        this.profile = profile;
    }

    public static <E extends EntityLiving> Motor.Factory<E> of(Profile profile) {
        return (body, behavior) -> new FlightMotor(body, profile);
    }

    /**
     * Moves a flying body by its motion, without gravity and with modern's drag: 0.91 across in the air (the
     * ground's slipperiness times that on it) and 0.98 up and down. Its legs swing as vanilla's do.
     */
    public static void travel(EntityLivingBase body) {
        float drag = 0.91F;
        if (body.onGround) {
            Block below = body.worldObj.getBlock(
                MathHelper.floor_double(body.posX),
                MathHelper.floor_double(body.boundingBox.minY) - 1,
                MathHelper.floor_double(body.posZ));
            drag = below.slipperiness * 0.91F;
        }
        travel(body, drag, .98);
        MobLocomotion.updateHorizontalGait(body);
    }

    /** Apply one flight step with species-specific drag. The caller owns its gait and any swimming physics. */
    public static void travel(EntityLivingBase body, double horizontalDrag, double verticalDrag) {
        if (body instanceof EntityLiving && !WingFlight.prepare((EntityLiving) body)) {
            // A flyer without a walking mode still settles on the floor.
            body.motionY = Math.min(-.08, body.motionY - .08);
            body.fallDistance = 0;
        }
        body.moveEntity(body.motionX, body.motionY, body.motionZ);
        body.motionX *= horizontalDrag;
        body.motionY *= verticalDrag;
        body.motionZ *= horizontalDrag;
    }

    @Override
    public void commit(Move move) {
        rest();
        if (move == null) {
            return;
        }
        if (!WingFlight.canFly(body)) {
            // Still face the destination so the mob can turn away from an obstruction.
            if (move.hasFacing()) turn(move.facingYaw());
            else if (move.isTowardPoint()) turn(move.yawFrom(body.posX, body.posZ));
            if (body.onGround && move.isTowardPoint() && move.speed() > 0 && !move.isArriving()) {
                // Flight-only motors can shuffle out of a narrow passage.
                double dx = move.x() - body.posX, dz = move.z() - body.posZ;
                double gain = .045 / Math.max(1, Math.hypot(dx, dz));
                body.motionX += dx * gain;
                body.motionZ += dz * gain;
            }
            return;
        }
        // A jump only matters in water or on the ground, where the body moves as vanilla's does: floating up.
        body.setJumping(move.jump());
        if (move.isLaunch()) {
            body.motionX = move.launchX();
            body.motionY = move.launchY();
            body.motionZ = move.launchZ();
            if (move.hasFacing()) {
                turn(move.facingYaw());
            }
            return;
        }
        if (move.speed() <= 0f || move.isInputs()) {
            // A modern flight controller does nothing for a strafe; a request only to face turns the body.
            if (move.hasFacing()) {
                turn(move.facingYaw());
            } else if (move.speed() <= 0f) {
                turn(move.yawFrom(body.posX, body.posZ));
            }
            return;
        }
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
        if (profile.thrust) {
            thrust(move, dx, dy, dz);
        } else {
            hover(move, dx, dy, dz);
        }
    }

    /** {@code FlightMoveController.tick}. */
    private void thrust(Move move, double dx, double dy, double dz) {
        if (move.isArriving()) {
            body.motionX *= 0.5D;
            body.motionY *= 0.5D;
            body.motionZ *= 0.5D;
            return;
        }
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-6D) {
            return;
        }
        double push = thrust(move.speed(), profile) / length;
        body.motionX += dx * push;
        body.motionZ += dz * push;
        if (profile.brakesVertically) {
            body.motionY = brakedClimb(body.motionY, dy, move.speed() * profile.speedGeneral);
        } else {
            body.motionY += dy * push;
        }
        if (profile.sways) {
            sway(length);
        }
        if (profile.ySupport) {
            body.motionY += move.speed() * speedAttribute()
                * profile.speedGeneral
                * MathHelper.clamp_double(dy, -1.0D, 1.0D)
                * 0.6D;
        }
        EntityLivingBase target = body.getAttackTarget();
        if (profile.facesTarget && target != null) {
            turn(Angles.yawToward(target.posX - body.posX, target.posZ - body.posZ));
        } else if (move.hasFacing()) {
            turn(move.facingYaw());
        } else if (profile.facesCourse) {
            turn(Angles.yawToward(dx, dz));
        } else if (body.motionX * body.motionX + body.motionZ * body.motionZ > 1.0E-6D) {
            turn(Angles.yawToward(body.motionX, body.motionZ));
        }
    }

    /**
     * Alex's Mobs' murmur head and farseer {@code strafPlus}: a push across its left side and up and down, rocking
     * two blocks either way every 31 ticks, times 0.003 of the way to go, at most 100 blocks; and a little lift
     * against a wall it bumps into on the way to its target.
     */
    private void sway(double distance) {
        float angle = (body.renderYawOffset + 90.0F) * (float) Math.PI / 180.0F;
        float radius = MathHelper.sin(body.ticksExisted * 0.2F) * 2.0F;
        double scale = 0.003D * Math.min(distance, 100.0D);
        body.motionX += radius * MathHelper.sin((float) Math.PI + angle) * scale;
        body.motionY += radius * -Math.cos(angle - Math.PI / 2.0D) * scale;
        body.motionZ += radius * MathHelper.cos(angle) * scale;
        if (body.getAttackTarget() != null && body.isCollidedHorizontally) {
            body.motionY += 0.005D;
        }
    }

    /** {@code FlyingMoveControl.tick}, with the push its inputs give the body under modern's travel. */
    private void hover(Move move, double dx, double dy, double dz) {
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (move.isArriving() || dx * dx + dy * dy + dz * dz < 2.5E-7D) {
            return;
        }
        turn(move.hasFacing() ? move.facingYaw() : Angles.yawToward(dx, dz));
        double speed = move.speed() * (body.onGround ? speedAttribute() : profile.flyingSpeed);
        double up = Math.abs(dy) > 1.0E-5D || horizontal > 1.0E-5D ? (dy > 0 ? speed : -speed) : 0;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        body.rotationPitch = Angles.approach(body.rotationPitch, pitch, profile.pitchTurn);
        // Modern's moveRelative: the inputs, at most one long, times the air's 0.02 or the ground's grip.
        double inputs = Math.sqrt(speed * speed + up * up);
        double scale = (body.onGround ? speed : 0.02D) / Math.max(1.0D, inputs);
        double yaw = Math.toRadians(body.rotationYaw);
        body.motionX += -Math.sin(yaw) * speed * scale;
        body.motionY += up * scale;
        body.motionZ += Math.cos(yaw) * speed * scale;
    }

    private void turn(float yaw) {
        body.rotationYaw = Angles.approach(body.rotationYaw, yaw, turnRate(profile, body.width));
        body.renderYawOffset = body.rotationYaw;
    }

    /** The most a body this wide turns a tick: the profile's rate, or by default one from its size. */
    static float turnRate(Profile profile, float width) {
        return Float.isNaN(profile.turnRate) ? WalkProfile.NATURAL.turnRate(width) : profile.turnRate;
    }

    /** {@code FlightMoveController}'s push a tick toward where it flies, at a speed modifier. */
    static double thrust(double speed, Profile profile) {
        return speed * profile.speedGeneral * 0.05D;
    }

    /**
     * The upward motion after a tick of climbing or sinking {@code dy} toward a height, for a profile
     * {@link Profile#brakingVertically() braking vertically}: at a speed that tapers off near the height, at most
     * 0.65 times {@code most}, changing by at most 0.05 times it a tick.
     */
    static double brakedClimb(double motionY, double dy, double most) {
        double wanted = MathHelper.clamp_double(dy * 0.12D, -0.65D * most, 0.65D * most);
        return motionY + MathHelper.clamp_double(wanted / 0.98D - motionY, -0.05D * most, 0.05D * most);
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

    /** How a flyer flies. Immutable; the {@code with} methods return copies. */
    public static final class Profile {

        private final boolean thrust;
        private final float speedGeneral;
        private final float flyingSpeed;
        private final float pitchTurn;
        private final boolean facesTarget;
        private final boolean ySupport;
        private final float turnRate;
        private final boolean facesCourse;
        private final boolean brakesVertically;
        private final boolean sways;

        private Profile(boolean thrust, float speedGeneral, float flyingSpeed, float pitchTurn, boolean facesTarget,
            boolean ySupport, float turnRate) {
            this(thrust, speedGeneral, flyingSpeed, pitchTurn, facesTarget, ySupport, turnRate, false, false, false);
        }

        private Profile(boolean thrust, float speedGeneral, float flyingSpeed, float pitchTurn, boolean facesTarget,
            boolean ySupport, float turnRate, boolean facesCourse, boolean brakesVertically, boolean sways) {
            this.thrust = thrust;
            this.speedGeneral = speedGeneral;
            this.flyingSpeed = flyingSpeed;
            this.pitchTurn = pitchTurn;
            this.facesTarget = facesTarget;
            this.ySupport = ySupport;
            this.turnRate = turnRate;
            this.facesCourse = facesCourse;
            this.brakesVertically = brakesVertically;
            this.sways = sways;
        }

        /**
         * Vanilla's {@code FlyingMoveControl(mob, maxTurn, hoversInPlace)}.
         *
         * @param flyingSpeed the mob's {@code FLYING_SPEED} attribute, which 1.7.10 lacks
         * @param maxTurn     how fast it pitches, in degrees per tick
         */
        public static Profile hovering(float flyingSpeed, float maxTurn) {
            return new Profile(false, 0f, flyingSpeed, maxTurn, false, false, Float.NaN);
        }

        /**
         * Alex's Mobs' {@code FlightMoveController(mob, speedGeneral)}: it pushes {@code 0.05 * speedGeneral} times
         * the speed a tick, and faces its target while it has one.
         */
        public static Profile thrust(float speedGeneral) {
            return new Profile(true, speedGeneral, 0f, 0f, true, false, Float.NaN);
        }

        /** Whether a thrusting flyer faces its target as it flies, or where it goes ({@code shouldLookAtTarget}). */
        public Profile facingTarget(boolean faces) {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                faces,
                ySupport,
                turnRate,
                facesCourse,
                brakesVertically,
                sways);
        }

        /** A thrusting flyer that also pushes up or down by its movement speed ({@code needsYSupport}). */
        public Profile withYSupport() {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                facesTarget,
                true,
                turnRate,
                facesCourse,
                brakesVertically,
                sways);
        }

        /** A turn rate of its own, in degrees per tick, rather than one from the body's size. */
        public Profile withTurnRate(float degreesPerTick) {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                facesTarget,
                ySupport,
                degreesPerTick,
                facesCourse,
                brakesVertically,
                sways);
        }

        /**
         * A thrusting flyer that faces the way it is sent rather than the way it drifts, so a pull or a knock doesn't
         * turn it.
         */
        public Profile facingCourse() {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                facesTarget,
                ySupport,
                turnRate,
                true,
                brakesVertically,
                sways);
        }

        /**
         * A thrusting flyer that brakes before a height rather than overshooting it, for one that carries others
         * through the air.
         */
        public Profile brakingVertically() {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                facesTarget,
                ySupport,
                turnRate,
                facesCourse,
                true,
                sways);
        }

        /**
         * A thrusting flyer that sways from side to side and up and down as it goes, the wider the farther it has to
         * go, and shimmies up what it runs into while it has a target, as Alex's Mobs' murmur head and farseer move.
         */
        public Profile swaying() {
            return new Profile(
                thrust,
                speedGeneral,
                flyingSpeed,
                pitchTurn,
                facesTarget,
                ySupport,
                turnRate,
                facesCourse,
                brakesVertically,
                true);
        }
    }
}
