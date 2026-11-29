package industries.angelic.behavioral.compat.modern;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Path;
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

    /** {@code PathNavigation}: paths found at once and followed every tick. */
    public static final class Navigation {

        private final PathMover mover;
        private Agent<? extends EntityLiving> agent;

        Navigation(NavProfile nav) {
            this.mover = new PathMover(nav);
        }

        void bind(Agent<? extends EntityLiving> agent) {
            this.agent = agent;
        }

        public boolean moveTo(double x, double y, double z, double speed) {
            return mover.tryMoveTo(agent, "modern/navigation", x, y, z, speed);
        }

        public boolean moveTo(Entity target, double speed) {
            return mover.tryMoveTo(agent, "modern/navigation", target, speed);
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
        }

        public Path getPath() {
            return mover.path();
        }

        Move tick() {
            return mover.update(agent, "modern/navigation");
        }
    }

    /** {@code MoveControl}: a wanted position, or a strafe. */
    public static final class MoveControl {

        private boolean wanted;
        private double x;
        private double y;
        private double z;
        private double speed;
        private float strafeForward;
        private float strafeRight;
        private boolean strafing;

        public void setWantedPosition(double x, double y, double z, double speed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.speed = speed;
            this.wanted = true;
            this.strafing = false;
        }

        /** {@code strafe(forward, right)}: walk relative to where the mob faces. */
        public void strafe(float forward, float right) {
            this.strafeForward = forward;
            this.strafeRight = right;
            this.strafing = true;
            this.wanted = false;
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
            if (strafing) {
                strafing = false;
                float yaw = mob.rotationYaw;
                return Move.heading(yaw, Math.max(0f, strafeForward))
                    .strafing(-strafeRight)
                    .facing(yaw);
            }
            if (!wanted) {
                return null;
            }
            wanted = false;
            return Move.toward(x, y, z, (float) speed);
        }
    }

    /** {@code LookControl}: where to look this tick, with modern's turn limits. */
    public static final class LookControl {

        private Look wish;

        public void setLookAt(double x, double y, double z, float yawMax, float pitchMax) {
            wish = Look.at(x, y, z)
                .withRates(yawMax, pitchMax);
        }

        public void setLookAt(double x, double y, double z) {
            setLookAt(x, y, z, 10f, 40f);
        }

        public void setLookAt(Entity entity, float yawMax, float pitchMax) {
            setLookAt(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ, yawMax, pitchMax);
        }

        Look take() {
            Look taken = wish;
            wish = null;
            return taken;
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

    /** Turns this tick's wishes into requests; the navigation's path wins over a wanted position. */
    void flush(ModernGoals.ControlsTask<?> task, Agent<? extends EntityLiving> agent) {
        navigation.bind(agent);
        EntityLiving mob = agent.host();
        Move move = navigation.isInProgress() ? navigation.tick() : null;
        Move wanted = this.move.take(mob);
        if (move == null) {
            move = wanted;
        }
        if (jump.take()) {
            move = (move != null ? move : Move.face(mob.rotationYaw)).jumping();
        }
        if (move != null) {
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
