package industries.angelic.behavioral.compat.modern.brain;

import net.minecraft.entity.Entity;

/** Where a modern brain wants to walk or look: a point, or an entity followed as it moves. */
public final class Targets {

    private Targets() {}

    /** A place to look at, or to walk to: a fixed point, or an entity's current position. */
    public static final class Position {

        private final Entity entity;
        private final double x;
        private final double y;
        private final double z;

        private Position(Entity entity, double x, double y, double z) {
            this.entity = entity;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public static Position at(double x, double y, double z) {
            return new Position(null, x, y, z);
        }

        public static Position of(Entity entity) {
            return new Position(entity, 0, 0, 0);
        }

        /** The entity followed, or null for a point. */
        public Entity entity() {
            return entity;
        }

        public double x() {
            return entity == null ? x : entity.posX;
        }

        /** The feet, for walking. */
        public double y() {
            return entity == null ? y : entity.boundingBox.minY;
        }

        /** The eyes, for looking. */
        public double eyeY() {
            return entity == null ? y : entity.posY + entity.getEyeHeight();
        }

        public double z() {
            return entity == null ? z : entity.posZ;
        }

        /** Whether an entity target is still there to follow. */
        public boolean isValid(Entity viewer) {
            return entity == null || entity.isEntityAlive() && entity.worldObj == viewer.worldObj;
        }

        @Override
        public String toString() {
            return entity != null ? entity.getCommandSenderName()
                : String.format(java.util.Locale.ROOT, "(%.1f, %.1f, %.1f)", x, y, z);
        }
    }

    /** {@code WalkTarget}: where to go, how fast (a multiple of the mob's speed), and how close counts as there. */
    public static final class Walk {

        private final Position position;
        private final float speed;
        private final int closeEnough;

        public Walk(Position position, float speed, int closeEnough) {
            this.position = position;
            this.speed = speed;
            this.closeEnough = closeEnough;
        }

        public Position position() {
            return position;
        }

        public float speed() {
            return speed;
        }

        public int closeEnough() {
            return closeEnough;
        }

        @Override
        public String toString() {
            return position + " at " + speed;
        }
    }
}
