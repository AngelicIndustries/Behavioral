package industries.angelic.behavioral.vanilla;

import java.util.Random;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntitySlime;

/** The slime and magma cube, which hop, and the bat, which flutters about and hangs from ceilings. */
public final class SlimeAndBatBehaviors {

    /** Slimes don't swim; they sink and hop along the bottom. */
    public static final Behavior<EntitySlime> SLIME = Behavior.builder(Nodes.<EntitySlime>action("hop", Hop::new))
        .walk(WalkProfile.VANILLA.sinking())
        .build();

    /** The bat's flight: a change of velocity, yaw and forward input, written as vanilla's bat writes them. */
    public static final Channel<double[]> FLIGHT = Channel.highestPriority("flight", double[].class);

    public static final Behavior<EntityBat> BAT = Behavior.builder(Nodes.<EntityBat>action("flutter", Flutter::new))
        .channel(FLIGHT, bat -> flight -> {
            if (flight == null) {
                return;
            }
            bat.motionX = flight[0];
            bat.motionY = flight[1];
            bat.motionZ = flight[2];
            bat.rotationYaw = (float) flight[3];
            bat.moveForward = (float) flight[4];
        })
        .build();

    private SlimeAndBatBehaviors() {}

    /**
     * {@code EntitySlime.updateEntityActionState}: faces the nearest player within 16 blocks and hops every one to
     * two seconds, three times as often when it has a player to go for, forward by its size and sideways at random.
     */
    private static final class Hop extends Task<EntitySlime> {

        private int jumpDelay;

        Hop(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntitySlime> agent) {
            EntitySlime slime = agent.host();
            AccessorEntitySlime own = (AccessorEntitySlime) slime;
            EntityPlayer player = slime.worldObj.getClosestVulnerablePlayerToEntity(slime, 16.0D);
            float yaw = slime.rotationYaw;
            if (player != null) {
                yaw = (float) (Math.atan2(player.posZ - slime.posZ, player.posX - slime.posX) * 180.0D / Math.PI)
                    - 90.0F;
                request(
                    agent,
                    Walker.LOOK,
                    Look.at(player.posX, player.posY + player.getEyeHeight(), player.posZ)
                        .withRates(10.0F, 20.0F));
            }
            double speed = slime.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .getAttributeValue();
            if (slime.onGround && jumpDelay-- <= 0) {
                jumpDelay = own.behavioral$getJumpDelay();
                if (player != null) {
                    jumpDelay /= 3;
                }
                if (own.behavioral$makesSoundOnJump()) {
                    slime.playSound(
                        own.behavioral$getJumpSound(),
                        own.behavioral$getSoundVolume(),
                        ((slime.getRNG()
                            .nextFloat()
                            - slime.getRNG()
                                .nextFloat())
                            * 0.2F + 1.0F) * 0.8F);
                }
                float strafe = 1.0F - slime.getRNG()
                    .nextFloat() * 2.0F;
                float forward = slime.getSlimeSize();
                request(
                    agent,
                    Walker.MOVE,
                    Move.heading(yaw, (float) (forward / speed))
                        .strafing((float) (strafe / speed))
                        .jumping());
            } else if (slime.onGround) {
                request(agent, Walker.MOVE, Move.face(yaw));
            } else {
                // In the air the hop's inputs carry on, as vanilla leaves them set until landing.
                request(
                    agent,
                    Walker.MOVE,
                    Move.heading(yaw, (float) (slime.moveForward / speed))
                        .strafing((float) (slime.moveStrafing / speed)));
            }
            return Status.RUNNING;
        }
    }

    /**
     * {@code EntityBat.updateAITasks}: hanging from a ceiling until a player comes within 4 blocks or the ceiling
     * goes, otherwise fluttering toward a random spot nearby and now and then hanging from a ceiling above.
     */
    private static final class Flutter extends Task<EntityBat> {

        private ChunkCoordinates spawnPosition;

        Flutter(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityBat> agent) {
            EntityBat bat = agent.host();
            Random random = bat.getRNG();
            int x = MathHelper.floor_double(bat.posX);
            int z = MathHelper.floor_double(bat.posZ);
            if (bat.getIsBatHanging()) {
                if (!bat.worldObj.getBlock(x, (int) bat.posY + 1, z)
                    .isNormalCube()) {
                    bat.setIsBatHanging(false);
                    bat.worldObj.playAuxSFXAtEntity(null, 1015, (int) bat.posX, (int) bat.posY, (int) bat.posZ, 0);
                } else {
                    if (random.nextInt(200) == 0) {
                        request(
                            agent,
                            Walker.LOOK,
                            Look.direction(random.nextInt(360), 0f)
                                .withRates(180f, 180f));
                    }
                    if (bat.worldObj.getClosestPlayerToEntity(bat, 4.0D) != null) {
                        bat.setIsBatHanging(false);
                        bat.worldObj.playAuxSFXAtEntity(null, 1015, (int) bat.posX, (int) bat.posY, (int) bat.posZ, 0);
                    }
                }
                return Status.RUNNING;
            }
            if (spawnPosition != null
                && (!bat.worldObj.isAirBlock(spawnPosition.posX, spawnPosition.posY, spawnPosition.posZ)
                    || spawnPosition.posY < 1)) {
                spawnPosition = null;
            }
            if (spawnPosition == null || random.nextInt(30) == 0
                || spawnPosition.getDistanceSquared((int) bat.posX, (int) bat.posY, (int) bat.posZ) < 4.0F) {
                spawnPosition = new ChunkCoordinates(
                    (int) bat.posX + random.nextInt(7) - random.nextInt(7),
                    (int) bat.posY + random.nextInt(6) - 2,
                    (int) bat.posZ + random.nextInt(7) - random.nextInt(7));
            }
            double dx = spawnPosition.posX + 0.5D - bat.posX;
            double dy = spawnPosition.posY + 0.1D - bat.posY;
            double dz = spawnPosition.posZ + 0.5D - bat.posZ;
            double mx = bat.motionX + (Math.signum(dx) * 0.5D - bat.motionX) * 0.10000000149011612D;
            double my = bat.motionY + (Math.signum(dy) * 0.699999988079071D - bat.motionY) * 0.10000000149011612D;
            double mz = bat.motionZ + (Math.signum(dz) * 0.5D - bat.motionZ) * 0.10000000149011612D;
            float heading = (float) (Math.atan2(mz, mx) * 180.0D / Math.PI) - 90.0F;
            float yaw = bat.rotationYaw + MathHelper.wrapAngleTo180_float(heading - bat.rotationYaw);
            request(agent, FLIGHT, new double[] { mx, my, mz, yaw, 0.5 });
            if (random.nextInt(100) == 0 && bat.worldObj.getBlock(x, (int) bat.posY + 1, z)
                .isNormalCube()) {
                bat.setIsBatHanging(true);
            }
            return Status.RUNNING;
        }
    }
}
