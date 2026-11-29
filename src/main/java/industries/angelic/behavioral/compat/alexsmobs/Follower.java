package industries.angelic.behavioral.compat.alexsmobs;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.compat.modern.Controls;

/** Alex's Mobs' {@code IFollower}: a pet that follows its owner only in some states. */
public interface Follower {

    boolean shouldFollow();

    /**
     * Moves toward the owner its own way through the pet's controls, e.g. a flyer's direct flight with
     * {@code controls.move().setWantedPosition}, and returns true; or returns false to go there by path, as Alex's
     * Mobs does by default.
     */
    default boolean followEntity(EntityTameable self, EntityLivingBase owner, double speed, Controls controls) {
        return false;
    }
}
