package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.compat.modern.RandomPos;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code AnimalAIRandomSwimming}: in water or lava and with no target, swims to random spots up to {@code xzSpread}
 * across and {@code ySpread} (3) up or down, to the surface three times in ten, and back toward home when away from
 * it. A {@code submerged} swimmer keeps 2 to 3 blocks under the surface.
 */
public class AnimalAIRandomSwimming<E extends EntityLiving> extends RandomStrollGoal<E> {

    private final int xzSpread;
    private final int ySpread;
    private final boolean submerged;

    public AnimalAIRandomSwimming(String path, NavProfile nav, double speed, int chance, int xzSpread) {
        this(path, nav, speed, chance, xzSpread, 3, false);
    }

    public AnimalAIRandomSwimming(String path, NavProfile nav, double speed, int chance, int xzSpread,
        boolean submerged) {
        this(path, nav, speed, chance, xzSpread, 3, submerged);
    }

    public AnimalAIRandomSwimming(String path, NavProfile nav, double speed, int chance, int xzSpread, int ySpread,
        boolean submerged) {
        super(path, nav, speed, chance, false);
        this.xzSpread = xzSpread;
        this.ySpread = ySpread;
        this.submerged = submerged;
    }

    @Override
    public boolean canUse() {
        return mob.riddenByEntity == null && mob.getAttackTarget() == null
            && (mob.isInWater() || mob.handleLavaMovement())
            && super.canUse();
    }

    @Override
    protected Vec3 getPosition() {
        if (mob instanceof EntityCreature && ((EntityCreature) mob).hasHome()) {
            EntityCreature creature = (EntityCreature) mob;
            ChunkCoordinates home = creature.getHomePosition();
            float radius = creature.func_110174_bM();
            if (mob.getDistanceSq(home.posX + 0.5, home.posY + 0.5, home.posZ + 0.5) > radius * radius) {
                return RandomPos
                    .towards(mob, navProfile(), xzSpread, 3, RandomPos.Where.ANY, home.posX + 0.5, home.posZ + 0.5);
            }
        }
        if (random().nextFloat() < 0.3F) {
            Vec3 surface = Water.surface(mob);
            if (surface != null) {
                return surface;
            }
        }
        Vec3 spot = RandomPos.find(mob, navProfile(), xzSpread, ySpread, RandomPos.Where.WATER);
        if (spot == null) {
            // A lava swimmer, or water too shallow to find a spot in.
            spot = RandomPos.find(mob, navProfile(), xzSpread, ySpread, RandomPos.Where.ANY);
        }
        if (submerged && spot != null) {
            int x = MathHelper.floor_double(spot.xCoord);
            int y = MathHelper.floor_double(spot.yCoord);
            int z = MathHelper.floor_double(spot.zCoord);
            if (!Water.isWater(mob.worldObj, x, y + 1, z)) {
                spot = spot.addVector(0, -2, 0);
            } else if (!Water.isWater(mob.worldObj, x, y + 2, z)) {
                spot = spot.addVector(0, -3, 0);
            }
        }
        return spot;
    }

    /** Alex's Mobs rolls the interval itself, not modern's halved one, so it starts about once per twice that. */
    @Override
    protected int chance() {
        return interval;
    }
}
