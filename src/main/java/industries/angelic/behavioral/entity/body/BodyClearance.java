package industries.angelic.behavioral.entity.body;

import java.util.EnumSet;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.entity.BehavioralHost;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.BrainSlot;

/**
 * Keeps a rigid body's parts out of blocks, as its own box is kept out by vanilla. With a {@link BodyShape} declared:
 * <ul>
 * <li>{@link Guard#TURNS}: its motor never turns or pitches it so a part that is clear goes into blocks; it takes half
 * the step, or none, and after a while held up turns the long way round.</li>
 * <li>{@link Guard#MOVES}: it never moves across so a clear part goes into blocks; it slides along the other axis, or
 * stops. Falling and rising are left alone, so a part over an edge never holds the body up.</li>
 * <li>{@link Guard#HEAD}: its head turns only so far as keeps its parts out of blocks and, with a block where it would
 * look, looks the nearest way past it.</li>
 * </ul>
 * Poses of the body's own, such as a lift, stay the mob's, which can ask here for the nearest clear one. Server only.
 */
public final class BodyClearance<E extends EntityLiving> {

    public enum Guard {
        TURNS,
        MOVES,
        HEAD
    }

    /** Parts only touching a block don't count as in it. */
    private static final double SKIN = 0.01;

    private final BodyShape<? super E> shape;
    private final Set<Guard> guards;

    public BodyClearance(BodyShape<? super E> shape, Set<Guard> guards) {
        this.shape = shape;
        this.guards = guards.isEmpty() ? EnumSet.allOf(Guard.class) : EnumSet.copyOf(guards);
    }

    /** The clearance of the body's brain, or null if it has none or declares no shape. */
    public static BodyClearance<?> of(Entity entity) {
        Brain<?> brain = entity instanceof BehavioralHost ? ((BehavioralHost) entity).behavioralBrain()
            : entity instanceof BrainSlot ? ((BrainSlot) entity).behavioral$brain() : null;
        return brain == null ? null
            : brain.behavior()
                .clearance();
    }

    public boolean guards(Guard guard) {
        return guards.contains(guard);
    }

    /** The body as it is now. */
    public BodyPose pose(E body) {
        return new BodyPose(
            body.posX,
            body.posY,
            body.posZ,
            body.rotationYaw,
            body.rotationPitch,
            Angles.difference(body.rotationYaw, body.rotationYawHead),
            shape.lift(body));
    }

    /** Which of its parts would be in blocks posed so, one bit each in the shape's order; past 64 parts, none. */
    public long blocked(E body, BodyPose pose) {
        if (body.noClip) {
            return 0L;
        }
        long[] mask = new long[1];
        int[] index = new int[1];
        shape.parts(body, pose, (minX, minY, minZ, maxX, maxY, maxZ) -> {
            int i = index[0]++;
            if (i < 64 && !body.worldObj
                .func_147461_a(
                    AxisAlignedBB.getBoundingBox(
                        pose.x + minX + SKIN,
                        pose.y + minY + SKIN,
                        pose.z + minZ + SKIN,
                        pose.x + maxX - SKIN,
                        pose.y + maxY - SKIN,
                        pose.z + maxZ - SKIN))
                .isEmpty()) {
                mask[0] |= 1L << i;
            }
        });
        return mask[0];
    }

    /** Whether posing it so puts no part in blocks that isn't already, with {@code before} what is. */
    public boolean fits(E body, BodyPose pose, long before) {
        return (blocked(body, pose) & ~before) == 0L;
    }

    /** Whether moving it this far as it is now would put a clear part in blocks. */
    public boolean wayBlocked(E body, double dx, double dy, double dz) {
        BodyPose now = pose(body);
        return !fits(body, now.moved(dx, dy, dz), blocked(body, now));
    }

    /**
     * The lift nearest {@code wanted}, within {@code min} and {@code max} in steps of {@code step}, that has the fewest
     * parts in blocks: {@code wanted} itself while that is as clear as any.
     */
    public float clearLift(E body, float wanted, float min, float max, float step) {
        BodyPose now = pose(body);
        int best = Long.bitCount(blocked(body, now.withLift(wanted)));
        if (best == 0) {
            return wanted;
        }
        float lift = wanted;
        for (float d = step; d <= max - min; d += step) {
            for (float at : new float[] { wanted + d, wanted - d }) {
                if (at < min || at > max) {
                    continue;
                }
                int count = Long.bitCount(blocked(body, now.withLift(at)));
                if (count < best) {
                    best = count;
                    lift = at;
                    if (count == 0) {
                        return lift;
                    }
                }
            }
        }
        return lift;
    }

    /**
     * How far it may move across this tick, given it wants {@code dx, dz}: all of it, one axis of it, half of it or
     * nothing, whichever first puts no clear part in blocks.
     */
    public double[] allowedMove(E body, double dx, double dz) {
        if (dx == 0 && dz == 0) {
            return new double[] { dx, dz };
        }
        BodyPose now = pose(body);
        long before = blocked(body, now);
        double[][] tries = { { dx, dz }, { dx, 0 }, { 0, dz }, { dx / 2, dz / 2 } };
        for (double[] t : tries) {
            if ((t[0] != 0 || t[1] != 0) && fits(body, now.moved(t[0], 0, t[1]), before)) {
                return t;
            }
        }
        return new double[] { 0, 0 };
    }
}
