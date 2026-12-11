package industries.angelic.behavioral.entity.tune;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.tune.Relation;

/**
 * What a {@link Relation}'s selectors take: {@code player}; an entity's name as {@code /summon} takes it, such as
 * {@code Villager}, {@code Squid} or {@code mymod.deer}; or a group: {@code #monster}, {@code #animal},
 * {@code #water}, {@code #ambient}, {@code #golem}, {@code #tamed}, {@code #boss} and {@code #living}, anything alive.
 */
public final class Selectors {

    /** The groups, for the defaults file and checks. */
    public static final String GROUPS = "#monster, #animal, #water, #ambient, #golem, #tamed, #boss, #living";

    private Selectors() {}

    /** Whether the entity is in the relation. */
    public static boolean in(Relation relation, Entity entity) {
        return entity != null && relation.matches(selector -> takes(selector, entity));
    }

    /** Whether one selector, without its {@code !}, takes the entity. */
    public static boolean takes(String selector, Entity entity) {
        switch (selector) {
            case "player":
                return entity instanceof EntityPlayer;
            case "#monster":
                return entity instanceof IMob;
            case "#animal":
                return entity instanceof EntityAnimal;
            case "#water":
                return entity instanceof EntityWaterMob;
            case "#ambient":
                return entity instanceof EntityAmbientCreature;
            case "#golem":
                return entity instanceof EntityGolem;
            case "#tamed":
                return entity instanceof EntityTameable && ((EntityTameable) entity).isTamed();
            case "#boss":
                return entity instanceof IBossDisplayData;
            case "#living":
                return entity instanceof EntityLivingBase;
            default:
                return selector.equals(EntityList.getEntityString(entity));
        }
    }

    /** Why a selector takes nothing, or null if it is one of the above. */
    public static String problem(String selector) {
        String bare = selector.startsWith("!") ? selector.substring(1) : selector;
        if (bare.equals("player") || bare.startsWith("#") && GROUPS.contains(bare)
            || EntityList.stringToClassMapping.containsKey(bare)) {
            return null;
        }
        return bare.startsWith("#") ? "unknown group " + bare + "; groups: " + GROUPS
            : "no entity is named " + bare + "; names are as /summon takes them";
    }
}
