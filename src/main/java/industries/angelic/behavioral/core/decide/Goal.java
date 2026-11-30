package industries.angelic.behavioral.core.decide;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * A goal for a {@link GoalSelector}, shaped like vanilla's {@code EntityAIBase} and modern Minecraft's {@code Goal}:
 * {@link #canStart} is {@code shouldExecute}/{@code canUse}, {@link #canContinue} is
 * {@code continueExecuting}/{@code canContinueToUse}, {@link #onStart} is {@code startExecuting}, {@link #onTick}
 * is {@code updateTask} and {@link #onHalt} is {@code resetTask}/{@code stop}. Unlike vanilla, a goal never writes
 * the body: it requests the channels its flags claim.
 */
public abstract class Goal<H> extends Task<H> {

    protected Goal(String path) {
        super(path);
    }

    /** Whether to start now. May pick what to do, e.g. a position, for {@link #onStart} to use. */
    public abstract boolean canStart(Agent<H> agent);

    /** Whether to keep going; checked every tick while running. */
    public boolean canContinue(Agent<H> agent) {
        return true;
    }

    /**
     * The goal's own flags, for goals that declare them themselves as modern goals do, or -1 to use the flags it was
     * added with.
     */
    public int flags() {
        return -1;
    }

    /**
     * Whether the goal ticks on the ticks between its selector's checks too, under a {@link GoalSelector#modern}
     * cadence; vanilla 1.7.10 ticks every running goal every tick.
     */
    public boolean ticksBetweenChecks() {
        return true;
    }

    /** Whether a goal of higher priority may stop this one. */
    public boolean isInterruptible() {
        return true;
    }

    /** Runs the goal's work for this tick. Goals normally stay RUNNING and stop through {@link #canContinue}. */
    @Override
    protected Status onTick(Agent<H> agent) {
        update(agent);
        return Status.RUNNING;
    }

    /** {@code updateTask}: this tick's work while running. */
    protected void update(Agent<H> agent) {}
}
