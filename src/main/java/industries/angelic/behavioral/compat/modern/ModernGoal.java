package industries.angelic.behavioral.compat.modern;

import java.util.EnumSet;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * A goal written the modern way ({@code canUse}, {@code canContinueToUse}, {@code start}, {@code stop},
 * {@code tick}), for porting modern mobs' goals with few edits: {@code mob.getNavigation()} becomes
 * {@link #navigation()}, {@code mob.getMoveControl()} {@link #moveControl()}, {@code mob.getLookControl()}
 * {@link #lookControl()}, {@code mob.getJumpControl()} {@link #jumpControl()}. Register with
 * {@code ModernGoals.goalSelector().add(...)}; the flags come from {@link #setFlags} in the constructor, as in
 * modern code.
 */
public abstract class ModernGoal<E extends EntityLiving> extends Goal<E> {

    protected E mob;
    private Controls controls;
    private final NavProfile nav;
    private EnumSet<Flag> flags = EnumSet.noneOf(Flag.class);
    private Predicate<? super E> startGate;
    private Predicate<? super E> runGate;

    protected ModernGoal(String path, NavProfile nav) {
        super(path);
        this.nav = nav;
    }

    /**
     * Starts only while the condition holds, as a modern mob's anonymous subclass does with
     * {@code canUse() { return condition && super.canUse(); }}.
     */
    public final ModernGoal<E> onlyWhen(Predicate<? super E> condition) {
        this.startGate = condition;
        return this;
    }

    /** Starts and keeps running only while the condition holds, for subclasses that gate both checks. */
    public final ModernGoal<E> onlyWhile(Predicate<? super E> condition) {
        this.startGate = condition;
        this.runGate = condition;
        return this;
    }

    protected final void setFlags(EnumSet<Flag> flags) {
        this.flags = EnumSet.copyOf(flags);
    }

    public final EnumSet<Flag> getFlags() {
        return EnumSet.copyOf(flags);
    }

    @Override
    public final int flags() {
        return Flag.bits(flags);
    }

    public abstract boolean canUse();

    public boolean canContinueToUse() {
        return canUse();
    }

    public boolean isInterruptable() {
        return true;
    }

    public void start() {}

    public void stop() {}

    public void tick() {}

    protected final Controls.Navigation navigation() {
        return controls.navigation();
    }

    protected final Controls.MoveControl moveControl() {
        return controls.move();
    }

    protected final Controls.LookControl lookControl() {
        return controls.look();
    }

    protected final Controls.JumpControl jumpControl() {
        return controls.jump();
    }

    /** All of the mob's controls, for hooks that move it their own way. */
    protected final Controls controls() {
        return controls;
    }

    /**
     * {@code requiresUpdateEveryTick()}: modern goals are checked and ticked every other tick, but for goals that
     * need every tick, such as melee attacks and floating.
     */
    public boolean requiresUpdateEveryTick() {
        return false;
    }

    @Override
    public final boolean ticksBetweenChecks() {
        return requiresUpdateEveryTick();
    }

    /** {@code adjustedTickDelay}: a delay in ticks, counted in this goal's own ticks. */
    protected int adjustedTickDelay(int ticks) {
        return requiresUpdateEveryTick() ? ticks : reducedTickDelay(ticks);
    }

    /** {@code reducedTickDelay}: a delay in ticks, counted in every-other-tick checks. */
    protected static int reducedTickDelay(int ticks) {
        return (ticks + 1) / 2;
    }

    /** The navigation profile the goal was made with, e.g. for {@link RandomPos}. */
    protected final NavProfile navProfile() {
        return nav;
    }

    protected final Random random() {
        return mob.getRNG();
    }

    private void bind(Agent<E> agent) {
        if (mob == null) {
            mob = agent.host();
        }
        // Fetched each time: a brain reset, as reading the mob's NBT again does, drops its controls, and a goal
        // holding on to the old ones would steer nothing.
        controls = Controls.of(agent, nav);
        controls.bind(agent);
    }

    @Override
    public final boolean canStart(Agent<E> agent) {
        bind(agent);
        return (startGate == null || startGate.test(mob)) && canUse();
    }

    @Override
    public final boolean canContinue(Agent<E> agent) {
        bind(agent);
        return (runGate == null || runGate.test(mob)) && canContinueToUse();
    }

    @Override
    public final boolean isInterruptible() {
        return isInterruptable();
    }

    @Override
    protected final void onStart(Agent<E> agent) {
        bind(agent);
        start();
    }

    @Override
    protected final void update(Agent<E> agent) {
        bind(agent);
        tick();
    }

    @Override
    protected final void onHalt(Agent<E> agent) {
        bind(agent);
        stop();
    }
}
