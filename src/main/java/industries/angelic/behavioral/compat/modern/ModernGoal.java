package industries.angelic.behavioral.compat.modern;

import java.util.EnumSet;
import java.util.Random;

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

    protected ModernGoal(String path, NavProfile nav) {
        super(path);
        this.nav = nav;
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
            controls = Controls.of(agent, nav);
        }
        controls.bind(agent);
    }

    @Override
    public final boolean canStart(Agent<E> agent) {
        bind(agent);
        return canUse();
    }

    @Override
    public final boolean canContinue(Agent<E> agent) {
        bind(agent);
        return canContinueToUse();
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
