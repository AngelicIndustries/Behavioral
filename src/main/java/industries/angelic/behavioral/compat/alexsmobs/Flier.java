package industries.angelic.behavioral.compat.alexsmobs;

/**
 * A mob that walks and flies, like Alex's Mobs' birds: it keeps whether it flies and for how long, and drops its
 * gravity while it does. Drive it with {@code SwitchMotor.flying(mob -> mob.isFlying(), ...)}.
 */
public interface Flier {

    boolean isFlying();

    void setFlying(boolean flying);

    /** Ticks since it last took off, 0 on the ground. */
    int getTimeFlying();
}
