package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAISwimBottom}: swims to random spots in the water within 10 blocks across and 7 up or down, kept
 * 1 to 3 blocks above the bottom.
 */
public class AnimalAISwimBottom<E extends EntityLiving> extends RandomStrollGoal<E> {

    public AnimalAISwimBottom(String path, NavProfile nav, double speed, int chance) {
        super(path, nav, speed, chance, true);
    }

    @Override
    protected Vec3 getPosition() {
        Vec3 spot = RandomPos.find(mob, navProfile(), 10, 7, RandomPos.Where.WATER);
        if (spot == null) {
            return null;
        }
        World world = mob.worldObj;
        int x = MathHelper.floor_double(spot.xCoord);
        int y = MathHelper.floor_double(spot.yCoord);
        int z = MathHelper.floor_double(spot.zCoord);
        while (y > 1 && Water.isWater(world, x, y - 1, z)) {
            y--;
        }
        int rise = 1 + random().nextInt(3);
        for (int up = 0; up < rise && Water.isWater(world, x, y + 1, z); up++) {
            y++;
        }
        return Vec3.createVectorHelper(spot.xCoord, y, spot.zCoord);
    }
}
