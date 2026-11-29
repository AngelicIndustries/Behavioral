package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code EntityAITempt}: follows a player within 10 blocks who holds the item, stopping 2.5 blocks short, and waits
 * 5 seconds after giving up. A shy mob gives up when a player within 6 blocks moves or turns. Flags: move and look.
 */
public class Tempt<E extends EntityCreature> extends MoverGoal<E> {

    private final double speed;
    private final Item item;
    private final boolean shy;
    private EntityPlayer player;
    private double lastX;
    private double lastY;
    private double lastZ;
    private double lastPitch;
    private double lastYaw;
    private int delay;
    private boolean running;

    public Tempt(String path, NavProfile nav, double speed, Item item, boolean shy) {
        super(path, nav.avoidingWater(false));
        this.speed = speed;
        this.item = item;
        this.shy = shy;
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        if (delay > 0) {
            --delay;
            return false;
        }
        player = agent.host().worldObj.getClosestPlayerToEntity(agent.host(), 10.0D);
        if (player == null) {
            return false;
        }
        ItemStack held = player.getCurrentEquippedItem();
        return held != null && held.getItem() == item;
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        if (shy && agent.host()
            .getDistanceSqToEntity(player) < 36.0D) {
            if (player.getDistanceSq(lastX, lastY, lastZ) > 0.010000000000000002D) {
                return false;
            }
            if (Math.abs(player.rotationPitch - lastPitch) > 5.0D || Math.abs(player.rotationYaw - lastYaw) > 5.0D) {
                return false;
            }
        } else {
            lastX = player.posX;
            lastY = player.posY;
            lastZ = player.posZ;
        }
        lastPitch = player.rotationPitch;
        lastYaw = player.rotationYaw;
        return canStart(agent);
    }

    @Override
    protected void onStart(Agent<E> agent) {
        lastX = player.posX;
        lastY = player.posY;
        lastZ = player.posZ;
        running = true;
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        player = null;
        delay = 100;
        running = false;
        super.onHalt(agent);
    }

    /** Whether the mob follows a player now; ocelots sneak while it does. */
    public boolean isTempted() {
        return running;
    }

    @Override
    protected void update(Agent<E> agent) {
        E entity = agent.host();
        request(
            agent,
            Walker.LOOK,
            Look.at(player.posX, player.posY + player.getEyeHeight(), player.posZ)
                .withRates(30.0F, entity.getVerticalFaceSpeed()));
        if (entity.getDistanceSqToEntity(player) < 6.25D) {
            mover.clear();
        } else {
            mover.tryMoveTo(agent, path(), player, speed);
            walk(agent);
        }
    }
}
