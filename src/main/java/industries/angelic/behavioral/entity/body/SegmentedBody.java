package industries.angelic.behavioral.entity.body;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.steer.Chain;

/**
 * A serpent's or centipede's body: hitbox parts that trail the head through a {@link Chain}. The world already finds
 * parts through {@code getParts()}, as it does the ender dragon's, and a hit on a part reaches the mob through
 * {@link IEntityMultiPart#attackEntityFromPart}. Update it every tick on both sides, from the mob's {@code onUpdate},
 * so clients can aim at the parts without extra packets. A long body raises Forge's {@code World.MAX_ENTITY_RADIUS},
 * which entity searches use to find parts far from their mob, to its length.
 *
 * <pre>
 * 
 * public Entity[] getParts() {
 *     return body.parts();
 * }
 * 
 * public boolean attackEntityFromPart(EntityDragonPart part, DamageSource source, float amount) {
 *     return attackEntityFrom(source, amount * body.damageFactor(part));
 * }
 * 
 * public void onUpdate() {
 *     super.onUpdate();
 *     body.update(this);
 * }
 * </pre>
 */
public final class SegmentedBody {

    private final Chain chain;
    private final EntityDragonPart[] parts;
    private final float[] damageFactors;
    private boolean placed;

    /**
     * @param partWidth width and height of each part, blocks
     * @param maxBend   the most a joint bends per segment, degrees
     */
    public SegmentedBody(IEntityMultiPart mob, int segments, double spacing, float partWidth, float partHeight,
        double maxBend) {
        this.chain = new Chain(segments, spacing, maxBend);
        this.parts = new EntityDragonPart[segments];
        this.damageFactors = new float[segments];
        for (int i = 0; i < segments; i++) {
            parts[i] = new EntityDragonPart(mob, "segment" + i, partWidth, partHeight);
            damageFactors[i] = 1f;
        }
        // Entity searches only look this far around a box for entities whose parts might be in it.
        double reach = segments * spacing + Math.max(partWidth, partHeight);
        if (World.MAX_ENTITY_RADIUS < reach) {
            World.MAX_ENTITY_RADIUS = reach;
        }
    }

    public EntityDragonPart[] parts() {
        return parts;
    }

    public Chain chain() {
        return chain;
    }

    /** Makes hits on segment {@code index} and beyond count {@code factor} times, e.g. 0.5 for an armoured tail. */
    public SegmentedBody withDamageFactor(int fromIndex, float factor) {
        for (int i = fromIndex; i < damageFactors.length; i++) {
            damageFactors[i] = factor;
        }
        return this;
    }

    public float damageFactor(EntityDragonPart part) {
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == part) {
                return damageFactors[i];
            }
        }
        return 1f;
    }

    /** Lets the segments follow the head. The parts' previous positions are kept for smooth rendering. */
    public void update(EntityLiving head) {
        double headY = head.posY + head.height * 0.5 - parts[0].height * 0.5;
        if (!placed) {
            chain.reset(head.posX, headY, head.posZ, head.renderYawOffset);
            placed = true;
        }
        chain.follow(head.posX, headY, head.posZ);
        for (int i = 0; i < parts.length; i++) {
            EntityDragonPart part = parts[i];
            part.prevPosX = part.lastTickPosX = part.posX;
            part.prevPosY = part.lastTickPosY = part.posY;
            part.prevPosZ = part.lastTickPosZ = part.posZ;
            part.prevRotationYaw = part.rotationYaw;
            part.prevRotationPitch = part.rotationPitch;
            part.setLocationAndAngles(
                chain.x(i + 1),
                chain.y(i + 1),
                chain.z(i + 1),
                chain.yaw(i + 1),
                chain.pitch(i + 1));
            part.onUpdate();
        }
    }
}
