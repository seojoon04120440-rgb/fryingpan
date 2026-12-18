package com.ares_spear.mixin.client;

import com.ares_spear.ModItems;
import com.ares_spear.client.AresSpearClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Left click with the spear (when not aiming at a block) is the Extended Thrust instead of a
 * vanilla swing: the thrust hits everything on a 6.5 block line, including what the crosshair is on.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    @Nullable
    public ClientPlayerEntity player;

    @Shadow
    @Nullable
    public HitResult crosshairTarget;

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void ares$thrust(CallbackInfoReturnable<Boolean> cir) {
        if (player == null || player.isSpectator() || !player.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES)) return;
        if (crosshairTarget != null && crosshairTarget.getType() == HitResult.Type.BLOCK) return;
        AresSpearClient.localThrust((MinecraftClient) (Object) this);
        cir.setReturnValue(false);
    }
}
