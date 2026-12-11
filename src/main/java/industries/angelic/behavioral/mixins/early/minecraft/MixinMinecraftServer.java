package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import industries.angelic.behavioral.gametest.GameTestRunner;

/**
 * Lets a headless game test run tick as fast as the machine does rather than twenty times a second: the server's
 * loop is told 51 ms have passed each time round, so it ticks once, and doesn't sleep. A test counts ticks, never
 * seconds, so it runs the same, only sooner. Loaded only for game test runs; see {@code EarlyMixinLoader}.
 */
@Mixin(value = MinecraftServer.class, priority = 2000)
public abstract class MixinMinecraftServer {

    /** The time the loop was last told, which only goes on, so it never sees time run backwards while warping. */
    @Unique
    private long behavioral$clock;

    // Wrapped, not redirected, and applied late: other mods' redirects of the same calls, as ServerUtilities' tick
    // time, still apply, and these wrap them.
    @WrapOperation(
        method = "run",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getSystemTimeMillis()J"))
    private long behavioral$warpClock(Operation<Long> original) {
        long now = original.call();
        if (!GameTestRunner.warps()) {
            return now;
        }
        behavioral$clock = Math.max(behavioral$clock, now) + 51;
        return behavioral$clock;
    }

    @WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;sleep(J)V"))
    private void behavioral$warpSleep(long millis, Operation<Void> original) {
        if (!GameTestRunner.warps()) {
            original.call(millis);
        }
    }
}
