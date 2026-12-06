package industries.angelic.behavioral.host;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.entity.BehavioralHost;

/**
 * The mobs Behavioral drives that are no vanilla mob: their moves and turns reach clients in fine steps, as modern
 * versions send them, where 1.7.10 sends a move only past an eighth of a block and a turn only past 5.6 degrees; with
 * Salamander, their heads also ease between turns. Vanilla mobs keep 1.7.10's coarse steps.
 */
public final class FineSync {

    private FineSync() {}

    /** On the server: whether a brain drives this mob, and it is no vanilla mob. */
    public static boolean onServer(Entity entity) {
        return entity instanceof EntityLiving && !vanilla(entity.getClass()) && Hosts.brainOf(entity) != null;
    }

    /**
     * On a client, which has no brains: whether a behaviour is enabled for this mob's class, and it is no vanilla mob.
     */
    public static boolean onClient(Entity entity) {
        Class<?> type = entity.getClass();
        return entity instanceof EntityLiving && !vanilla(type)
            && (entity instanceof BehavioralHost || Replacements.forClass(type) != null);
    }

    private static boolean vanilla(Class<?> type) {
        return type.getName()
            .startsWith("net.minecraft.");
    }
}
