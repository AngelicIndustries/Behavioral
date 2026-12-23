package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.compat.nimble.ClimbingSpider;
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
    public static final String SILVERFISH = "minecraft.silverfish";
    public static final String SHEEP = "minecraft.sheep";
    public static final String OCELOT = "minecraft.ocelot";
    public static final String HORSE = "minecraft.horse";
    public static final String IRON_GOLEM = "minecraft.iron_golem";
    public static final String SNOW_GOLEM = "minecraft.snow_golem";
    public static final String MOOSHROOM = "minecraft.mooshroom";
    public static final String VILLAGER = "minecraft.villager";
    public static final String SLIME = "minecraft.slime";
    public static final String MAGMA_CUBE = "minecraft.magma_cube";
    public static final String BAT = "minecraft.bat";
    public static final String WITCH = "minecraft.witch";
    public static final String CHICKEN = "minecraft.chicken";
    public static final String PIG = "minecraft.pig";
    public static final String WITHER = "minecraft.wither";

    private VanillaReplacements() {}

    public static void register() {
        Replacements.register(ZOMBIE, EntityZombie.class, ZombieBehavior.BEHAVIOR, false);
        // Nimble Spiders' spiders climb on a body of its own, which the vanilla ports know nothing of.
        boolean nimble = Loader.isModLoaded("nimble-spiders");
        if (!nimble || !ClimbingSpider.registerSpider())
            Replacements.register(SPIDER, EntitySpider.class, SpiderBehavior.BEHAVIOR, false);
        if (!nimble || !ClimbingSpider.registerCaveSpider())
            Replacements.register(CAVE_SPIDER, EntityCaveSpider.class, SpiderBehavior.BEHAVIOR, false);
        if (nimble) ClimbingSpider.registerAntiSpider();
        Replacements.register(SQUID, EntitySquid.class, SquidBehavior.BEHAVIOR, false);
        Replacements.register(GHAST, EntityGhast.class, GhastBehavior.BEHAVIOR, false);
        Replacements.register(SKELETON, EntitySkeleton.class, SkeletonBehavior.BEHAVIOR, false);
        Replacements.register(COW, EntityCow.class, CowBehavior.BEHAVIOR, false);
        Replacements.register(WOLF, EntityWolf.class, WolfBehavior.BEHAVIOR, false);
        Replacements.register(CREEPER, EntityCreeper.class, CreeperBehavior.BEHAVIOR, false);
        Replacements.register(BLAZE, EntityBlaze.class, OldMonsterBehaviors.BLAZE, false);
        Replacements.register(PIG_ZOMBIE, EntityPigZombie.class, OldMonsterBehaviors.PIG_ZOMBIE, false);
        Replacements.register(ENDERMAN, EntityEnderman.class, OldMonsterBehaviors.ENDERMAN, false);
        Replacements.register(SILVERFISH, EntitySilverfish.class, SilverfishBehavior.BEHAVIOR, false);
        Replacements.register(SHEEP, EntitySheep.class, FarmAndVillageBehaviors.SHEEP, false);
        Replacements.register(OCELOT, EntityOcelot.class, FarmAndVillageBehaviors.OCELOT, false);
        Replacements.register(HORSE, EntityHorse.class, FarmAndVillageBehaviors.HORSE, false);
        Replacements.register(IRON_GOLEM, EntityIronGolem.class, FarmAndVillageBehaviors.IRON_GOLEM, false);
        Replacements.register(SNOW_GOLEM, EntitySnowman.class, FarmAndVillageBehaviors.SNOW_GOLEM, false);
        Replacements.register(MOOSHROOM, EntityMooshroom.class, CowBehavior.BEHAVIOR, false);
        Replacements.register(VILLAGER, EntityVillager.class, VillagerBehavior.BEHAVIOR, false);
        Replacements.register(SLIME, EntitySlime.class, SlimeAndBatBehaviors.SLIME, false);
        Replacements.register(MAGMA_CUBE, EntityMagmaCube.class, SlimeAndBatBehaviors.SLIME, false);
        Replacements.register(BAT, EntityBat.class, SlimeAndBatBehaviors.BAT, false);
        Replacements.register(WITCH, EntityWitch.class, WitchBehavior.BEHAVIOR, false);
        Replacements.register(CHICKEN, EntityChicken.class, ChickenAndPigBehaviors.CHICKEN, false);
        Replacements.register(PIG, EntityPig.class, ChickenAndPigBehaviors.PIG, false);
        Replacements.register(WITHER, EntityWither.class, WitherBehavior.BEHAVIOR, false);
    }
}
