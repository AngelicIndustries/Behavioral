package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;

import industries.angelic.behavioral.core.steer.Chain;

/**
 * A long body's tail that follows its path: joints trailing a point behind the body, each bending at most so far from
 * the one ahead and the first from the body, steering round blocks as they go rather than swinging through them, and
 * easing straight again behind a body that holds still. Cheap: a few box checks a joint a tick, no model. Any size,
 * from where it starts, the joints' spacing and their thickness.
 *
 * <p>
 * Update it every tick on both sides from the mob's {@code onUpdate}, after it has moved; draw the tail by
 * {@link #bends}; give its boxes to the body's {@link BodyShape} with {@link #parts}. The tail keeps itself out of
 * blocks,
 * so it never holds the body back: a body with a tail turns and moves as far as its rigid front allows.
 */
public final class Tail {

    private final double behind;
    private final double height;
    /** The longest of its segments, blocks: a jump further than twice that lays the tail out anew. */
    private final double longest;
    private final double[] radius;
    /** How far each segment hangs below its joints' line, blocks, as a model's tail droops. */
    private final double[] drop;
    private final Chain chain;
    private final float[] bend;
    private final float[] prevBend;
    /** Its joints last tick, for drawing between ticks. */
    private final double[] prevX, prevY, prevZ;
    private boolean placed;
    private final List<AxisAlignedBB> hits = new ArrayList<>();

    /**
     * @param behind  how far behind the body's position, along its heading, the tail starts, blocks
     * @param height  how high above the body's feet the tail runs, blocks
     * @param spacing the distance between its joints, blocks
     * @param radius  each segment's half thickness, blocks, one per segment
     * @param maxBend the most each joint bends, the first from the body too, degrees
     */
    public Tail(double behind, double height, double spacing, double[] radius, double maxBend) {
        this(behind, height, uniform(radius.length, spacing), radius, maxBend);
    }

    /**
     * A tail whose segments each have a length of their own, as the bones of a model that tapers.
     *
     * @param lengths each segment's length, from the joint ahead of it, blocks, one per segment as {@code radius}
     */
    public Tail(double behind, double height, double[] lengths, double[] radius, double maxBend) {
        if (lengths.length != radius.length) {
            throw new IllegalArgumentException("A length and a radius for each segment");
        }
        this.behind = behind;
        this.height = height;
        double longest = 0;
        for (double length : lengths) longest = Math.max(longest, length);
        this.longest = longest;
        this.radius = radius.clone();
        this.drop = new double[radius.length];
        this.chain = new Chain(lengths, maxBend).straightening(STRAIGHTEN);
        this.prevX = new double[radius.length + 1];
        this.prevY = new double[radius.length + 1];
        this.prevZ = new double[radius.length + 1];
        this.roomAt = new double[radius.length * 4];
        this.bend = new float[radius.length * 2];
        this.prevBend = new float[radius.length * 2];
    }

    /**
     * How far each segment eases toward straight behind the one ahead a tick, unless told otherwise: a tail left bent,
     * as by a dive, lies nearly straight behind its body again ten seconds after it holds still, most of the way in
     * five.
     */
    public static final double STRAIGHTEN = .05;

    /** How far each segment eases toward straight a tick, 0 to 1, {@link #STRAIGHTEN} by default; returns this tail. */
    public Tail straightens(double perTick) {
        chain.straightening(perTick);
        return this;
    }

    private static double[] uniform(int segments, double spacing) {
        double[] lengths = new double[segments];
        java.util.Arrays.fill(lengths, spacing);
        return lengths;
    }

    /** How far each segment hangs below the line through its joints, blocks, one per segment; returns this tail. */
    public Tail drop(double... drops) {
        if (drops.length != drop.length) {
            throw new IllegalArgumentException("A drop for each segment");
        }
        System.arraycopy(drops, 0, drop, 0, drop.length);
        return this;
    }

    public int segments() {
        return radius.length;
    }

    /** Follows the body to where it is now, its root where its offsets put it. */
    public void update(EntityLivingBase body) {
        double yaw = Math.toRadians(body.rotationYaw), pitch = Math.toRadians(body.rotationPitch);
        update(
            body,
            body.posX + Math.sin(yaw) * Math.cos(pitch) * behind,
            body.posY + height + Math.sin(pitch) * behind,
            body.posZ - Math.cos(yaw) * Math.cos(pitch) * behind);
    }

    /**
     * Follows the body to where it is now, from the joints the mob's model has its tail at now, root first: its root
     * there, and each segment easing toward the way the model has it rather than straight. The tail then lies as the
     * model does at rest and beats as its animation does, eased, while it still trails the body's path round turns.
     */
    public void update(EntityLivingBase body, double[][] joints) {
        if (joints.length != radius.length + 1) {
            throw new IllegalArgumentException("A root and a joint for each segment");
        }
        double[] rx = new double[radius.length], ry = new double[radius.length], rz = new double[radius.length];
        for (int i = 0; i < radius.length; i++) {
            double dx = joints[i + 1][0] - joints[i][0], dy = joints[i + 1][1] - joints[i][1],
                dz = joints[i + 1][2] - joints[i][2], l = Math.max(1e-9, Math.sqrt(dx * dx + dy * dy + dz * dz));
            rx[i] = dx / l;
            ry[i] = dy / l;
            rz[i] = dz / l;
        }
        chain.restingAlong(rx, ry, rz);
        try {
            update(body, joints[0][0], joints[0][1], joints[0][2]);
        } finally {
            chain.restingAlong(null, null, null);
        }
    }

    /**
     * Follows the body to where it is now, its root at a point the mob gives: where its model's tail starts, which its
     * animation moves.
     */
    public void update(EntityLivingBase body, double ax, double ay, double az) {
        for (int i = 0; i <= radius.length; i++) {
            prevX[i] = chain.x(i);
            prevY[i] = chain.y(i);
            prevZ[i] = chain.z(i);
        }
        double jump = (ax - chain.x(0)) * (ax - chain.x(0)) + (ay - chain.y(0)) * (ay - chain.y(0))
            + (az - chain.z(0)) * (az - chain.z(0));
        boolean reset = !placed || jump > 4 * longest * longest;
        if (reset) chain.reset(ax, ay, az, body.rotationYaw);
        // A body implementing Chain.Room can also restrict the tail to its medium, e.g. below the surface.
        Chain.Room bounds = body instanceof Chain.Room ? (Chain.Room) body : null;
        // A straight tail can start on the far side of a wall. Steer it before drawing the first pose too.
        java.util.Arrays.fill(roomAt, Double.NaN);
        chain.follow(ax, ay, az, body.rotationYaw, body.rotationPitch, (i, x0, y0, z0, x1, y1, z1) -> {
            if (bounds != null && !bounds.clear(i, x0, y0, z0, x1, y1, z1)) return false;
            double d = drop[i - 1], mx = (x0 + x1) / 2, my = (y0 + y1) / 2, mz = (z0 + z1) / 2;
            double r = room(body, i, x0, y0 - d, z0);
            return clear(body, x0, y0 - d, z0, mx, my - d, mz, r) && clear(body, mx, my - d, mz, x1, y1 - d, z1, r);
        });
        if (reset) {
            for (int i = 0; i <= radius.length; i++) {
                prevX[i] = chain.x(i);
                prevY[i] = chain.y(i);
                prevZ[i] = chain.z(i);
            }
        }
        placed = true;
        System.arraycopy(bend, 0, prevBend, 0, bend.length);
        // Each segment's turn in the frame of the one ahead of it, the first in the body's: a yaw about that frame's
        // up, then a pitch, as a model's bone turns from its parent. Right as world angles' differences only while
        // level.
        double by = Math.toRadians(body.rotationYaw), bp = Math.toRadians(body.rotationPitch);
        double fx = -Math.sin(by) * Math.cos(bp), fy = -Math.sin(bp), fz = Math.cos(by) * Math.cos(bp);
        for (int i = 1; i <= radius.length; i++) {
            double dx = chain.x(i - 1) - chain.x(i), dy = chain.y(i - 1) - chain.y(i), dz = chain.z(i - 1) - chain.z(i);
            double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dl < 1e-9) {
                bend[2 * i - 2] = bend[2 * i - 1] = 0;
                continue;
            }
            dx /= dl;
            dy /= dl;
            dz /= dl;
            // Right is forward crossed with up; for a frame facing straight up or down, any level right.
            double rx = -fz, rz = fx, rl = Math.sqrt(rx * rx + rz * rz);
            if (rl < 1e-6) {
                rx = 1;
                rz = 0;
                rl = 1;
            }
            rx /= rl;
            rz /= rl;
            double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
            double alongRight = dx * rx + dz * rz, alongUp = dx * ux + dy * uy + dz * uz,
                alongForward = dx * fx + dy * fy + dz * fz;
            bend[2 * i - 2] = (float) Math.toDegrees(Math.atan2(alongRight, alongForward));
            bend[2 * i - 1] = (float) -Math
                .toDegrees(Math.atan2(alongUp, Math.sqrt(alongRight * alongRight + alongForward * alongForward)));
            fx = dx;
            fy = dy;
            fz = dz;
        }
        if (reset) System.arraycopy(bend, 0, prevBend, 0, bend.length);
    }

    /**
     * How thick a segment is taken to be where it starts: its radius, or less where the joint it starts at is nearer a
     * block than that, as a body turned with its back to a wall puts its tail's root. Nothing would be clear from
     * there at its full thickness, and it would lie the way it was pulled, through the wall; taken thinner it lies
     * along the wall.
     */
    private double room(EntityLivingBase body, int segment, double x, double y, double z) {
        int k = (segment - 1) * 4;
        if (roomAt[k] == x && roomAt[k + 1] == y && roomAt[k + 2] == z) return roomAt[k + 3];
        double r = radius[segment - 1];
        // If even the start overlaps a wall every candidate fails, including the ones parallel to the wall.
        if (!clear(body, x, y, z, x, y, z, r)) {
            double lo = 0, hi = r;
            for (int step = 0; step < 8; step++) {
                double mid = (lo + hi) / 2;
                if (clear(body, x, y, z, x, y, z, mid)) lo = mid;
                else hi = mid;
            }
            r = lo;
        }
        roomAt[k] = x;
        roomAt[k + 1] = y;
        roomAt[k + 2] = z;
        roomAt[k + 3] = r;
        return r;
    }

    /** Each segment's start as last asked about and its thickness there: x, y, z, radius. */
    private final double[] roomAt;

    /** Whether the box round a stretch of a segment, as {@link #parts} gives it, is clear of blocks. */
    private boolean clear(EntityLivingBase body, double ax, double ay, double az, double bx, double by, double bz,
        double r) {
        hits.clear();
        return !BlockBoxes.collect(
            body.worldObj,
            AxisAlignedBB.getBoundingBox(
                Math.min(ax, bx) - r,
                Math.min(ay, by) - r,
                Math.min(az, bz) - r,
                Math.max(ax, bx) + r,
                Math.max(ay, by) + r,
                Math.max(az, bz) + r),
            hits,
            true);
    }

    /**
     * Each segment's yaw and pitch from the one ahead of it, the first from the body, degrees, interpolated between
     * ticks: yaw then pitch, segment after segment.
     */
    public float[] bends(float partial) {
        float[] out = new float[bend.length];
        for (int i = 0; i < out.length; i++) out[i] = prevBend[i] + (bend[i] - prevBend[i]) * partial;
        return out;
    }

    /** Joint {@code joint}'s position between last tick and this, for drawing; joint 0 is the root. */
    public double x(int joint, float partial) {
        return prevX[joint] + (chain.x(joint) - prevX[joint]) * partial;
    }

    public double y(int joint, float partial) {
        return prevY[joint] + (chain.y(joint) - prevY[joint]) * partial;
    }

    public double z(int joint, float partial) {
        return prevZ[joint] + (chain.z(joint) - prevZ[joint]) * partial;
    }

    public double x(int joint) {
        return chain.x(joint);
    }

    public double y(int joint) {
        return chain.y(joint);
    }

    public double z(int joint) {
        return chain.z(joint);
    }

    /**
     * Adds each segment's boxes, two a segment, where it lies now, relative to the pose: the tail stays where its path
     * put it however the body is posed. {@code heights} gives each segment's height range above the pose, as an
     * animated beat sweeps it, or null for its own thickness about its joints.
     */
    public void parts(BodyPose pose, double[][] heights, BodyShape.Parts out) {
        for (int i = 0; i < radius.length; i++) {
            double r = radius[i];
            for (int k = 0; k < 2; k++) {
                double ax = chain.x(i) + (chain.x(i + 1) - chain.x(i)) * k / 2,
                    ay = chain.y(i) + (chain.y(i + 1) - chain.y(i)) * k / 2,
                    az = chain.z(i) + (chain.z(i + 1) - chain.z(i)) * k / 2,
                    bx = chain.x(i) + (chain.x(i + 1) - chain.x(i)) * (k + 1) / 2,
                    by = chain.y(i) + (chain.y(i + 1) - chain.y(i)) * (k + 1) / 2,
                    bz = chain.z(i) + (chain.z(i + 1) - chain.z(i)) * (k + 1) / 2;
                double[] h = heights == null ? null : heights[i];
                out.add(
                    Math.min(ax, bx) - r - pose.x,
                    h == null ? Math.min(ay, by) - r - drop[i] - pose.y : h[0],
                    Math.min(az, bz) - r - pose.z,
                    Math.max(ax, bx) + r - pose.x,
                    h == null ? Math.max(ay, by) + r - drop[i] - pose.y : h[1],
                    Math.max(az, bz) + r - pose.z);
            }
        }
    }
}
