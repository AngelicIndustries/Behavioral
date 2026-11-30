package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIWanderRanged}: a stroll over land up to {@code xzRange} across and {@code yRange} up or down, with
 * one chance in {@code chance} a check; out of water it strolls the usual 10 blocks instead with chance
 * {@code probability}, and in water it makes for land.
 */
public class AnimalAIWanderRanged<E extends EntityCreature> extends RandomStrollGoal<E> {

    protected final float probability;
    protected final int xzRange;
    protected final int yRange;

    public AnimalAIWanderRanged(String path, NavProfile nav, int chance, double speed, int xzRange, int yRange) {
        this(path, nav, chance, speed, 0.001F, xzRange, yRange);
    }

    public AnimalAIWanderRanged(String path, NavProfile nav, int chance, double speed, float probability, int xzRange,
        int yRange) {
        super(path, nav, speed, chance, true);
        this.probability = probability;
        this.xzRange = xzRange;
        this.yRange = yRange;
    }

    @Override
    protected Vec3 getPosition() {
        if (mob.isInWater()) {
            Vec3 land = RandomPos.find(mob, navProfile(), xzRange, yRange, RandomPos.Where.LAND);
            return land == null ? super.getPosition() : land;
        }
        return random().nextFloat() >= probability
            ? RandomPos.find(mob, navProfile(), xzRange, yRange, RandomPos.Where.LAND)
            : super.getPosition();
    }

    /** Alex's Mobs rolls the interval itself, not modern's halved one, so it starts about once per twice that. */
    @Override
    protected int chance() {
        return interval;
    }
}
