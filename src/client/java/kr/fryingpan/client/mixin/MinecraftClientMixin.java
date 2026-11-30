package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 고무장갑은 연타 무기라서, 헛친 뒤에 클릭이 잠시 막히는 시간을 없앤다. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Shadow
	protected int attackCooldown;

	@Shadow
	@Nullable
	public ClientPlayerEntity player;

	@Inject(method = "doAttack", at = @At("RETURN"))
	private void fryingpan$noMissDelay(CallbackInfoReturnable<Boolean> cir) {
		if (this.player != null && this.player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
			this.attackCooldown = 0;
		}
	}
}
