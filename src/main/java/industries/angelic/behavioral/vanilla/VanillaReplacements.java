package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityWolf;

import industries.angelic.behavioral.host.LegacyAi;
import industries.angelic.behavioral.host.Replacements;

/** Behavioral ports of vanilla mobs. Off unless turned on in the config, or by a game test. */
public final class VanillaReplacements {

    public static final String ZOMBIE = "minecraft.zombie";
    public static final String SPIDER = "minecraft.spider";
    public static final String SQUID = "minecraft.squid";
    public static final String GHAST = "minecraft.ghast";
    public static final String SKELETON = "minecraft.skeleton";
    public static final String COW = "minecraft.cow";
    public static final String WOLF = "minecraft.wolf";
    public static final String CREEPER = "minecraft.creeper";
    public static final String CAVE_SPIDER = "minecraft.cave_spider";
    public static final String BLAZE = "minecraft.blaze";
    public static final String PIG_ZOMBIE = "minecraft.zombie_pigman";
    public static final String ENDERMAN = "minecraft.enderman";
    public static final String SILVERFISH_LEGACY = "minecraft.silverfish.legacy";
    /** Vanilla's own AI run inside a brain, for mobs without a native port yet. */
    public static final String SLIME_LEGACY = "minecraft.slime.legacy";
    public static final String WITCH_LEGACY = "minecraft.witch.legacy";
    public static final String CHICKEN_LEGACY = "minecraft.chicken.legacy";

    private VanillaReplacements() {}

    public static void register() {
        Replacements.register(ZOMBIE, EntityZombie.class, ZombieBehavior.BEHAVIOR, false);
        Replacements.register(SPIDER, EntitySpider.class, SpiderBehavior.BEHAVIOR, false);
        Replacements.register(SQUID, EntitySquid.class, SquidBehavior.BEHAVIOR, false);
        Replacements.register(GHAST, EntityGhast.class, GhastBehavior.BEHAVIOR, false);
        Replacements.register(SKELETON, EntitySkeleton.class, SkeletonBehavior.BEHAVIOR, false);
        Replacements.register(COW, EntityCow.class, CowBehavior.BEHAVIOR, false);
        Replacements.register(WOLF, EntityWolf.class, WolfBehavior.BEHAVIOR, false);
        Replacements.register(CREEPER, EntityCreeper.class, CreeperBehavior.BEHAVIOR, false);
        Replacements.register(CAVE_SPIDER, EntityCaveSpider.class, SpiderBehavior.BEHAVIOR, false);
        Replacements.register(BLAZE, EntityBlaze.class, OldMonsterBehaviors.BLAZE, false);
        Replacements.register(PIG_ZOMBIE, EntityPigZombie.class, OldMonsterBehaviors.PIG_ZOMBIE, false);
        Replacements.register(ENDERMAN, EntityEnderman.class, OldMonsterBehaviors.ENDERMAN, false);
        Replacements.register(SILVERFISH_LEGACY, EntitySilverfish.class, LegacyAi.<EntitySilverfish>behavior(), false);
        Replacements.register(SLIME_LEGACY, EntitySlime.class, LegacyAi.<EntitySlime>behavior(), false);
        Replacements.register(WITCH_LEGACY, EntityWitch.class, LegacyAi.<EntityWitch>behavior(), false);
        Replacements.register(CHICKEN_LEGACY, EntityChicken.class, LegacyAi.<EntityChicken>behavior(), false);
    }
}
