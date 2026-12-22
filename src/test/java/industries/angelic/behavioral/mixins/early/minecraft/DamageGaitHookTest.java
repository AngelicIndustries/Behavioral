package industries.angelic.behavioral.mixins.early.minecraft;

import static org.junit.Assert.*;

import java.io.InputStream;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public class DamageGaitHookTest {

    @Test
    public void serverDamageWrapsOnlyTheLimbWriteAndDelegates() throws Exception {
        check("MixinLivingDamageGait", "behavioral$damageDoesNotDriveGait", "attackEntityFrom");
    }

    @Test
    public void clientStatusWrapsOnlyTheLimbWriteAndDelegates() throws Exception {
        check("client/MixinLivingDamageGait", "behavioral$damageStatusDoesNotDriveGait", "handleHealthUpdate");
    }

    private void check(String typeName, String methodName, String target) throws Exception {
        ClassNode type = new ClassNode();
        try (InputStream in = getClass()
            .getResourceAsStream("/industries/angelic/behavioral/mixins/early/minecraft/" + typeName + ".class")) {
            assertNotNull(in);
            new ClassReader(in).accept(type, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        for (MethodNode method : type.methods) {
            if (!method.name.equals(methodName)) continue;
            boolean wrapper = false, delegates = false, scoped = false;
            for (AnnotationNode annotation : method.visibleAnnotations) {
                assertFalse(annotation.desc.contains("/Redirect;"));
                if (!annotation.desc.endsWith("/WrapOperation;")) continue;
                wrapper = true;
                assertEquals(1, value(annotation, "require"));
                assertEquals(java.util.Collections.singletonList(target), value(annotation, "method"));
                AnnotationNode at = (AnnotationNode) ((java.util.List<?>) value(annotation, "at")).get(0);
                assertEquals("FIELD", value(at, "value"));
                assertEquals("Lnet/minecraft/entity/EntityLivingBase;limbSwingAmount:F", value(at, "target"));
                assertEquals(Opcodes.PUTFIELD, value(at, "opcode"));
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                delegates |= call.owner.equals("com/llamalad7/mixinextras/injector/wrapoperation/Operation")
                    && call.name.equals("call");
                scoped |= call.owner.equals("industries/angelic/behavioral/entity/MobLocomotion")
                    && call.name.equals("damageLimbAmount");
            }
            assertTrue(wrapper && delegates && scoped);
            return;
        }
        fail("Missing shared hurt/gait hook: " + methodName);
    }

    private Object value(AnnotationNode annotation, String name) {
        int index = annotation.values.indexOf(name);
        assertTrue("Missing annotation value " + name, index >= 0);
        return annotation.values.get(index + 1);
    }
}
