package industries.angelic.behavioral.compat.modern.goal;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code TryFindWaterGoal}: a water mob stranded on the ground heads for water within 2 blocks across and 2 down.
 * Modern versions nudge it once, which a fish's move control then ignores on land; here it hops toward the water
 * each time it lands, so it gets back in. No flags.
 */
public class TryFindWaterGoal<E extends EntityLiving> extends ModernGoal<E> {

    private int waterX;
    private int waterY;
    private int waterZ;
    private boolean found;

    public TryFindWaterGoal(String path, NavProfile nav) {
        super(path, nav);
    }

    @Override
    public boolean canUse() {
        return mob.onGround && !mob.isInWater() && findWater();
    }

    private boolean findWater() {
        int x = MathHelper.floor_double(mob.posX);
        int y = MathHelper.floor_double(mob.posY);
        int z = MathHelper.floor_double(mob.posZ);
        found = false;
        double best = Double.MAX_VALUE;
        for (int dy = -2; dy <= 0; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    // A fish stranded at the edge of the loaded world mustn't load chunks to look.
                    if (mob.worldObj.blockExists(x + dx, y + dy, z + dz)
                        && mob.worldObj.getBlock(x + dx, y + dy, z + dz)
                            .getMaterial() == Material.water) {
                        double distance = dx * dx + dy * dy + dz * dz;
                        if (distance < best) {
                            best = distance;
                            waterX = x + dx;
                            waterY = y + dy;
                            waterZ = z + dz;
                            found = true;
                        }
                    }
                }
            }
        }
        return found;
    }

    @Override
    public void tick() {
        if (!found || !mob.onGround) {
            return;
        }
        double dx = waterX + 0.5 - mob.posX;
        double dz = waterZ + 0.5 - mob.posZ;
        double length = Math.max(0.5, Math.sqrt(dx * dx + dz * dz));
        moveControl().launch(dx / length * 0.25, 0.4, dz / length * 0.25);
    }
}
