package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.Config;
import industries.angelic.behavioral.core.motion.Move;

/** Short autonomous trips. Test complete corridors before committing to a takeoff. */
final class FlightRoute implements BodyShape.Parts {

    private static final Move[] BLOCKED = new Move[0];
    private final World world;
    private final List<AxisAlignedBB> hits = new ArrayList<>(1);
    private AxisAlignedBB blocked;
    private double radius, height, launchX, launchZ;
    private boolean measuringLaunch;

    FlightRoute(EntityLiving body, BodyShape<EntityLiving> wings) {
        world = body.worldObj;
        radius = body.width * .5;
        height = body.height;
        launchX = launchZ = radius;
        if (Config.requireWingSpace && wings != null) {
            // Include room to turn at a waypoint, even if the mob is facing along a wall now.
            BodyPose pose = new BodyPose(body.posX, body.posY, body.posZ, 0, 0, 0, 0);
            wings.parts(body, pose, this);
            // A vertical launch needs only the current heading until we clear the wall.
            measuringLaunch = true;
            wings.parts(body, pose.withYaw(body.renderYawOffset), this);
        }
        radius += .35;
        height += .35;
    }

    @Override
    public void none() {}

    @Override
    public void add(double x0, double y0, double z0, double x1, double y1, double z1) {
        double x = Math.max(Math.abs(x0), Math.abs(x1)), z = Math.max(Math.abs(z0), Math.abs(z1));
        if (measuringLaunch) {
            launchX = Math.max(launchX, x);
            launchZ = Math.max(launchZ, z);
        } else radius = Math.max(radius, Math.hypot(x, z));
        height = Math.max(height, y1);
    }

    Move[] plan(EntityLiving body, Move end, double ceiling) {
        Move start = Move.toward(body.posX, body.posY, body.posZ, end.speed());
        double dx = end.x() - start.x(), dz = end.z() - start.z();
        double span = Math.hypot(dx, dz);
        double high = Math.max(start.y(), end.y());
        if (!(span <= 96 && Math.abs(end.y() - start.y()) <= 48 && high <= ceiling)) return BLOCKED;
        // Reject an obstructed goal immediately. The direct sweep already checks
        // the turning room at the start.
        if (!clear(end, end)) return BLOCKED;
        if (clear(start, end)) return new Move[] { end };

        // Try a short bypass on either side. Check both legs, including the turn.
        if (span > 1 && clear(start, start)) {
            double offset = (radius + Math.min(12, span * .5)) / span;
            for (int side = -1; side <= 1; side += 2) {
                Move via = Move.toward(
                    start.x() + dx * .5 - side * dz * offset,
                    high,
                    start.z() + dz * .5 + side * dx * offset,
                    end.speed());
                if (clear(start, via) && clear(via, end)) return new Move[] { via, end };
            }
        }

        // Rise on the near side, cross and descend on the far side. A roof over either
        // endpoint rules out every higher crossing. Leave room for rounding the corners.
        double top = Math.min(ceiling, high + 24);
        double from = start.y(), to = end.y();
        for (double y = high; y <= top;) {
            Move up = Move.toward(start.x(), y, start.z(), end.speed());
            Move across = Move.toward(end.x(), y, end.z(), end.speed());
            if (!clear(
                AxisAlignedBB.getBoundingBox(
                    start.x() - launchX,
                    from,
                    start.z() - launchZ,
                    start.x() + launchX,
                    y + height,
                    start.z() + launchZ))
                || !clear(
                    AxisAlignedBB.getBoundingBox(
                        end.x() - radius,
                        to,
                        end.z() - radius,
                        end.x() + radius,
                        y + height,
                        end.z() + radius)))
                break;
            from = to = y + height;
            if (clear(up, across)) return new Move[] { up, across, end };
            if (y >= top || hits.isEmpty()) break;
            double above = nextCrossing(top);
            if (!(above > y)) break;
            y = above;
        }
        return BLOCKED;
    }

    // A crossing over a wall may also have a roof. Raise the feet to the top of the
    // obstruction, including contiguous blocks above it, without jumping past a gap.
    private double nextCrossing(double top) {
        AxisAlignedBB hit = hits.get(0);
        double y = hit.maxY;
        if (y > top) return y;
        double x = (Math.max(hit.minX, blocked.minX) + Math.min(hit.maxX, blocked.maxX)) / 2;
        double z = (Math.max(hit.minZ, blocked.minZ) + Math.min(hit.maxZ, blocked.maxZ)) / 2;
        // Include a short strip ahead of the first contact. Adjacent steps
        // can then raise the same bound without rescanning both climb shafts.
        boolean alongX = blocked.maxX - blocked.minX >= blocked.maxZ - blocked.minZ;
        double endX = alongX ? Math.min(x + 4, blocked.maxX) : x;
        double endZ = alongX ? z : Math.min(z + 4, blocked.maxZ);
        AxisAlignedBB strip = AxisAlignedBB.getBoundingBox(x, y, z, endX, top + height, endZ);
        hits.clear();
        BlockBoxes.collect(world, strip, hits, false);
        for (int i = 0; i < hits.size(); i++) {
            AxisAlignedBB block = hits.get(i);
            if (block.minY < y + height) y = Math.max(y, block.maxY);
        }
        return y;
    }

    private boolean clear(Move a, Move b) {
        // Slice the swept volume along its longest horizontal axis. For each strip, check
        // only the interval during which the wings overlap it. Stepping the entire wingspan
        // forward in small increments would repeatedly scan the same blocks on large mobs.
        boolean alongX = Math.abs(b.x() - a.x()) >= Math.abs(b.z() - a.z());
        double length = alongX ? b.x() - a.x() : b.z() - a.z();
        if (length < 0) return clear(b, a);
        double start = alongX ? a.x() : a.z();
        double side = alongX ? a.z() : a.x();
        double ds = alongX ? b.z() - a.z() : b.x() - a.x();
        double dy = b.y() - a.y();
        double end = start + length + radius;
        for (double low = start - radius; low < end;) {
            double high = length == 0 || ds == 0 && dy == 0 ? end : Math.min(end, Math.floor(low) + 5);
            double begin = length == 0 ? 0 : Math.max(0, (low - radius - start) / length);
            double finish = length == 0 ? 1 : Math.min(1, (high + radius - start) / length);
            double left = side + Math.min(ds * begin, ds * finish) - radius;
            double right = side + Math.max(ds * begin, ds * finish) + radius;
            double bottom = a.y() + Math.min(dy * begin, dy * finish);
            double top = a.y() + Math.max(dy * begin, dy * finish) + height;
            if (!clear(
                AxisAlignedBB.getBoundingBox(
                    alongX ? low : left,
                    bottom,
                    alongX ? left : low,
                    alongX ? high : right,
                    top,
                    alongX ? right : high)))
                return false;
            low = high;
        }
        return true;
    }

    private boolean clear(AxisAlignedBB box) {
        hits.clear();
        if (box.minY < 0 || box.maxY > world.getHeight()
            || !world.checkChunksExist(
                MathHelper.floor_double(box.minX),
                64,
                MathHelper.floor_double(box.minZ),
                MathHelper.floor_double(box.maxX),
                64,
                MathHelper.floor_double(box.maxZ)))
            return false;
        blocked = box;
        return WingFlight.emptySky(world, box) || !BlockBoxes.collect(world, box, hits, true);
    }
}
