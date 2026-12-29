package industries.angelic.behavioral.entity;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.motion.Move;

/** A walker's swimming stroke, applied once before vanilla travel. */
final class WalkerBuoyancy {

    private WalkerBuoyancy() {}

    /** A float goal may still ask other motors, including sinking walkers, to jump. */
    static boolean jump(Move move, boolean floats) {
        return move.jump() && !(floats && move.isFloating());
    }

    static void apply(EntityLiving body, boolean floats, boolean jump) {
        if (jump || !floats) {
            body.setJumping(jump);
            return;
        }
        if (!body.isInWater()) {
            body.setJumping(
                body.handleLavaMovement() && body.getRNG()
                    .nextFloat() < 0.8F);
            return;
        }

        // Vanilla samples water starting 0.401 above the feet. A very small mob has to
        // breach the surface to breathe, so leave it the full vanilla stroke.
        double feet = body.boundingBox.minY;
        double eyes = body.posY - feet + body.getEyeHeight();
        if (eyes < 0.46) {
            body.setJumping(true);
            return;
        }

        int x = MathHelper.floor_double(body.posX);
        int y = MathHelper.floor_double(feet + 0.401);
        int z = MathHelper.floor_double(body.posZ);
        // One block above the sample is enough to distinguish deep water. Never scan up a column.
        if (body.worldObj.getBlock(x, y + 1, z)
            .getMaterial() == Material.water) {
            body.setJumping(true);
            return;
        }

        body.setJumping(false);
        // A bank needs the feet within 0.58 of the top for vanilla's 0.30 exit boost.
        boolean climbing = body.isCollidedHorizontally && (body.moveForward != 0 || body.moveStrafing != 0);
        // Leave the eyes clear and stay within one block of a path node at the surface.
        double immersion = Math.min(climbing ? 0.50 : 0.85, Math.max(0.44, eyes - 0.12));
        double error = y + 1.0 - feet - immersion;
        // In water vanilla travels at v, then applies 0.8*v - 0.02. Supply only the part
        // of a 0.04 stroke needed to close the gap. Coasting leaves external impulses intact.
        double desired = Math.min(0.06, error * 0.30);
        body.motionY += Math.min(0.04, Math.max(0, desired - body.motionY));
    }
}
