package industries.angelic.behavioral.entity.body;

import net.minecraft.entity.EntityLiving;

/**
 * Where a rigid body's parts sit for a pose: a long neck held out from the body, a tail that swings with the heading.
 * Declared with {@code Behavior.Builder#body}, it lets Behavioral keep those parts out of blocks; see
 * {@link BodyClearance}. Give the same parts in the same order every time. The pose's yaw is the body's heading
 * ({@code rotationYaw}): place and draw the parts by it too, keeping the body's drawn yaw ({@code renderYawOffset})
 * with
 * it, or Behavioral checks parts where they aren't. Bodies whose segments trail the head's path, such as a
 * {@link SegmentedBody}, aren't rigid and need no shape.
 */
@FunctionalInterface
public interface BodyShape<E extends EntityLiving> {

    /** Adds the box of each part posed so, relative to the pose's position. */
    void parts(E body, BodyPose pose, Parts out);

    /**
     * How far behind its position, along its heading, the body turns and pitches about: a long body turns about its
     * middle, its head swinging out as its tail swings in, rather than sweeping its whole length round its head. 0
     * turns
     * it about its position.
     */
    default double pivot(E body) {
        return 0;
    }

    /** The body's lift now; see {@link BodyPose#lift}. */
    default float lift(E body) {
        return 0f;
    }

    interface Parts {

        void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);

        /**
         * Another box of the part added last: a part may be several boxes, as a long jaw pitched up is better a row of
         * small boxes along it than one round it, which takes in the space over and under it too; see
         * {@link PartSlabs}. It is in blocks if any of its boxes is. Collectors that don't number parts may take it as
         * one more box.
         */
        default void also(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            add(minX, minY, minZ, maxX, maxY, maxZ);
        }

        /** A part with no box in this pose: it keeps its place in the order, never in blocks. */
        void none();
    }
}
