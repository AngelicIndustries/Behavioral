package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;

/** {@code EntityAIBeg}: a wolf tilts its head at a nearby player holding a bone or meat. Flags: look. */
public class Beg extends Goal<EntityWolf> {

    private final float distance;
    private EntityPlayer player;
    private int ticks;

    public Beg(String path, float distance) {
        super(path);
        this.distance = distance;
    }

    @Override
    public boolean canStart(Agent<EntityWolf> agent) {
        player = agent.host().worldObj.getClosestPlayerToEntity(agent.host(), distance);
        return player != null && wants(agent.host(), player);
    }

    @Override
    public boolean canContinue(Agent<EntityWolf> agent) {
        return player.isEntityAlive() && agent.host()
            .getDistanceSqToEntity(player) <= distance * distance && ticks > 0 && wants(agent.host(), player);
    }

    @Override
    protected void onStart(Agent<EntityWolf> agent) {
        agent.host()
            .func_70918_i(true);
        ticks = 40 + agent.host()
            .getRNG()
            .nextInt(40);
    }

    @Override
    protected void onHalt(Agent<EntityWolf> agent) {
        agent.host()
            .func_70918_i(false);
        player = null;
    }

    @Override
    protected void update(Agent<EntityWolf> agent) {
        request(
            agent,
            Walker.LOOK,
            Look.at(player.posX, player.posY + player.getEyeHeight(), player.posZ)
                .withRates(
                    10.0F,
                    agent.host()
                        .getVerticalFaceSpeed()));
        --ticks;
    }

    private static boolean wants(EntityWolf wolf, EntityPlayer player) {
        ItemStack held = player.inventory.getCurrentItem();
        return held != null && (!wolf.isTamed() && held.getItem() == Items.bone || wolf.isBreedingItem(held));
    }
}
