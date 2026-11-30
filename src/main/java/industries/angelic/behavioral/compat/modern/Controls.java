package industries.angelic.behavioral.compat.modern;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.PathMover;

/**
 * A mob's modern controls, shared by its goals the way {@code getNavigation()}, {@code getMoveControl()},
 * {@code getLookControl()} and {@code getJumpControl()} are: goals tell them what they want, and once per tick
 * {@link ModernGoals#controls()} turns that into the brain's move and look requests. A mob whose original had its
 * own move control steers through its motor instead (a {@code SteerMotor} for flyers and swimmers).
 */
public final class Controls {

    static final Key<Controls> KEY = Key.of("modernControls", Controls.class, Persistence.TRANSIENT);

    private final Navigation navigation;
    private final MoveControl move = new MoveControl();
    private final LookControl look = new LookControl();
    private final JumpControl jump = new JumpControl();

    private Controls(NavProfile nav) {
        this.navigation = new Navigation(nav);
    }

    /** The mob's controls, made on first use with its navigation profile. */
    public static Controls of(Agent<? extends EntityLiving> agent, NavProfile nav) {
        Controls controls = agent.memory()
            .get(KEY);
        if (controls == null) {
            controls = new Controls(nav);
            agent.memory()
                .set(KEY, controls);
        }
        return controls;
    }

    public Navigation navigation() {
        return navigation;
    }

    public MoveControl move() {
        return move;
    }

    public LookControl look() {
        return look;
    }

    public JumpControl jump() {
        return jump;
    }

    /**
     * {@code PathNavigation}: paths found at once and followed every tick. As in modern versions, asking again for
     * the block the path already heads to keeps the path, so goals can call {@code moveTo} every tick.
     */
    public static final class Navigation {

        private final NavProfile profile;
        private final PathMover mover;
        private PathMover probe;
        private Agent<? extends EntityLiving> agent;
        private long target = Long.MIN_VALUE;

        Navigation(NavProfile nav) {
            this.profile = nav;
            this.mover = new PathMover(nav);
        }

        void bind(Agent<? extends EntityLiving> agent) {
            this.agent = agent;
        }

        public boolean moveTo(double x, double y, double z, double speed) {
            long block = Voxel.pack(Voxel.block(x), Voxel.block(y), Voxel.block(z));
            if (block == target && isInProgress()) {
                mover.setSpeed(speed);
                return true;
            }
            target = block;
            return mover.tryMoveTo(agent, "modern/navigation", x, y, z, speed);
        }

        public boolean moveTo(Entity target, double speed) {
            return moveTo(target.posX, target.boundingBox.minY, target.posZ, speed);
        }

        public void setSpeedModifier(double speed) {
            mover.setSpeed(speed);
        }

        /** {@code isDone()}: no path, or at its end. */
        public boolean isDone() {
            return mover.noPath();
        }

        public boolean isInProgress() {
            return !mover.noPath();
        }

        public void stop() {
            mover.clear();
            target = Long.MIN_VALUE;
        }

        public Path getPath() {
            return mover.path();
        }

        /** {@code createPath}: the path there, or null, without following it. */
        public Path createPath(double x, double y, double z) {
            if (probe == null) {
                probe = new PathMover(profile);
            }
            probe.tryMoveTo(agent, "modern/createPath", x, y, z, 1.0D);
            Path path = probe.path();
            probe.clear();
            return path;
        }

        public Path createPath(Entity target) {
            return createPath(target.posX, target.boundingBox.minY, target.posZ);
        }

        Move tick() {
            return mover.update(agent, "modern/navigation");
        }
    }

    /**
     * {@code MoveControl}: a wanted position, or a strafe. A wanted position holds until the body gets there, a new
     * one replaces it, {@link #stop()} or 20 ticks pass, as Alex's Mobs' flight controller keeps it; vanilla's
     * holds for one tick, which goals that set it every tick don't notice.
     */
    public static final class MoveControl {

        private static final int HOLD = 20;

        private boolean wanted;
        private int age;
        private double x;
        private double y;
        private double z;
        private double speed;
        private float strafeForward;
        private float strafeRight;
        private boolean strafing;
        private Entity strafeFacing;
        private Move launch;

        public void setWantedPosition(double x, double y, double z, double speed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
            this.wanted = true;
            this.age = 0;
            this.strafing = false;
        }

        /** {@code setWait()}: drops the wanted position. */
        public void stop() {
            wanted = false;
        }

        /**
         * {@code strafe(forward, right)}: walk relative to where the mob faces, at the speed last wanted, with these
         * inputs as modern takes them: a negative forward backs away, a positive right goes left, as modern's does.
         */
        public void strafe(float forward, float right) {
            strafe(forward, right, null);
        }

        /**
         * A strafe turning the body to face {@code facing} as it goes, for goals that strafe and call
         * {@code mob.lookAt(target)}, which turns the body itself.
         */
        public void strafe(float forward, float right, Entity facing) {
            this.strafeForward = forward;
            this.strafeRight = right;
            this.strafeFacing = facing;
            this.strafing = true;
            this.wanted = false;
        }

        /**
         * Not in modern versions: sets the body's motion this tick, for hops and leaps that modern goals write with
         * {@code setDeltaMovement}. The motor applies it, so it doesn't count as a foreign write.
         */
        public void launch(double motionX, double motionY, double motionZ) {
            this.launch = Move.launch(motionX, motionY, motionZ);
            this.wanted = false;
            this.strafing = false;
        }

        /** {@link #launch(double, double, double)}, turning the body to {@code yaw}. */
        public void launch(double motionX, double motionY, double motionZ, float yaw) {
            launch(motionX, motionY, motionZ);
            this.launch = Move.launch(motionX, motionY, motionZ, yaw);
        }

        public boolean hasWanted() {
            return wanted;
        }

        public double getWantedX() {
            return x;
        }

        public double getWantedY() {
            return y;
        }

        public double getWantedZ() {
            return z;
        }

        public double getSpeedModifier() {
            return speed;
        }

        Move take(EntityLiving mob) {
            if (launch != null) {
                Move taken = launch;
                launch = null;
                return taken;
            }
            if (strafing) {
                strafing = false;
                float yaw = strafeFacing == null ? mob.rotationYaw
                    : (float) Math.toDegrees(Math.atan2(strafeFacing.posZ - mob.posZ, strafeFacing.posX - mob.posX))
                        - 90f;
                strafeFacing = null;
                // Modern's strafe walks at the last wanted speed; "right" is its xxa, which is to the left.
                return Move.inputs(strafeForward, strafeRight, (float) (speed > 0 ? speed : 1.0D), yaw);
            }
            if (!wanted) {
                return null;
            }
            double dx = x - mob.posX;
            double dy = y - mob.posY;
            double dz = z - mob.posZ;
            double size = Math.max(0.5, (mob.width + mob.height) / 2.0);
            if (++age > HOLD || dx * dx + dy * dy + dz * dz < size * size) {
                wanted = false;
                return null;
            }
            return Move.toward(x, y, z, (float) speed);
        }
    }

    /**
     * {@code LookControl}: where to look, with modern's turn limits. As in modern versions a wish holds for two ticks,
     * so goals that run every other tick keep looking.
     */
    public static final class LookControl {

        private static final int HOLD = 2;

        private Look wish;
        private int cooldown;

        public void setLookAt(double x, double y, double z, float yawMax, float pitchMax) {
            wish = Look.at(x, y, z)
                .withRates(yawMax, pitchMax);
            cooldown = HOLD;
        }

        public void setLookAt(double x, double y, double z) {
            setLookAt(x, y, z, 10f, 40f);
        }

        public void setLookAt(Entity entity, float yawMax, float pitchMax) {
            setLookAt(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ, yawMax, pitchMax);
        }

        Look take() {
            if (cooldown <= 0) {
                wish = null;
                return null;
            }
            cooldown--;
            return wish;
        }
    }

    /** {@code JumpControl}. */
    public static final class JumpControl {

        private boolean jump;

        public void jump() {
            jump = true;
        }

        boolean take() {
            boolean taken = jump;
            jump = false;
            return taken;
        }
    }

    /**
     * Turns this tick's wishes into requests; the navigation's path wins over a wanted position. A mob held
     * {@code still} drops its path and its move and jump wishes.
     */
    void flush(ModernGoals.ControlsTask<?> task, Agent<? extends EntityLiving> agent, boolean still) {
        navigation.bind(agent);
        EntityLiving mob = agent.host();
        if (still) {
            navigation.stop();
        }
        Move move = navigation.isInProgress() ? navigation.tick() : null;
        Move wanted = this.move.take(mob);
        if (move == null || wanted != null && wanted.isLaunch()) {
            move = wanted;
        }
        if (jump.take()) {
            move = (move != null ? move : Move.face(mob.rotationYaw)).jumping();
        }
        if (move != null && !still) {
            task.submit(agent, Walker.MOVE, move);
        }
        Look wish = look.take();
        if (wish != null) {
            task.submit(agent, Walker.LOOK, wish);
        }
    }

    void bind(Agent<? extends EntityLiving> agent) {
        navigation.bind(agent);
    }
}
