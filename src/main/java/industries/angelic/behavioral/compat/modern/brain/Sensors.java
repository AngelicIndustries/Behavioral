package industries.angelic.behavioral.compat.modern.brain;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.Agent;

/** The common modern sensors, each scanning once a second like vanilla's. */
public final class Sensors {

    private Sensors() {}

    /** {@code NearestLivingEntitySensor}: living entities within 16 blocks, nearest first. */
    public static <E extends EntityLiving> ModernBrain.Sensor<E> nearestLivingEntities() {
        return new ModernBrain.Sensor<E>(20) {

            @Override
            protected void scan(Agent<E> agent) {
                E mob = agent.host();
                List<EntityLivingBase> found = new ArrayList<>();
                for (Object o : mob.worldObj
                    .getEntitiesWithinAABB(EntityLivingBase.class, mob.boundingBox.expand(16.0D, 16.0D, 16.0D))) {
                    if (o != mob && ((EntityLivingBase) o).isEntityAlive()) {
                        found.add((EntityLivingBase) o);
                    }
                }
                found.sort((a, b) -> Double.compare(mob.getDistanceSqToEntity(a), mob.getDistanceSqToEntity(b)));
                agent.memory()
                    .set(Memories.NEAREST_LIVING_ENTITIES, found);
            }
        };
    }

    /** {@code PlayerSensor}: the nearest player within 16 blocks that the mob can see. */
    public static <E extends EntityLiving> ModernBrain.Sensor<E> nearestVisiblePlayer() {
        return new ModernBrain.Sensor<E>(20) {

            @Override
            protected void scan(Agent<E> agent) {
                E mob = agent.host();
                EntityPlayer nearest = null;
                double best = 16.0D * 16.0D;
                for (Object o : mob.worldObj.playerEntities) {
                    EntityPlayer player = (EntityPlayer) o;
                    double distance = mob.getDistanceSqToEntity(player);
                    if (player.isEntityAlive() && distance < best
                        && mob.getEntitySenses()
                            .canSee(player)) {
                        best = distance;
                        nearest = player;
                    }
                }
                agent.memory()
                    .set(Memories.NEAREST_VISIBLE_PLAYER, nearest);
            }
        };
    }

    /** {@code HurtBySensor}: who hurt the mob, for as long as it holds a grudge (vanilla's five seconds). */
    public static <E extends EntityLiving> ModernBrain.Sensor<E> hurtBy() {
        return new ModernBrain.Sensor<E>(20) {

            @Override
            protected void scan(Agent<E> agent) {
                agent.memory()
                    .set(
                        Memories.HURT_BY_ENTITY,
                        agent.host()
                            .getAITarget());
            }
        };
    }
}
