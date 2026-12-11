package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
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

    /** How far a pose has its parts in blocks: which parts, one bit each in the shape's order, and how deep. */
    public static final class Fit {

        /** Past 64 parts, none count. */
        public final long parts;
        /** The volume of block the parts fill, cubic blocks. */
        public final double overlap;

        Fit(long parts, double overlap) {
            this.parts = parts;
            this.overlap = overlap;
        }

        public int count() {
            return Long.bitCount(parts);
        }
    }

    /** How far its parts would be in blocks posed so. */
    public Fit measure(E body, BodyPose pose) {
        if (body.noClip) {
            return new Fit(0L, 0.0);
        }
        long[] mask = new long[1];
        double[] overlap = new double[1];
        int[] index = new int[1];
        List<AxisAlignedBB> blocks = new ArrayList<>();
        // A part's boxes, gathered till the next part: its whole outline is looked up once, and its boxes are checked
        // against the blocks in that.
        List<AxisAlignedBB> boxes = new ArrayList<>();
        int[] current = { -1 };
        Runnable flush = () -> {
            if (boxes.isEmpty()) {
                return;
            }
            AxisAlignedBB outline = boxes.get(0);
            for (int k = 1; k < boxes.size(); k++) {
                AxisAlignedBB b = boxes.get(k);
                outline = AxisAlignedBB.getBoundingBox(
                    Math.min(outline.minX, b.minX),
                    Math.min(outline.minY, b.minY),
                    Math.min(outline.minZ, b.minZ),
                    Math.max(outline.maxX, b.maxX),
                    Math.max(outline.maxY, b.maxY),
                    Math.max(outline.maxZ, b.maxZ));
            }
            blocks.clear();
            if (BlockBoxes.collect(body.worldObj, outline, blocks, false)) {
                boolean in = false;
                for (AxisAlignedBB part : boxes) for (AxisAlignedBB b : blocks) {
                    double volume = Math.max(0, Math.min(part.maxX, b.maxX) - Math.max(part.minX, b.minX))
                        * Math.max(0, Math.min(part.maxY, b.maxY) - Math.max(part.minY, b.minY))
                        * Math.max(0, Math.min(part.maxZ, b.maxZ) - Math.max(part.minZ, b.minZ));
                    if (volume > 0 || boxes.size() == 1) {
                        in = true;
                        overlap[0] += volume;
                    }
                }
                if (in && current[0] < 64) {
                    mask[0] |= 1L << current[0];
                }
            }
            boxes.clear();
        };
        shape.parts(body, pose, new BodyShape.Parts() {

            @Override
            public void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
                flush.run();
                current[0] = index[0]++;
                box(minX, minY, minZ, maxX, maxY, maxZ);
            }

            @Override
            public void also(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
                if (current[0] < 0) {
                    current[0] = index[0]++;
                }
                box(minX, minY, minZ, maxX, maxY, maxZ);
            }

            private void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
                boxes.add(
                    AxisAlignedBB.getBoundingBox(
                        pose.x + minX + SKIN,
                        pose.y + minY + SKIN,
                        pose.z + minZ + SKIN,
                        pose.x + maxX - SKIN,
                        pose.y + maxY - SKIN,
                        pose.z + maxZ - SKIN));
            }

            @Override
            public void none() {
                flush.run();
                current[0] = index[0]++;
            }
        });
        flush.run();
        return new Fit(mask[0], overlap[0]);
    }

    /**
     * The pose turned and pitched about its pivot: its position moved so the pivot stays put. See
     * {@link BodyShape#pivot}.
     */
    public BodyPose turned(E body, BodyPose from, float yaw, float pitch) {
        double pivot = shape.pivot(body);
        BodyPose to = from.withYaw(yaw)
            .withPitch(pitch);
        if (pivot == 0) {
            return to;
        }
        double[] a = ahead(from.yaw, from.pitch), b = ahead(yaw, pitch);
        return to.moved((b[0] - a[0]) * pivot, (b[1] - a[1]) * pivot, (b[2] - a[2]) * pivot);
    }

    /** The way a yaw and pitch face, a unit vector. */
    private static double[] ahead(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new double[] { -Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p) };
    }

    /** Which of its parts would be in blocks posed so, one bit each in the shape's order. */
    public long blocked(E body, BodyPose pose) {
        return measure(body, pose).parts;
    }

    /**
     * Whether posing it so keeps its parts as clear as {@code before} has them: no part in blocks that isn't already,
     * and those that are no deeper, as a body's own box can't be pushed into a block.
     */
    public boolean fits(E body, BodyPose pose, Fit before) {
        Fit after = measure(body, pose);
        return (after.parts & ~before.parts) == 0L && after.overlap <= before.overlap + 1e-9;
    }

    /** Whether it would have no part in blocks posed so. */
    public boolean fitsAt(E body, BodyPose pose) {
        return measure(body, pose).count() == 0;
    }

    /**
     * Whether it can go straight to a point: turn where it is to face it, either way round, then go there facing it at
     * {@code pitch}, with no part going into blocks, checked every {@code step} blocks and {@code turnStep} degrees.
     * Parts in blocks where it is now may stay so for its first {@code step} blocks, as it leaves them.
     */
    public boolean straightClear(E body, double x, double y, double z, float pitch, double step, float turnStep) {
        BodyPose now = pose(body);
        Fit before = measure(body, now);
        float heading = (x - now.x) * (x - now.x) + (z - now.z) * (z - now.z) < 1e-6 ? now.yaw
            : Angles.yawToward(x - now.x, z - now.z);
        BodyPose facing = turned(body, now, heading, pitch);
        if (!turnable(body, now, facing, before, turnStep)) {
            return false;
        }
        double dx = x - facing.x, dy = y - facing.y, dz = z - facing.z,
            distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        for (double d = step; d < distance + step; d += step) {
            double f = Math.min(1, d / Math.max(distance, 1e-6));
            BodyPose at = facing.moved(dx * f, dy * f, dz * f);
            if (d <= step ? !fits(body, at, before) : !fitsAt(body, at)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether, posed so, it could turn to face a heading and pitch, either way round, about its pivot, with no part
     * going
     * into blocks or deeper in, checked every {@code step} degrees: whether it can line up there.
     */
    public boolean turnClear(E body, BodyPose from, float yaw, float pitch, float step) {
        return turnable(
            body,
            from,
            from.withYaw(yaw)
                .withPitch(pitch),
            measure(body, from),
            step);
    }

    /** Whether it can turn from one heading and pitch to another where it stands, either way round. */
    private boolean turnable(E body, BodyPose from, BodyPose to, Fit before, float step) {
        float turn = Angles.difference(from.yaw, to.yaw);
        for (float way : new float[] { Math.signum(turn), -Math.signum(turn) }) {
            float span = way == Math.signum(turn) ? Math.abs(turn) : 360 - Math.abs(turn);
            boolean clear = true;
            for (float done = step; clear && done < span + step; done += step) {
                float f = Math.min(1, done / Math.max(span, 1e-6F));
                clear = fits(
                    body,
                    turned(body, from, from.yaw + way * Math.min(done, span), from.pitch + (to.pitch - from.pitch) * f),
                    before);
            }
            if (clear || turn == 0) {
                return true;
            }
        }
        return false;
    }

    /** Whether moving it this far as it is now would put a clear part in blocks. */
    public boolean wayBlocked(E body, double dx, double dy, double dz) {
        BodyPose now = pose(body);
        return !fits(body, now.moved(dx, dy, dz), measure(body, now));
    }

    /**
     * The lift nearest {@code wanted}, within {@code min} and {@code max} in steps of {@code step}, that has the fewest
     * parts in blocks, least deep: {@code wanted} itself while that is as clear as any.
     */
    public float clearLift(E body, float wanted, float min, float max, float step) {
        BodyPose now = pose(body);
        Fit best = measure(body, now.withLift(wanted));
        float lift = wanted;
        for (float d = step; best.count() > 0 && d <= max - min; d += step) {
            for (float at : new float[] { wanted + d, wanted - d }) {
                if (at < min || at > max) {
                    continue;
                }
                Fit fit = measure(body, now.withLift(at));
                if (fit.count() < best.count() || fit.count() == best.count() && fit.overlap < best.overlap - 1e-9) {
                    best = fit;
                    lift = at;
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
        Fit before = measure(body, now);
        double[][] tries = { { dx, dz }, { dx, 0 }, { 0, dz }, { dx / 2, dz / 2 } };
        for (double[] t : tries) {
            if ((t[0] != 0 || t[1] != 0) && fits(body, now.moved(t[0], 0, t[1]), before)) {
                return t;
            }
        }
        return new double[] { 0, 0 };
    }
}
