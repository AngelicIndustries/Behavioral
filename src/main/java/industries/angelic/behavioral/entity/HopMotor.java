package industries.angelic.behavioral.entity;

import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.motion.Move;

/**
 * A body that gets about by hops, as slimes do and Alex's Mobs' slime-like move controls (the mimicube's): on the
 * ground it stands between hops, turning toward where it is going, and once {@code delay} ticks have passed it takes
 * off that way; in the air it steers as walkers do. It never hops standing still.
 */
public final class HopMotor<E extends EntityLiving> implements Motor {

    private final E body;
    private final WalkMotor walk;
    private final ToIntFunction<E> delay;
    private final Consumer<E> onHop;
    private int wait;

    public HopMotor(E body, WalkMotor walk, ToIntFunction<E> delay, Consumer<E> onHop) {
        this.body = body;
        this.walk = walk;
        this.delay = delay;
        this.onHop = onHop;
    }

    /**
     * @param delay the ticks until the next hop, asked after each hop
     * @param onHop called as it hops, e.g. for its sound
     */
    public static <E extends EntityLiving> Motor.Factory<E> of(ToIntFunction<E> delay, Consumer<E> onHop) {
        return (body, behavior) -> new HopMotor<>(body, new WalkMotor(body, behavior.walk()), delay, onHop);
    }

    @Override
    public void commit(Move move) {
        if (move == null || move.isLaunch() || !body.onGround || move.speed() <= 0) {
            walk.commit(move);
            return;
        }
        if (wait-- <= 0) {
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

    @Override
    public void rest() {
        walk.rest();
    }
}
