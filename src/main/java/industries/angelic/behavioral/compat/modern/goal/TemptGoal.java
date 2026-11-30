package industries.angelic.behavioral.compat.modern.goal;

import java.util.EnumSet;
import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * {@code TemptGoal}: follows the nearest player within 10 blocks holding a tempting item, stopping 2.5 blocks short,
 * and waits 5 seconds after giving up. One that {@code canScare} gives up when a player within 6 blocks moves or
 * turns. Modern's {@code Ingredient} is a predicate on the held stack.
 */
public class TemptGoal<E extends EntityCreature> extends ModernGoal<E> {

    private final double speedModifier;
    private final Predicate<ItemStack> items;
    private final boolean canScare;
    protected EntityPlayer player;
    private double px;
    private double py;
    private double pz;
    private double pRotX;
    private double pRotY;
    private int calmDown;

    public TemptGoal(String path, NavProfile nav, double speedModifier, Predicate<ItemStack> items, boolean canScare) {
        super(path, nav);
        this.speedModifier = speedModifier;
        this.items = items;
        this.canScare = canScare;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Tempted by any of these items. */
    public static Predicate<ItemStack> anyOf(Item... items) {
        return stack -> {
            for (Item item : items) {
                if (stack.getItem() == item) {
                    return true;
                }
            }
            return false;
        };
    }

    @Override
    public boolean canUse() {
        if (calmDown > 0) {
            --calmDown;
            return false;
        }
        player = nearestTemptingPlayer();
        return player != null;
    }

    /** The nearest player within 10 blocks, seen or not, who holds a tempting item. */
    protected EntityPlayer nearestTemptingPlayer() {
        EntityPlayer found = null;
        double best = 100.0D;
        for (Object o : mob.worldObj.playerEntities) {
            EntityPlayer candidate = (EntityPlayer) o;
            double distance = mob.getDistanceSqToEntity(candidate);
            if (distance < best && candidate.isEntityAlive() && shouldFollow(candidate)) {
                best = distance;
                found = candidate;
            }
        }
        return found;
    }

    protected boolean shouldFollow(EntityPlayer candidate) {
        ItemStack held = candidate.getCurrentEquippedItem();
        return held != null && items.test(held);
    }

    @Override
    public boolean canContinueToUse() {
        if (canScare()) {
            if (mob.getDistanceSqToEntity(player) < 36.0D) {
                if (player.getDistanceSq(px, py, pz) > 0.010000000000000002D) {
                    return false;
                }
                if (Math.abs(player.rotationPitch - pRotX) > 5.0D || Math.abs(player.rotationYaw - pRotY) > 5.0D) {
                    return false;
                }
            } else {
                px = player.posX;
                py = player.posY;
                pz = player.posZ;
            }
            pRotX = player.rotationPitch;
            pRotY = player.rotationYaw;
        }
        return canUse();
    }

    protected boolean canScare() {
        return canScare;
    }

    @Override
    public void start() {
        px = player.posX;
        py = player.posY;
        pz = player.posZ;
    }

    @Override
    public void stop() {
        player = null;
        navigation().stop();
        calmDown = reducedTickDelay(100);
    }

    @Override
    public void tick() {
        // Modern's head turn limit of 75 degrees, plus 20.
        lookControl().setLookAt(player, 95.0F, mob.getVerticalFaceSpeed());
        if (mob.getDistanceSqToEntity(player) < 6.25D) {
            navigation().stop();
        } else {
            navigation().moveTo(player, speedModifier);
        }
    }
}
