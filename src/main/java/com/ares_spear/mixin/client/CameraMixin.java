package com.ares_spear.mixin.client;

import com.ares_spear.client.CameraShake;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Impact camera shake (lightning, slam, roar, claim, ascension). Visual only, the aim is untouched. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"))
    private void ares$shake(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickDelta,
                            CallbackInfo ci) {
        float y = CameraShake.yaw(tickDelta);
        float p = CameraShake.pitch(tickDelta);
        if (y != 0 || p != 0) setRotation(getYaw() + y, getPitch() + p);
    }
}
