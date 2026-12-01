package industries.angelic.behavioral.compat.modern.goal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code MoveThroughVillageGoal}, on 1.7.10's villages, whose points are their doors, as vanilla's
 * {@code EntityAIMoveThroughVillage} walks them: in the nearest village it heads for the nearest door it hasn't been
 * to lately, by path or toward it, until it is within its width and 4 blocks; only at night if asked. It remembers the
 * last 15 doors.
 */
public class MoveThroughVillageGoal<E extends EntityLiving> extends ModernGoal<E> {

    private final double speedModifier;
    private final boolean onlyAtNight;
    private final List<VillageDoorInfo> visited = new ArrayList<>();
    private VillageDoorInfo door;
    private Vec3 goal;

    public MoveThroughVillageGoal(String path, NavProfile nav, double speedModifier, boolean onlyAtNight) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.onlyAtNight = onlyAtNight;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        while (visited.size() > 15) {
            visited.remove(0);
        }
        if (onlyAtNight && mob.worldObj.isDaytime()) {
            return false;
        }
        Village village = mob.worldObj.villageCollectionObj.findNearestVillage(
            MathHelper.floor_double(mob.posX),
            MathHelper.floor_double(mob.posY),
            MathHelper.floor_double(mob.posZ),
            0);
        if (village == null) {
            return false;
        }
        door = nearestUnvisited(village);
        if (door == null) {
            return false;
        }
        if (navigation().createPath(door.posX + 0.5D, door.posY, door.posZ + 0.5D) != null) {
            goal = Vec3.createVectorHelper(door.posX + 0.5D, door.posY, door.posZ + 0.5D);
            return true;
        }
        goal = RandomPos.towards(mob, navProfile(), 10, 7, RandomPos.Where.LAND, door.posX + 0.5D, door.posZ + 0.5D);
        return goal != null && navigation().createPath(goal.xCoord, goal.yCoord, goal.zCoord) != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (navigation().isDone()) {
            return false;
        }
        double reach = mob.width + 4.0D;
        return mob.getDistanceSq(door.posX, door.posY, door.posZ) > reach * reach;
    }

    @Override
    public void start() {
        navigation().moveTo(goal.xCoord, goal.yCoord, goal.zCoord, speedModifier);
    }

    @Override
    public void stop() {
        if (door != null && (navigation().isDone() || mob.getDistanceSq(door.posX, door.posY, door.posZ) < 16.0D)) {
            visited.add(door);
        }
        navigation().stop();
    }

    private VillageDoorInfo nearestUnvisited(Village village) {
        VillageDoorInfo nearest = null;
        double best = Double.MAX_VALUE;
        for (Object o : village.getVillageDoorInfoList()) {
            VillageDoorInfo info = (VillageDoorInfo) o;
            double distance = info.getDistanceSquared(
                MathHelper.floor_double(mob.posX),
                MathHelper.floor_double(mob.posY),
                MathHelper.floor_double(mob.posZ));
            if (distance < best && !visited.contains(info)) {
                nearest = info;
                best = distance;
            }
        }
        return nearest;
    }
}
