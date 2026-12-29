package industries.angelic.behavioral.compat.modern;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.Detail;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.host.Hosts;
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
        this.navigation = new Navigation(nav, move);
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

    /**
     * The controls of the mob's brain, or null if it has no brain or one without modern controls: what another mob
     * steers it with, as modern code calls another mob's {@code getNavigation()}.
     */
    public static Controls of(EntityLiving mob) {
        Brain<?> brain = Hosts.brainOf(mob);
        return brain == null ? null
            : brain.agent()
                .memory()
                .get(KEY);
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
     * {@code PathNavigation}: paths planned in slices and followed every tick. As
     * in modern versions, asking again for the block the path already heads to keeps the path, so goals can call
     * {@code moveTo} every tick. While its profile is {@link NavProfile#direct() direct} it sets the wanted position
     * instead and is always done, as {@code DirectPathNavigator}; when the profile switches, the path is dropped, as
     * swapping navigators drops it.
     */
    public static final class Navigation {

        private final NavProfile profile;
        private final PathMover mover;
        private final MoveControl move;
        private PathMover probe;
        private Agent<? extends EntityLiving> agent;
        private NavProfile active;
        private long target = Long.MIN_VALUE;
        private float targetYaw = Float.NaN;
        /**
         * Until when, world ticks, asking again for the block its last search found no way to, or reached at once,
         * answers as that search did rather than searching again; and that answer.
         */
        private long retryAt = Long.MIN_VALUE;
        private boolean lastFound;
        /** The block whose path it came to the end of, or {@link Long#MIN_VALUE}. */
        private long arrivedAt = Long.MIN_VALUE;
        private Move last;

        /** World ticks before a search that found no way to a block, or ended where it is, is tried again. */
        private static final int RETRY = 10;
        /**
         * How near a point, blocks, a mob asked again for the block whose path it came to the end of goes straight to
         * it rather than searching again: as modern's does by a path of a node or two, where ours ended half a block
         * short.
         */
        private static final double STRAIGHT_ON = 4;

        Navigation(NavProfile nav, MoveControl move) {
            this.profile = nav;
            this.mover = new PathMover(nav);
            this.move = move;
        }

        void bind(Agent<? extends EntityLiving> agent) {
            this.agent = agent;
            NavProfile now = profile.active(agent.host());
            if (active != null && now != active) {
                stop();
            }
            active = now;
        }

        private boolean direct() {
            return active != null && active.isDirect();
        }

        public boolean moveTo(double x, double y, double z, double speed) {
            if (direct()) {
                move.setWantedPosition(x, y, z, speed);
                return true;
            }
            long block = Voxel.pack(Voxel.block(x), Voxel.block(y), Voxel.block(z));
            if (block == target && Float.isNaN(targetYaw) && isInProgress()) {
                mover.setSpeed(speed);
                return true;
            }
            if (dormant()) return false;
            if (block == target && Float.isNaN(targetYaw) && straightOn(x, y, z, speed)) return true;
            // Goals that call moveTo every tick, as modern's do, would otherwise search every tick for a block it has
            // no way to, each search looking through its whole budget.
            long now = agent.host().worldObj.getTotalWorldTime();
            if (block == target && Float.isNaN(targetYaw) && now < retryAt) return lastFound;
            target = block;
            targetYaw = Float.NaN;
            return searched(mover.tryMoveTo(agent, "modern/navigation", x, y, z, speed), now);
        }

        /**
         * Whether its mob's brain is dormant, out of every player's sight: it stands still then, so its navigation
         * neither searches nor follows, keeping any path for when it wakes. Goals that ask for a path every time it
         * thinks would otherwise search once a second for a mob that doesn't move.
         */
        private boolean dormant() {
            Brain<?> brain = Hosts.brainOf(agent.host());
            return brain != null && brain.detail() == Detail.DORMANT;
        }

        /**
         * At the end of the path to the block asked for again and near the point, it goes straight there: goals that
         * call moveTo every tick until near enough, as a flying fish making for the surface, would otherwise search
         * every tick for a path it is already at the end of.
         */
        private boolean straightOn(double x, double y, double z, double speed) {
            // Long bodies must follow the planned turn and arrival heading even over the last few blocks.
            if (active.turningRadius() > 0 || mover.isOwn() || arrivedAt != target || isInProgress()) return false;
            EntityLiving mob = agent.host();
            double dx = x - mob.posX, dy = y - mob.posY, dz = z - mob.posZ;
            if (dx * dx + dy * dy + dz * dz > STRAIGHT_ON * STRAIGHT_ON) return false;
            move.setWantedPosition(x, y, z, speed);
            return true;
        }

        /** Notes a search's answer; one that found no way, or ended where it is, isn't repeated for a moment. */
        private boolean searched(boolean found, long now) {
            lastFound = found;
            retryAt = !found || mover.noPath() ? now + RETRY : Long.MIN_VALUE;
            return found;
        }

        /**
         * Moves to a point and arrives facing a way (Minecraft yaw), for a long body lining up on something; only
         * profiles that {@link NavProfile#turning turn} plan the heading. Like {@link #moveTo(double, double, double,
         * double)} it keeps the path while the block and heading stay the same.
         */
        public boolean moveTo(double x, double y, double z, double speed, float yaw) {
            if (direct()) {
                move.setWantedPosition(x, y, z, speed);
                return true;
            }
            long block = Voxel.pack(Voxel.block(x), Voxel.block(y), Voxel.block(z));
            boolean same = block == target && Math.abs(MathHelper.wrapAngleTo180_float(yaw - targetYaw)) < 10;
            if (same && isInProgress()) {
                mover.setSpeed(speed);
                return true;
            }
            if (dormant()) return false;
            if (same && straightOn(x, y, z, speed)) return true;
            long now = agent.host().worldObj.getTotalWorldTime();
            if (same && now < retryAt) return lastFound;
            target = block;
            targetYaw = yaw;
            return searched(mover.tryMoveTo(agent, "modern/navigation", x, y, z, speed, yaw), now);
        }

        public boolean moveTo(Entity target, double speed) {
            return moveTo(target.posX, target.boundingBox.minY, target.posZ, speed);
        }

        /** The navigation profile it searches with, for picking spots it can get to. */
        public NavProfile profile() {
            return profile;
        }

        public void setSpeedModifier(double speed) {
            mover.setSpeed(speed);
        }

        /** {@code isDone()}: no path, or at its end. */
        public boolean isDone() {
            return direct() || mover.noPath();
        }

        /**
         * Whether its last {@code moveTo} found no path at all. A search runs in slices, with {@code moveTo}
         * true while it lasts, so this is how its goals learn it found none, a tick or more later.
         */
        public boolean failed() {
            return !direct() && mover.failed();
        }

        public boolean isInProgress() {
            return !isDone();
        }

        public void stop() {
            mover.clear();
            target = Long.MIN_VALUE;
            retryAt = Long.MIN_VALUE;
            arrivedAt = Long.MIN_VALUE;
            last = null;
        }

        public Path getPath() {
            return mover.path();
        }

        /** {@code createPath}: the path there, or null, without following it. */
        public Path createPath(double x, double y, double z) {
            if (probe == null) {
                probe = new PathMover(profile);
            }
            Path path = probe.pathNow(agent, "modern/createPath", x, y, z);
            probe.clear();
            return path;
        }

        public Path createPath(Entity target) {
            return createPath(target.posX, target.boundingBox.minY, target.posZ);
        }

        /**
         * This tick's move along the path. On the tick the path ends the last move is {@link Move#arriving()
         * arriving}, so a flight controller brakes there as modern's does at the last node.
         */
        Move tick() {
            if (dormant()) return null;
            if (!isInProgress()) {
                if (last != null) arrivedAt = target;
                Move arrived = last == null ? null : last.arriving();
                last = null;
                return arrived;
            }
            Move move = mover.update(agent, "modern/navigation");
            // A point of its path is one the planner found it fits at, which a motor that keeps its own depth may take;
            // a heading its path asks it to face first is one it has to get to, not one to hold where it can't turn.
            if (move != null) {
                move = move.planned();
            }
            if (move == null && mover.noPath()) {
                if (mover.failed()) searched(false, agent.host().worldObj.getTotalWorldTime());
                else if (last != null) arrivedAt = target;
                move = last == null ? null : last.arriving();
                last = null;
                return move;
            }
            last = move != null && move.isTowardPoint() ? move : null;
            return move;
        }
    }

    /**
     * {@code MoveControl}: a wanted position, or a strafe. A wanted position holds until the body gets there, a new
     * one replaces it or {@link #stop()}, as Alex's Mobs' flight controller keeps it, though a body on the ground or
     * in water gives up after 20 ticks there, as one that can't get there would push on for good. Vanilla's holds for
     * one tick, which goals that set it every tick don't notice. On the tick the body gets there the request is
     * {@link Move#arriving() arriving}, so a flight controller can brake.
     */
    public static final class MoveControl {

        private static final int HOLD = 20;
        /** How near a walker on the ground comes to a wanted position, near enough not to circle it. */
        private static final double GROUND_ARRIVAL = 0.1;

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
        private Move face;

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

        /**
         * Not in modern versions: turns the body this tick toward a heading and pitch without moving it, for big
         * bodies that line up before they act, where modern goals set the body's rotation themselves. The motor
         * turns it at its own rate.
         */
        public void face(float yaw, float pitch) {
            this.face = Move.heading(yaw, pitch, 0f);
            this.wanted = false;
            this.strafing = false;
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

        Move take(EntityLiving mob, double arrival) {
            if (launch != null) {
                Move taken = launch;
                launch = null;
                return taken;
            }
            if (face != null) {
                Move taken = face;
                face = null;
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
            // Alex's Mobs' flight controller arrives within the body's box size, the mean of its sides; modern's ground
            // move control drives a walker on until it is all but on the point.
            double size = !Double.isNaN(arrival) ? arrival
                : mob.onGround && !mob.isInWater() ? GROUND_ARRIVAL : Math.max(0.5, (2 * mob.width + mob.height) / 3.0);
            if ((mob.onGround || mob.isInWater()) && ++age > HOLD) {
                wanted = false;
                return null;
            }
            if (dx * dx + dy * dy + dz * dz < size * size) {
                wanted = false;
                return Move.toward(x, y, z, (float) speed)
                    .arriving();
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

        /**
         * At the mob's own head rates, its walk profile's, as modern's {@code getHeadRotSpeed} and
         * {@code getMaxHeadXRot}.
         */
        public void setLookAt(double x, double y, double z) {
            wish = Look.at(x, y, z);
            cooldown = HOLD;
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
        private boolean stroke;

        public void jump() {
            jump = true;
        }

        public void swim() {
            stroke = true;
        }

        Move apply(Move move, float yaw) {
            if (!jump && !stroke) return move;
            Move base = move != null ? move : Move.face(yaw);
            Move result = jump ? base.jumping() : base.floating();
            jump = stroke = false;
            return result;
        }
    }

    /**
     * Turns this tick's wishes into requests; the navigation's path wins over a wanted position. A mob held
     * {@code still} drops its path and its move and jump wishes.
     */
    void flush(ModernGoals.ControlsTask<?> task, Agent<? extends EntityLiving> agent, boolean still, double arrival) {
        navigation.bind(agent);
        EntityLiving mob = agent.host();
        if (still) {
            navigation.stop();
        }
        Move move = navigation.tick();
        Move wanted = this.move.take(mob, arrival);
        if (move == null || wanted != null && wanted.isLaunch()) {
            move = wanted;
        }
        move = jump.apply(move, mob.rotationYaw);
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
