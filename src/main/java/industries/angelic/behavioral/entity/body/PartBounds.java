package industries.angelic.behavioral.entity.body;

import net.minecraft.util.AxisAlignedBB;

/** Optional broad phase for multipart mobs. Refresh after posing the parts on both sides. */
public interface PartBounds {

    /** Encloses every part returned by getParts(), or null to scan all of them. */
    AxisAlignedBB partBounds();
}
