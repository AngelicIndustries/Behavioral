package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.function.Function;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.alexsmobs.SemiAquatic;
import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code SemiAquaticAIRandomSwimming}: with no target and not holding still, swims to random spots in the water up to
 * 7 blocks across and 3 up or down, to the surface three times in ten, and back toward home when away from it. Out
 * of the water it runs only while the mob {@code shouldEnterWater}, and then strolls.
 */
public class SemiAquaticAIRandomSwimming<E extends EntityCreature> extends RandomStrollGoal<E> {

    private final Function<E, SemiAquatic> view;

    public SemiAquaticAIRandomSwimming(String path, NavProfile nav, double speed, int chance) {
        this(path, nav, speed, chance, mob -> (SemiAquatic) mob);
    }

    public SemiAquaticAIRandomSwimming(String path, NavProfile nav, double speed, int chance,
        Function<E, SemiAquatic> view) {
        super(path, nav, speed, chance, false);
        this.view = view;
    }

    @Override
    public boolean canUse() {
        SemiAquatic semi = view.apply(mob);
        return mob.riddenByEntity == null && !semi.shouldStopMoving()
            && mob.getAttackTarget() == null
            && (mob.isInWater() || mob.handleLavaMovement() || semi.shouldEnterWater())
            && super.canUse();
    }

    @Override
    protected Vec3 getPosition() {
        if (mob.hasHome()) {
            ChunkCoordinates home = mob.getHomePosition();
            float radius = mob.func_110174_bM();
            if (mob.getDistanceSq(home.posX + 0.5, home.posY + 0.5, home.posZ + 0.5) > radius * radius) {
                return RandomPos
                    .towards(mob, navProfile(), 7, 3, RandomPos.Where.ANY, home.posX + 0.5, home.posZ + 0.5);
            }
        }
        if (random().nextFloat() < 0.3F) {
            Vec3 surface = Water.surface(mob);
            if (surface != null) {
                return surface;
            }
        }
        Vec3 spot = RandomPos.find(mob, navProfile(), 7, 3, RandomPos.Where.WATER);
        return spot != null ? spot : RandomPos.find(mob, navProfile(), 7, 3, RandomPos.Where.ANY);
    }

    /** Alex's Mobs rolls the interval itself, not modern's halved one, so it starts about once per twice that. */
    @Override
    protected int chance() {
        return interval;
    }
}
