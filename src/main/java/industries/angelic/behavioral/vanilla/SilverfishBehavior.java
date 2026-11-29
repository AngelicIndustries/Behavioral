package industries.angelic.behavioral.vanilla;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSilverfish;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.init.Blocks;
import net.minecraft.util.Facing;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import org.apache.commons.lang3.tuple.ImmutablePair;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityCreature;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntitySilverfish;
import industries.angelic.behavioral.vanilla.ai.CreatureOldAi;

/**
 * The vanilla silverfish's old AI on Behavioral: it hunts players within 8 blocks; a second after it is hurt it
 * wakes the silverfish hidden in stone within 10 blocks; and with nothing to hunt and nowhere to go it slips into
 * the stone next to it, or else strolls. Unlike vanilla, it keeps a target within biting reach when its path ends.
 */
public final class SilverfishBehavior {

    /** Vanilla old-AI paths: through open doors, 16 blocks. */
    static final NavProfile NAV = NavProfile.of(Ground.walker())
        .withRange(16);

    public static final Behavior<EntitySilverfish> BEHAVIOR = Behavior
        .builder(Nodes.<EntitySilverfish>action("oldAi", OldAi::new))
        .walk(WalkProfile.VANILLA)
        .build();

    private SilverfishBehavior() {}

    private static final class OldAi extends CreatureOldAi<EntitySilverfish> {

        OldAi(String path) {
            super(path, NAV);
        }

        @Override
        protected Status onTick(Agent<EntitySilverfish> agent) {
            Status status = super.onTick(agent);
            EntitySilverfish silverfish = agent.host();
            AccessorEntitySilverfish calling = (AccessorEntitySilverfish) silverfish;
            int cooldown = calling.behavioral$getAllySummonCooldown();
            if (cooldown > 0) {
                calling.behavioral$setAllySummonCooldown(--cooldown);
                if (cooldown == 0) {
                    wakeFriends(silverfish);
                }
            }
            AccessorEntityCreature creature = (AccessorEntityCreature) silverfish;
            if (creature.behavioral$getEntityToAttack() == null && !hasPath()) {
                if (!hide(silverfish)) {
                    stroll(agent);
                }
            } else if (creature.behavioral$getEntityToAttack() != null && !hasPath()
                && creature.behavioral$getEntityToAttack()
                    .getDistanceToEntity(silverfish) > 2.0F) {
                        // Vanilla gives up on a target without a path. Its paths to a target it is touching end at
                        // once,
                        // so here one within biting reach is kept rather than dropped and found again every tick.
                        creature.behavioral$setEntityToAttack(null);
                    }
            return status;
        }

        /** Breaks infested blocks within 10 blocks, nearest rows first, each releasing a silverfish; may stop early. */
        private static void wakeFriends(EntitySilverfish silverfish) {
            World world = silverfish.worldObj;
            int x = MathHelper.floor_double(silverfish.posX);
            int y = MathHelper.floor_double(silverfish.posY);
            int z = MathHelper.floor_double(silverfish.posZ);
            boolean done = false;
            for (int dy = 0; !done && dy <= 5 && dy >= -5; dy = dy <= 0 ? 1 - dy : 0 - dy) {
                for (int dx = 0; !done && dx <= 10 && dx >= -10; dx = dx <= 0 ? 1 - dx : 0 - dx) {
                    for (int dz = 0; !done && dz <= 10 && dz >= -10; dz = dz <= 0 ? 1 - dz : 0 - dz) {
                        if (world.getBlock(x + dx, y + dy, z + dz) != Blocks.monster_egg) {
                            continue;
                        }
                        if (!world.getGameRules()
                            .getGameRuleBooleanValue("mobGriefing")) {
                            int meta = world.getBlockMetadata(x + dx, y + dy, z + dz);
                            ImmutablePair<?, ?> plain = BlockSilverfish.func_150197_b(meta);
                            world.setBlock(
                                x + dx,
                                y + dy,
                                z + dz,
                                (Block) plain.getLeft(),
                                (Integer) plain.getRight(),
                                3);
                        } else {
                            world.func_147480_a(x + dx, y + dy, z + dz, false);
                        }
                        Blocks.monster_egg.onBlockDestroyedByPlayer(world, x + dx, y + dy, z + dz, 0);
                        if (silverfish.getRNG()
                            .nextBoolean()) {
                            done = true;
                            break;
                        }
                    }
                }
            }
        }

        /** Slips into a random neighbouring stone block, if it is one a silverfish can hide in. */
        private static boolean hide(EntitySilverfish silverfish) {
            World world = silverfish.worldObj;
            int x = MathHelper.floor_double(silverfish.posX);
            int y = MathHelper.floor_double(silverfish.posY + 0.5D);
            int z = MathHelper.floor_double(silverfish.posZ);
            int side = silverfish.getRNG()
                .nextInt(6);
            int bx = x + Facing.offsetsXForSide[side];
            int by = y + Facing.offsetsYForSide[side];
            int bz = z + Facing.offsetsZForSide[side];
            Block block = world.getBlock(bx, by, bz);
            if (!BlockSilverfish.func_150196_a(block)) {
                return false;
            }
            int meta = world.getBlockMetadata(bx, by, bz);
            world.setBlock(bx, by, bz, Blocks.monster_egg, BlockSilverfish.func_150195_a(block, meta), 3);
            silverfish.spawnExplosionParticle();
            silverfish.setDead();
            return true;
        }
    }
}
