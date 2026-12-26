package kr.hwando.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import kr.hwando.combat.HwandoManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
	/** 바닐라가 "막아 냈다"고 판정한 순간. 방패가 닳는 대신 스태미나가 깎인다. */
	@Inject(method = "damageShield", at = @At("HEAD"))
	private void hwando_art$spendOnBlock(float amount, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayerEntity player && HwandoManager.isGuarding(player)) {
			HwandoManager.onBlocked(player, amount);
		}
	}
}
