package industries.angelic.behavioral.vanilla;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityWither;
import industries.angelic.behavioral.vanilla.ai.ArrowAttack;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/**
 * The vanilla wither on Behavioral. While it gathers strength after being built it does nothing but heal, and blows
 * up when it wakes. Awake, its middle head fights through vanilla's goals (shooting skulls at its target, wandering,
 * looking about), its side heads pick targets of their own among the living that aren't undead and fire on their own
 * timers, it breaks the blocks around it a second after it is hurt, and it slowly heals. Its flight and its armour
 * below half health stay in its mob code; a small mixin keeps that code from turning its body, which its motor does.
 */
public final class WitherBehavior {

    static final NavProfile NAV = NavProfile.WALKER;

    /** Vanilla's {@code attackEntitySelector}: anything living that isn't undead. */
    static final IEntitySelector NOT_UNDEAD = entity -> entity instanceof EntityLivingBase
        && ((EntityLivingBase) entity).getCreatureAttribute() != EnumCreatureAttribute.UNDEAD;

    public static final Behavior<EntityWither> BEHAVIOR = Behavior.builder(
        Nodes.variant(
            "phase",
            agent -> agent.host()
                .func_82212_n() > 0 ? "spawning" : "awake",
            Nodes.<EntityWither>action("spawning", Spawning::new),
            Nodes.parallel(
                "awake",
                VanillaAi.<EntityWither>targetTasks()
                    .add(1, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, false))
                    .add(
                        2,
                        Flags.MOVE,
                        "nearestLiving",
                        p -> new NearestAttackableTarget<>(p, NAV, EntityLiving.class, 0, false, false, NOT_UNDEAD)),
                VanillaAi.<EntityWither>tasks()
                    .add(2, Flags.MOVE | Flags.LOOK, "shoot", p -> new ArrowAttack<>(p, NAV, 1.0D, 40, 40, 20.0F))
                    .add(5, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
                    .add(6, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                    .add(7, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new),
                Nodes.<EntityWither>action("heads", Heads::new))))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private WitherBehavior() {}

    /** Gathering strength: counts down, healing every half second, and explodes when the count runs out. */
    private static final class Spawning extends Task<EntityWither> {

        Spawning(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityWither> agent) {
            EntityWither wither = agent.host();
            int left = wither.func_82212_n() - 1;
            if (left <= 0) {
                wither.worldObj.newExplosion(
                    wither,
                    wither.posX,
                    wither.posY + wither.getEyeHeight(),
                    wither.posZ,
                    7.0F,
                    false,
                    wither.worldObj.getGameRules()
                        .getGameRuleBooleanValue("mobGriefing"));
                wither.worldObj.playBroadcastSound(1013, (int) wither.posX, (int) wither.posY, (int) wither.posZ, 0);
            }
            wither.func_82215_s(left);
            if (wither.ticksExisted % 10 == 0) {
                wither.heal(10.0F);
            }
            return Status.RUNNING;
        }
    }

    /**
     * What vanilla's AI tick adds to the goals once awake: the side heads' targets and shots, the middle head
     * following the attack target, breaking out of blocks after being hurt, slow healing, and turning to where it
     * flies when no goal moves it.
     */
    private static final class Heads extends Task<EntityWither> {

        Heads(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityWither> agent) {
            EntityWither wither = agent.host();
            AccessorEntityWither heads = (AccessorEntityWither) wither;
            int[] cooldowns = heads.behavioral$getHeadCooldowns();
            int[] idle = heads.behavioral$getIdleShots();
            for (int head = 1; head < 3; head++) {
                if (wither.ticksExisted < cooldowns[head - 1]) {
                    continue;
                }
                cooldowns[head - 1] = wither.ticksExisted + 10
                    + wither.getRNG()
                        .nextInt(10);
                EnumDifficulty difficulty = wither.worldObj.difficultySetting;
                if (difficulty == EnumDifficulty.NORMAL || difficulty == EnumDifficulty.HARD) {
                    if (idle[head - 1]++ > 15) {
                        // A head that hasn't fired for a while fires a blue skull somewhere near.
                        heads.behavioral$shootAt(
                            head + 1,
                            MathHelper.getRandomDoubleInRange(wither.getRNG(), wither.posX - 10, wither.posX + 10),
                            MathHelper.getRandomDoubleInRange(wither.getRNG(), wither.posY - 5, wither.posY + 5),
                            MathHelper.getRandomDoubleInRange(wither.getRNG(), wither.posZ - 10, wither.posZ + 10),
                            true);
                        idle[head - 1] = 0;
                    }
                }
                int targetId = wither.getWatchedTargetId(head);
                if (targetId > 0) {
                    Entity target = wither.worldObj.getEntityByID(targetId);
                    if (target != null && target.isEntityAlive()
                        && wither.getDistanceSqToEntity(target) <= 900.0D
                        && wither.canEntityBeSeen(target)) {
                        heads.behavioral$shootAt(head + 1, (EntityLivingBase) target);
                        cooldowns[head - 1] = wither.ticksExisted + 40
                            + wither.getRNG()
                                .nextInt(20);
                        idle[head - 1] = 0;
                    } else {
                        wither.func_82211_c(head, 0);
                    }
                } else {
                    pickTarget(wither, head);
                }
            }
            EntityLivingBase target = wither.getAttackTarget();
            wither.func_82211_c(0, target != null ? target.getEntityId() : 0);
            breakBlocksIfHurt(wither, heads);
            if (wither.ticksExisted % 20 == 0) {
                wither.heal(1.0F);
            }
            // Vanilla turns the body to where it flies; done here as a request any goal's move overrides.
            if (wither.motionX * wither.motionX + wither.motionZ * wither.motionZ > 0.05D) {
                float yaw = (float) Math.toDegrees(Math.atan2(wither.motionZ, wither.motionX)) - 90.0F;
                request(agent, Walker.MOVE, -1, Move.face(yaw));
            }
            return Status.RUNNING;
        }

        /** Up to ten tries at a random visible, living, not undead mob or vulnerable player within 20 blocks. */
        private static void pickTarget(EntityWither wither, int head) {
            List<?> nearby = wither.worldObj.selectEntitiesWithinAABB(
                EntityLivingBase.class,
                wither.boundingBox.expand(20.0D, 8.0D, 20.0D),
                NOT_UNDEAD);
            for (int attempt = 0; attempt < 10 && !nearby.isEmpty(); attempt++) {
                EntityLivingBase candidate = (EntityLivingBase) nearby.get(
                    wither.getRNG()
                        .nextInt(nearby.size()));
                if (candidate != wither && candidate.isEntityAlive() && wither.canEntityBeSeen(candidate)) {
                    if (!(candidate instanceof EntityPlayer)
                        || !((EntityPlayer) candidate).capabilities.disableDamage) {
                        wither.func_82211_c(head, candidate.getEntityId());
                    }
                    return;
                }
                nearby.remove(candidate);
            }
        }

        /** A second after being hurt, breaks every block it may in the column it fills, where griefing is on. */
        private static void breakBlocksIfHurt(EntityWither wither, AccessorEntityWither heads) {
            int counter = heads.behavioral$getBlockBreakCounter();
            if (counter <= 0) {
                return;
            }
            heads.behavioral$setBlockBreakCounter(--counter);
            if (counter != 0 || !wither.worldObj.getGameRules()
                .getGameRuleBooleanValue("mobGriefing")) {
                return;
            }
            int y = MathHelper.floor_double(wither.posY);
            int x = MathHelper.floor_double(wither.posX);
            int z = MathHelper.floor_double(wither.posZ);
            boolean broke = false;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        Block block = wither.worldObj.getBlock(x + dx, y + dy, z + dz);
                        if (!block.isAir(wither.worldObj, x + dx, y + dy, z + dz)
                            && block.canEntityDestroy(wither.worldObj, x + dx, y + dy, z + dz, wither)) {
                            broke = wither.worldObj.func_147480_a(x + dx, y + dy, z + dz, true) || broke;
                        }
                    }
                }
            }
            if (broke) {
                wither.worldObj
                    .playAuxSFXAtEntity(null, 1012, (int) wither.posX, (int) wither.posY, (int) wither.posZ, 0);
            }
        }
    }
}
