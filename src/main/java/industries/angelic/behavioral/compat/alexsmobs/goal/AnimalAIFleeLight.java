package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIFleeLight}: with no target, one chance in {@code chance} (50) a check to leave light of
 * {@code lightLevel} (10) or more for a darker spot up to 10 blocks off. Flags: move. The spot is moved onto
 * ground the body can stand on, where Alex's Mobs takes the block as it falls, in the air or in a wall.
 */
public class AnimalAIFleeLight<E extends EntityCreature> extends ModernGoal<E> {

    private final double speed;
    private final int chance;
    private final int lightLevel;
    private Vec3 shelter;

    public AnimalAIFleeLight(String path, NavProfile nav, double speed) {
        this(path, nav, speed, 50, 10);
    }

    public AnimalAIFleeLight(String path, NavProfile nav, double speed, int chance, int lightLevel) {
        super(path, nav);
        this.speed = speed;
        this.chance = chance;
        this.lightLevel = lightLevel;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private int light(double x, double y, double z) {
        return mob.worldObj
            .getBlockLightValue(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z));
    }

    @Override
    public boolean canUse() {
        if (mob.getAttackTarget() != null || random().nextInt(Math.max(1, chance)) != 0
            || light(mob.posX, mob.posY, mob.posZ) < lightLevel) {
            return false;
        }
        shelter = findPossibleShelter();
        return shelter != null;
    }

    protected Vec3 findPossibleShelter() {
        for (int i = 0; i < 10; ++i) {
            Vec3 spot = RandomPos.settle(
                mob,
                navProfile(),
                mob.posX + random().nextInt(20) - 10,
                mob.posY + random().nextInt(6) - 3,
                mob.posZ + random().nextInt(20) - 10,
                3,
                RandomPos.Where.ANY);
            if (spot != null && light(spot.xCoord, spot.yCoord, spot.zCoord) < lightLevel) {
                return spot;
            }
        }
        return null;
    }

    @Override
    public boolean canContinueToUse() {
        return !navigation().isDone();
    }

    @Override
    public void start() {
        navigation().moveTo(shelter.xCoord, shelter.yCoord, shelter.zCoord, speed);
    }
}
