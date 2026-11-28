package industries.angelic.behavioral.core.nav;

/**
 * What one block means to navigation. The world adapter classifies blocks into cells; mobilities decide which cells
 * a body can enter and stand on. The kinds follow vanilla 1.7.10's path finder, which treats fences, trapdoors,
 * doors, rails and liquids specially.
 */
public enum Cell {

    /** Nothing to collide with: air, plants, open trapdoors and gates, torches. */
    OPEN,
    /** Blocks movement and can be stood on. */
    SOLID,
    WATER,
    LAVA,
    /** Collision taller than a block (fences, walls, closed gates): blocks, and can't be stepped onto. */
    FENCE,
    WOODEN_DOOR_OPEN,
    WOODEN_DOOR_CLOSED,
    /** A closed trapdoor: vanilla mobs neither walk into nor step onto one, but can stand on one. */
    TRAPDOOR,
    /** Rails, which vanilla mobs only walk along when they already stand on rails. */
    RAIL,
    /** Passable but harmful, such as fire. */
    DANGER,
    /** Passable and climbable: ladders and vines. */
    CLIMBABLE;

    /** Whether a body without special rules can be inside this cell. */
    public boolean isOpen() {
        return this == OPEN || this == CLIMBABLE || this == WOODEN_DOOR_OPEN;
    }

    public boolean isLiquid() {
        return this == WATER || this == LAVA;
    }
}
