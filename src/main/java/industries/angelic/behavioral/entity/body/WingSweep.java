package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/** Clip the inward component of flight while leaving the flyer free to slide along a wall or back away. */
final class WingSweep implements BodyShape.Parts {

    private static final double GAP = .1;
    private final List<AxisAlignedBB> blocks = new ArrayList<>();
    private final List<AxisAlignedBB> wings = new ArrayList<>();
    private World world;
    private BodyPose pose;
    private double dx, dy, dz;

    <E extends EntityLiving> void clip(E mob, BodyPose start, BodyShape<E> open, float previousYaw) {
        dx = mob.motionX;
        dy = mob.motionY;
        dz = mob.motionZ;
        if (dx == 0 && dy == 0 && dz == 0) return;
        world = mob.worldObj;
        pose = start;
        try {
            open.parts(mob, start, this);
            if (previousYaw != start.yaw) open.parts(mob, start.withYaw(previousYaw), this);
            // Resolve a whole axis before the next one. A rejected sideways step must
            // not make the adjacent blocks of a flat wall look like a series of corners.
            for (int i = 0; i < blocks.size() && dx != 0; i++) {
                AxisAlignedBB vertical = wings.get(i)
                    .addCoord(0, dy, 0);
                dx = limit(
                    dx,
                    blocks.get(i)
                        .calculateXOffset(vertical, extend(dx)));
            }
            for (int i = 0; i < blocks.size() && dz != 0; i++) {
                AxisAlignedBB across = wings.get(i)
                    .addCoord(dx, dy, 0);
                dz = limit(
                    dz,
                    blocks.get(i)
                        .calculateZOffset(across, extend(dz)));
            }
        } finally {
            blocks.clear();
            wings.clear();
            world = null;
            pose = null;
        }
        mob.motionX = dx;
        mob.motionY = dy;
        mob.motionZ = dz;
    }

    @Override
    public void none() {}

    @Override
    public void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        AxisAlignedBB wing = AxisAlignedBB
            .getBoundingBox(pose.x + minX, pose.y + minY, pose.z + minZ, pose.x + maxX, pose.y + maxY, pose.z + maxZ);
        // Keep the swept range of each earlier axis. The spine or vanilla may shorten
        // that component after we have checked the wings.
        AxisAlignedBB area = wing.addCoord(dx, dy, dz)
            .expand(GAP, GAP, GAP);
        int first = blocks.size();
        if (WingFlight.emptySky(world, area) || !BlockBoxes.collect(world, area, blocks, false)) return;
        for (int i = first; i < blocks.size(); i++) {
            wings.add(wing);
            dy = limit(
                dy,
                blocks.get(i)
                    .calculateYOffset(wing, extend(dy)));
        }
    }

    private static double extend(double step) {
        return step + Math.copySign(GAP, step);
    }

    private static double limit(double step, double distance) {
        if (distance == extend(step)) return step;
        double room = Math.abs(distance) - GAP;
        return room < 1e-7 ? 0 : Math.copySign(room, step);
    }
}
