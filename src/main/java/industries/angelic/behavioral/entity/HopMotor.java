package industries.angelic.behavioral.entity;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;

/**
 * A body that gets about by hops. On the ground it stands between hops, turning toward where it is going, and takes
 * off that way when it may. {@link #of} hops the way slimes do and Alex's Mobs' slime-like move controls (the
 * mimicube's): once {@code delay} ticks have passed, steering in the air as walkers do. {@link #bounding} hops the way
 * rabbits and kangaroos do: whenever it may and faces where it is going, holding its heading in the air, and swimming
 * as walkers do. It never hops standing still.
 */
public final class HopMotor<E extends EntityLiving> implements Motor {

    private final E body;
    private final WalkMotor walk;
    private final ToIntFunction<E> delay;
    private final Consumer<E> onHop;
    private final Predicate<E> mayHop;
    private final float alignWithin;
    private int wait;

    private HopMotor(E body, WalkMotor walk, ToIntFunction<E> delay, Consumer<E> onHop, Predicate<E> mayHop,
        float alignWithin) {
        this.body = body;
        this.walk = walk;
        this.delay = delay;
        this.onHop = onHop;
        this.mayHop = mayHop;
        this.alignWithin = alignWithin;
    }

    /**
     * @param delay the ticks until the next hop, asked after each hop
     * @param onHop called as it hops, e.g. for its sound
     */
    public static <E extends EntityLiving> Motor.Factory<E> of(ToIntFunction<E> delay, Consumer<E> onHop) {
        return (body, behavior) -> new HopMotor<>(
            body,
            new WalkMotor(body, behavior.walk()),
            delay,
            onHop,
            mob -> true,
            Float.NaN);
    }

    /**
     * @param mayHop      whether it may take off now, e.g. once it has rested from its last landing
     * @param alignWithin how far off the way it is going it may still take off, in degrees
     * @param onHop       called as it hops
     */
    public static <E extends EntityLiving> Motor.Factory<E> bounding(Predicate<E> mayHop, float alignWithin,
        Consumer<E> onHop) {
        return (body, behavior) -> new HopMotor<>(
            body,
            new WalkMotor(body, behavior.walk()),
            mob -> 0,
            onHop,
            mayHop,
            alignWithin);
    }

    private boolean bounds() {
        return !Float.isNaN(alignWithin);
    }

    @Override
    public void commit(Move move) {
        if (move == null || move.isLaunch() || move.isArriving() || !moves(move) || bounds() && body.isInWater()) {
            walk.commit(move);
            return;
        }
        if (!body.onGround) {
            // A bound keeps the heading it took off on.
            walk.commit(bounds() ? Move.heading(body.rotationYaw, move.speed()) : move);
            return;
        }
        boolean aligned = !bounds() || Math.abs(Angles.difference(body.rotationYaw, facing(move))) <= alignWithin;
        if (wait-- <= 0 && aligned && mayHop.test(body)) {
            wait = delay.applyAsInt(body);
            onHop.accept(body);
            walk.commit(move.jumping());
            return;
        }
        // Between hops it only turns.
        walk.commit(
            move.hasFacing() ? Move.face(move.facingYaw())
                : move.isTowardPoint() ? Move.toward(move.x(), move.y(), move.z(), 0f)
                    : Move.face(move.yawFrom(body.posX, body.posZ)));
    }

    /** Whether the request goes anywhere: a strafe with no inputs only turns the body. */
    private static boolean moves(Move move) {
        return move.speed() > 0 && !(move.isInputs() && move.forwardInput() == 0f && move.strafe() == 0f);
    }

    /** Where the body will face once it has turned for this request. */
    private float facing(Move move) {
        return move.hasFacing() ? move.facingYaw() : move.yawFrom(body.posX, body.posZ);
    }

    @Override
    public void rest() {
        walk.rest();
    }
}
