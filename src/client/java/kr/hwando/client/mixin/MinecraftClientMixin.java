package kr.hwando.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import kr.hwando.client.ClientHwando;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Shadow
	public ClientPlayerEntity player;
	@Shadow
	public HitResult crosshairTarget;
	@Shadow
	protected int attackCooldown;

	/** 좌클릭 순간: 발도하고 베기 동작을 시작한다. 탈진했거나 아직 베는 중이면 막는다. */
	@Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
	private void hwando_art$attack(CallbackInfoReturnable<Boolean> cir) {
		if (this.player == null || this.crosshairTarget == null || this.attackCooldown > 0 || this.player.isRiding()
				|| !HwandoItem.isHwando(this.player.getMainHandStack())) {
			return;
		}
		if (!ClientHwando.INSTANCE.onAttack((MinecraftClient) (Object) this, this.crosshairTarget)) {
			cir.setReturnValue(false);
		}
	}
}
