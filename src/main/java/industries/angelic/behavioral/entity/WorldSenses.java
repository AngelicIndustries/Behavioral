package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.decide.Consideration;

/**
 * Considerations about the world around a mob, for scoring activities: day and night, how light it is, whether it
 * stands under the open sky. Nocturnal hunters, mobs that hide from the sun, foragers that come out at dusk.
 */
public final class WorldSenses {

    private WorldSenses() {}

    /** 1 by day, 0 at night. */
    public static <E extends EntityLiving> Consideration<E> daytime() {
        return agent -> agent.host().worldObj.isDaytime() ? 1f : 0f;
    }

    /** 1 at night, 0 by day. */
    public static <E extends EntityLiving> Consideration<E> night() {
        return agent -> agent.host().worldObj.isDaytime() ? 0f : 1f;
    }

    /** The light where the mob stands, 0 for black to 1 for full sun, as vanilla's brightness. */
    public static <E extends EntityLiving> Consideration<E> brightness() {
        return agent -> agent.host()
            .getBrightness(1.0F);
    }

    /** 1 where the mob sees the sky, 0 under cover. */
    public static <E extends EntityLiving> Consideration<E> underSky() {
        return agent -> {
            E mob = agent.host();
            return mob.worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(mob.posX),
                MathHelper.floor_double(mob.boundingBox.minY),
                MathHelper.floor_double(mob.posZ)) ? 1f : 0f;
        };
    }

    /** 1 where the sun burns: day, under the sky and bright, as for zombies and skeletons. */
    public static <E extends EntityLiving> Consideration<E> inSunlight() {
        return agent -> {
            E mob = agent.host();
            return mob.worldObj.isDaytime() && mob.getBrightness(1.0F) > 0.5F
                && WorldSenses.<E>underSky()
                    .score(agent) > 0 ? 1f : 0f;
        };
    }
}
