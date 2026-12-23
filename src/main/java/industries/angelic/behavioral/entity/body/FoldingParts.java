package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongBiFunction;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;

/**
 * Per-mob clearance for flexible parts such as wings. Describe the space each part needs to open.
 * Each bit of the result requests a fold independently. Never makes that space solid for movement.
 */
public final class FoldingParts<E extends EntityLiving> implements ToLongBiFunction<E, BodyPose>, BodyShape.Parts {

    private final BodyShape<E> open;
    private final int holdTicks;
    private final List<AxisAlignedBB> blocks = new ArrayList<>(1);
    private final int[] lastContact = new int[Long.SIZE];
    private E entity;
    private BodyPose pose;
    private int index;
    private long blocked, folded;

    /** Use one instance per entity. Synchronize the result when parts have hit targets. */
    public FoldingParts(BodyShape<E> open, int holdTicks) {
        if (holdTicks < 0) throw new IllegalArgumentException("Negative fold duration");
        this.open = java.util.Objects.requireNonNull(open);
        this.holdTicks = holdTicks;
    }

    /** Test the extended pose even while tucked in, so a folded wing cannot immediately reopen. */
    @Override
    public long applyAsLong(E body, BodyPose proposed) {
        index = -1;
        blocked = 0;
        entity = body;
        pose = proposed;
        try {
            if (!body.noClip) open.parts(body, proposed, this);
        } finally {
            entity = null;
            pose = null;
            blocks.clear();
        }
        long next = blocked;
        for (int i = 0; i <= index; i++) {
            long bit = 1L << i;
            if ((blocked & bit) != 0) lastContact[i] = body.ticksExisted;
            else if ((folded & bit) != 0 && body.ticksExisted - lastContact[i] < holdTicks) next |= bit;
        }
        return folded = next;
    }

    @Override
    public void none() {
        if (++index >= Long.SIZE) throw new IllegalArgumentException("At most 64 folding parts");
    }

    @Override
    public void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        none();
        also(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public void also(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (index < 0) none();
        long bit = 1L << index;
        if ((blocked & bit) != 0) return;
        AxisAlignedBB bounds = AxisAlignedBB
            .getBoundingBox(pose.x + minX, pose.y + minY, pose.z + minZ, pose.x + maxX, pose.y + maxY, pose.z + maxZ);
        // Check each slice separately. A single hull around a diagonal wing includes a lot of empty space.
        if (BlockBoxes.collect(entity.worldObj, bounds, blocks, true)) blocked |= bit;
        blocks.clear();
    }
}
