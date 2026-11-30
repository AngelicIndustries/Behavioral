package industries.angelic.behavioral.entity;

import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.motion.Move;

/**
 * A walker's motor and a steering motor in one body, switched by its state: {@link #amphibious} swims under water
 * and walks on land, like a crocodile or a platypus; {@link #flying} flies while the mob says it does and walks
 * otherwise, like Alex's Mobs' birds. Give an amphibious body an amphibious navigation profile
 * ({@code Either.of(Ground.walker(), Free.swimmer())}) so its paths dive too; a walker's motor alone swims only at
 * the surface.
 */
public final class SwitchMotor<E extends EntityLiving> implements Motor {

    private final E body;
    private final Predicate<E> steering;
    private final Motor walk;
    private final Motor steer;
    private boolean steers;

    public SwitchMotor(E body, Predicate<E> steering, Motor walk, Motor steer) {
        this.body = body;
        this.steering = steering;
        this.walk = walk;
        this.steer = steer;
    }

    /** Swims while in water and off the bottom, walks otherwise. */
    public static <E extends EntityLiving> Motor.Factory<E> amphibious(SteerMotor.Profile swim) {
        return (body, behavior) -> new SwitchMotor<>(
            body,
            mob -> mob.isInWater() && !mob.onGround,
            new WalkMotor(body, behavior.walk()),
            new SteerMotor(body, swim));
    }

    /**
     * Swims as {@code swim} does while in water and off the bottom, walks otherwise, e.g. with
     * {@link AquaticMotor} for Alex's Mobs' semi-aquatic mobs that swap to its aquatic move controller in water.
     */
    public static <E extends EntityLiving> Motor.Factory<E> amphibious(Motor.Factory<E> swim) {
        return (body, behavior) -> new SwitchMotor<>(
            body,
            mob -> mob.isInWater() && !mob.onGround,
            new WalkMotor(body, behavior.walk()),
            swim.create(body, behavior));
    }

    /** Flies while {@code flying} says so, walks otherwise. The body should drop its gravity while it flies. */
    public static <E extends EntityLiving> Motor.Factory<E> flying(Predicate<E> flying, SteerMotor.Profile fly) {
        return (body, behavior) -> new SwitchMotor<>(
            body,
            flying,
            new WalkMotor(body, behavior.walk()),
            new SteerMotor(body, fly));
    }

    /**
     * Flies as {@link FlightMotor} flies while {@code flying} says so, walks otherwise, as Alex's Mobs' birds swap
     * their move controls when they take off and land. The body should move by {@link FlightMotor#travel} while it
     * flies.
     */
    public static <E extends EntityLiving> Motor.Factory<E> flying(Predicate<E> flying, FlightMotor.Profile fly) {
        return (body, behavior) -> new SwitchMotor<>(
            body,
            flying,
            new WalkMotor(body, behavior.walk()),
            new FlightMotor(body, fly));
    }

    /**
     * Moves by {@code steer} while {@code steering} says so and walks otherwise, e.g. with {@link DolphinMotor} for
     * Alex's Mobs' bone serpent, which swims or leaps unless it is on land.
     */
    public static <E extends EntityLiving> Motor.Factory<E> steering(Predicate<E> steering, Motor.Factory<E> steer) {
        return (body, behavior) -> new SwitchMotor<>(
            body,
            steering,
            new WalkMotor(body, behavior.walk()),
            steer.create(body, behavior));
    }

    @Override
    public void commit(Move move) {
        boolean now = steering.test(body);
        if (now != steers) {
            (steers ? steer : walk).rest();
            steers = now;
        }
        (steers ? steer : walk).commit(move);
    }

    @Override
    public void rest() {
        walk.rest();
        steer.rest();
    }

    /** Whether it steers this tick rather than walks. */
    public boolean isSteering() {
        return steers;
    }
}
