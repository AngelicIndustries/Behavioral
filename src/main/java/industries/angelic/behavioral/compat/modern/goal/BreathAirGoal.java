package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code BreathAirGoal}: an air breather under water with less than 140 of its 300 air heads for the nearest air
 * up to 8 blocks above, or straight up, and can't be interrupted until it has breath again. Where no path reaches
 * the air, as for a swimmer that can't leave the water, it swims straight for it.
 */
public class BreathAirGoal<E extends EntityLiving> extends ModernGoal<E> {

    private boolean direct;
    private int airX;
    private int airY;
    private int airZ;

    public BreathAirGoal(String path, NavProfile nav) {
        super(path, nav);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return mob.getAir() < 140;
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public void start() {
        direct = false;
        findAirPosition();
    }

    @Override
    public void tick() {
        findAirPosition();
    }

    private void findAirPosition() {
        int x0 = MathHelper.floor_double(mob.posX);
        int y0 = MathHelper.floor_double(mob.posY);
        int z0 = MathHelper.floor_double(mob.posZ);
        int ax = x0;
        int ay = MathHelper.floor_double(mob.posY + 8.0D);
        int az = z0;
        search: for (int y = y0; y <= y0 + 8; y++) {
            for (int x = x0 - 1; x <= x0 + 1; x++) {
                for (int z = z0 - 1; z <= z0 + 1; z++) {
                    if (givesAir(x, y, z)) {
                        ax = x;
                        ay = y;
                        az = z;
                        break search;
                    }
                }
            }
        }
        double x = ax + 0.5;
        double y = ay + 1;
        double z = az + 0.5;
        if (direct && ax == airX && ay == airY && az == airZ) {
            moveControl().setWantedPosition(x, y, z, 1.0D);
            return;
        }
        airX = ax;
        airY = ay;
        airZ = az;
        // A path that stops short, such as a swimmer's at the top of the water, leaves its eyes under; then it
        // swims straight up the rest of the way.
        Path path = navigation().moveTo(x, y, z, 1.0D) ? navigation().getPath() : null;
        direct = path == null || !path.isComplete();
        if (direct) {
            navigation().stop();
            moveControl().setWantedPosition(x, y, z, 1.0D);
        }
    }

    private boolean givesAir(int x, int y, int z) {
        Block block = mob.worldObj.getBlock(x, y, z);
        return !block.getMaterial()
            .isLiquid() && block.getBlocksMovement(mob.worldObj, x, y, z);
    }
}
