package industries.angelic.behavioral.vanilla;

import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityGhast;

/**
 * The vanilla ghast's old AI on Behavioral: it drifts toward random waypoints with a push every few ticks, faces the
 * nearest player within 64 blocks and, while it sees them, charges a fireball for a second and fires it. The pushes
 * are launches through its steering motor, so the motor stays the only writer of its motion and yaw.
 */
public final class GhastBehavior {

    private static final SteerMotor.Profile FLIGHT = SteerMotor.Profile.FLYER.drifting()
        .withTurnRate(180f);

    public static final Behavior<EntityGhast> BEHAVIOR = Behavior.builder(Nodes.<EntityGhast>action("fly", Fly::new))
        .motor(SteerMotor.of(FLIGHT))
        .build();

    private GhastBehavior() {}

    private static final class Fly extends Task<EntityGhast> {

        private double waypointX;
        private double waypointY;
        private double waypointZ;
        private Entity target;
        private int aggroCooldown;

        Fly(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityGhast> agent) {
            EntityGhast ghast = agent.host();
            Random random = ghast.getRNG();
            if (ghast.worldObj.difficultySetting == EnumDifficulty.PEACEFUL) {
                ghast.setDead();
            }
            ghast.prevAttackCounter = ghast.attackCounter;
            double dx = waypointX - ghast.posX;
            double dy = waypointY - ghast.posY;
            double dz = waypointZ - ghast.posZ;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < 1.0D || distance > 3600.0D) {
                waypointX = ghast.posX + (random.nextFloat() * 2.0F - 1.0F) * 16.0F;
                waypointY = ghast.posY + (random.nextFloat() * 2.0F - 1.0F) * 16.0F;
                waypointZ = ghast.posZ + (random.nextFloat() * 2.0F - 1.0F) * 16.0F;
            }
            double pushX = 0;
            double pushY = 0;
            double pushZ = 0;
            if (ghast.courseChangeCooldown-- <= 0) {
                ghast.courseChangeCooldown += random.nextInt(5) + 2;
                distance = Math.sqrt(distance);
                if (traversable(ghast, distance)) {
                    pushX = dx / distance * 0.1D;
                    pushY = dy / distance * 0.1D;
                    pushZ = dz / distance * 0.1D;
                } else {
                    waypointX = ghast.posX;
                    waypointY = ghast.posY;
                    waypointZ = ghast.posZ;
                }
            }
            if (target != null && target.isDead) {
                target = null;
            }
            if (target == null || aggroCooldown-- <= 0) {
                target = ghast.worldObj.getClosestVulnerablePlayerToEntity(ghast, 100.0D);
                if (target != null) {
                    aggroCooldown = 20;
                }
            }
            float facing = Float.NaN;
            if (target != null && target.getDistanceSqToEntity(ghast) < 64.0D * 64.0D) {
                double tx = target.posX - ghast.posX;
                double ty = target.boundingBox.minY + target.height / 2.0F - (ghast.posY + ghast.height / 2.0F);
                double tz = target.posZ - ghast.posZ;
                facing = -((float) Math.atan2(tx, tz)) * 180.0F / (float) Math.PI;
                if (ghast.canEntityBeSeen(target)) {
                    if (ghast.attackCounter == 10) {
                        ghast.worldObj
                            .playAuxSFXAtEntity(null, 1007, (int) ghast.posX, (int) ghast.posY, (int) ghast.posZ, 0);
                    }
                    ++ghast.attackCounter;
                    if (ghast.attackCounter == 20) {
                        shoot(ghast, tx, ty, tz);
                        ghast.attackCounter = -40;
                    }
                } else if (ghast.attackCounter > 0) {
                    --ghast.attackCounter;
                }
            } else if (ghast.attackCounter > 0) {
                --ghast.attackCounter;
            }
            Move move = Move.launch(ghast.motionX + pushX, ghast.motionY + pushY, ghast.motionZ + pushZ, facing);
            request(agent, Walker.MOVE, move);
            byte charging = (byte) (ghast.attackCounter > 10 ? 1 : 0);
            if (ghast.getDataWatcher()
                .getWatchableObjectByte(16) != charging) {
                ghast.getDataWatcher()
                    .updateObject(16, charging);
            }
            return Status.RUNNING;
        }

        private static void shoot(EntityGhast ghast, double tx, double ty, double tz) {
            ghast.worldObj.playAuxSFXAtEntity(null, 1008, (int) ghast.posX, (int) ghast.posY, (int) ghast.posZ, 0);
            EntityLargeFireball fireball = new EntityLargeFireball(ghast.worldObj, ghast, tx, ty, tz);
            fireball.field_92057_e = ((AccessorEntityGhast) ghast).behavioral$getExplosionStrength();
            Vec3 look = ghast.getLook(1.0F);
            fireball.posX = ghast.posX + look.xCoord * 4.0D;
            fireball.posY = ghast.posY + ghast.height / 2.0F + 0.5D;
            fireball.posZ = ghast.posZ + look.zCoord * 4.0D;
            ghast.worldObj.spawnEntityInWorld(fireball);
        }

        /** Vanilla's {@code isCourseTraversable}: nothing in the way along the line to the waypoint. */
        private boolean traversable(EntityGhast ghast, double distance) {
            double sx = (waypointX - ghast.posX) / distance;
            double sy = (waypointY - ghast.posY) / distance;
            double sz = (waypointZ - ghast.posZ) / distance;
            AxisAlignedBB box = ghast.boundingBox.copy();
            for (int i = 1; i < distance; ++i) {
                box.offset(sx, sy, sz);
                if (!ghast.worldObj.getCollidingBoundingBoxes(ghast, box)
                    .isEmpty()) {
                    return false;
                }
            }
            return true;
        }
    }
}
