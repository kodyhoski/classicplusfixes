package dev.classicplus.fixes.mixin;

import dev.classicplus.fixes.ActivationRange;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void classicplusfixes$activationRange(Entity entity, CallbackInfo ci) {
        if (ActivationRange.shouldSkip((ServerLevel) (Object) this, entity)) {
            // Do what vanilla does for every entity before ticking it, then stop.
            entity.setOldPosAndRot();
            ++entity.tickCount;
            ci.cancel();
        }
    }
}
