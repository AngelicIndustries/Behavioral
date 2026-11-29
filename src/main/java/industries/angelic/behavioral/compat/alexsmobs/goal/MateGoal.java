package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.Random;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.stats.StatList;

import industries.angelic.behavioral.compat.alexsmobs.EggLayer;
import industries.angelic.behavioral.compat.modern.goal.BreedGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** The egg layers' {@code MateGoal}: {@code BreedGoal} that leaves the mob carrying an egg instead of a baby. */
public class MateGoal<E extends EntityAnimal & EggLayer> extends BreedGoal<E> {

    public MateGoal(String path, NavProfile nav, double speed) {
        super(path, nav, speed);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && !mob.hasEgg();
    }

    @Override
    protected void breed() {
        EntityPlayer player = mob.func_146083_cb();
        if (player == null) {
            player = partner.func_146083_cb();
        }
        if (player != null) {
            player.triggerAchievement(StatList.field_151186_x);
        }
        mob.setHasEgg(true);
        mob.resetInLove();
        partner.resetInLove();
        mob.setGrowingAge(6000);
        partner.setGrowingAge(6000);
        if (mob.worldObj.getGameRules()
            .getGameRuleBooleanValue("doMobLoot")) {
            Random random = mob.getRNG();
            mob.worldObj
                .spawnEntityInWorld(new EntityXPOrb(mob.worldObj, mob.posX, mob.posY, mob.posZ, random.nextInt(7) + 1));
        }
    }
}
