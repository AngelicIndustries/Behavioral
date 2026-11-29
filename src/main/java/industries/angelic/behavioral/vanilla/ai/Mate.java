package industries.angelic.behavioral.vanilla.ai;

import java.util.List;
import java.util.Random;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.stats.AchievementList;
import net.minecraft.stats.StatList;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** {@code EntityAIMate}: an animal in love walks to a mate within 8 blocks and, after 3 seconds, has a baby. */
public class Mate<E extends EntityAnimal> extends MoverGoal<E> {

    private final double speed;
    private EntityAnimal mate;
    private int babyDelay;

    public Mate(String path, NavProfile nav, double speed) {
        super(path, nav);
        this.speed = speed;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E animal = agent.host();
        if (!animal.isInLove()) {
            return false;
        }
        mate = nearbyMate(animal);
        return mate != null;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return mate.isEntityAlive() && mate.isInLove() && babyDelay < 60;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        mate = null;
        babyDelay = 0;
        super.onHalt(agent);
    }

    @Override
    protected void update(Agent<E> agent) {
        E animal = agent.host();
        request(
            agent,
            Walker.LOOK,
            Look.at(mate.posX, mate.posY + mate.getEyeHeight(), mate.posZ)
                .withRates(10.0F, animal.getVerticalFaceSpeed()));
        mover.tryMoveTo(agent, path(), mate, speed);
        walk(agent);
        ++babyDelay;
        if (babyDelay >= 60 && animal.getDistanceSqToEntity(mate) < 9.0D) {
            breed(animal, mate);
        }
    }

    private static EntityAnimal nearbyMate(EntityAnimal animal) {
        List<?> list = animal.worldObj
            .getEntitiesWithinAABB(animal.getClass(), animal.boundingBox.expand(8.0D, 8.0D, 8.0D));
        double best = Double.MAX_VALUE;
        EntityAnimal found = null;
        for (Object o : list) {
            EntityAnimal other = (EntityAnimal) o;
            if (animal.canMateWith(other) && animal.getDistanceSqToEntity(other) < best) {
                found = other;
                best = animal.getDistanceSqToEntity(other);
            }
        }
        return found;
    }

    /** Vanilla's birth: the baby, both parents' cooldowns, the breeding stat, hearts and experience. */
    public static void breed(EntityAnimal animal, EntityAnimal mate) {
        EntityAgeable child = animal.createChild(mate);
        if (child == null) {
            return;
        }
        World world = animal.worldObj;
        EntityPlayer player = animal.func_146083_cb();
        if (player == null && mate.func_146083_cb() != null) {
            player = mate.func_146083_cb();
        }
        if (player != null) {
            player.triggerAchievement(StatList.field_151186_x);
            if (animal instanceof EntityCow) {
                player.triggerAchievement(AchievementList.field_150962_H);
            }
        }
        animal.setGrowingAge(6000);
        mate.setGrowingAge(6000);
        animal.resetInLove();
        mate.resetInLove();
        child.setGrowingAge(-24000);
        child.setLocationAndAngles(animal.posX, animal.posY, animal.posZ, 0.0F, 0.0F);
        world.spawnEntityInWorld(child);
        Random random = animal.getRNG();
        for (int i = 0; i < 7; ++i) {
            world.spawnParticle(
                "heart",
                animal.posX + random.nextFloat() * animal.width * 2.0F - animal.width,
                animal.posY + 0.5D + random.nextFloat() * animal.height,
                animal.posZ + random.nextFloat() * animal.width * 2.0F - animal.width,
                random.nextGaussian() * 0.02D,
                random.nextGaussian() * 0.02D,
                random.nextGaussian() * 0.02D);
        }
        if (world.getGameRules()
            .getGameRuleBooleanValue("doMobLoot")) {
            world.spawnEntityInWorld(
                new EntityXPOrb(world, animal.posX, animal.posY, animal.posZ, random.nextInt(7) + 1));
        }
    }
}
