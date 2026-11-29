package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.entity.nav.NavProfile;

/** The target goals of tamed pets. */
public final class OwnerTargets {

    private OwnerTargets() {}

    /** {@code EntityAIOwnerHurtByTarget}: targets whoever hurt the owner. */
    public static class HurtByOwnersAttacker<E extends EntityTameable> extends TargetGoal<E> {

        private EntityLivingBase attacker;
        private int lastRevenge;

        public HurtByOwnersAttacker(String path, NavProfile nav) {
            super(path, nav, false, false);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E pet = agent.host();
            EntityLivingBase owner = pet.isTamed() ? pet.getOwner() : null;
            if (owner == null) {
                return false;
            }
            attacker = owner.getAITarget();
            return owner.func_142015_aE() != lastRevenge && isSuitableTarget(agent, attacker, false)
                && pet.func_142018_a(attacker, owner);
        }

        @Override
        protected void onStart(Agent<E> agent) {
            E pet = agent.host();
            pet.setAttackTarget(attacker);
            EntityLivingBase owner = pet.getOwner();
            if (owner != null) {
                lastRevenge = owner.func_142015_aE();
            }
            super.onStart(agent);
        }
    }

    /** {@code EntityAIOwnerHurtTarget}: targets whatever the owner last attacked. */
    public static class OwnersTarget<E extends EntityTameable> extends TargetGoal<E> {

        private EntityLivingBase target;
        private int lastAttack;

        public OwnersTarget(String path, NavProfile nav) {
            super(path, nav, false, false);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            E pet = agent.host();
            EntityLivingBase owner = pet.isTamed() ? pet.getOwner() : null;
            if (owner == null) {
                return false;
            }
            target = owner.getLastAttacker();
            return owner.getLastAttackerTime() != lastAttack && isSuitableTarget(agent, target, false)
                && pet.func_142018_a(target, owner);
        }

        @Override
        protected void onStart(Agent<E> agent) {
            E pet = agent.host();
            pet.setAttackTarget(target);
            EntityLivingBase owner = pet.getOwner();
            if (owner != null) {
                lastAttack = owner.getLastAttackerTime();
            }
            super.onStart(agent);
        }
    }

    /** {@code EntityAITargetNonTamed}: hunts a class of prey only while untamed. */
    public static class NonTamed<E extends EntityTameable> extends NearestAttackableTarget<E> {

        public NonTamed(String path, NavProfile nav, Class<?> prey, int chance, boolean checkSight) {
            super(path, nav, prey, chance, checkSight);
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            return !agent.host()
                .isTamed() && super.canStart(agent);
        }
    }
}
