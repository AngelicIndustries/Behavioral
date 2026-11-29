package industries.angelic.behavioral.compat.alexsmobs;

/** Alex's Mobs' {@code ISemiAquatic}: a mob that goes in and out of water by its own state. */
public interface SemiAquatic {

    boolean shouldEnterWater();

    boolean shouldLeaveWater();

    /** Whether it holds still, e.g. while sitting or basking. */
    boolean shouldStopMoving();

    /** How far across it looks for water, 14 by default in Alex's Mobs. */
    int getWaterSearchRange();
}
