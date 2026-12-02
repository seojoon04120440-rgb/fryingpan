package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 머스타드를 연사하거나 전기톱을 가는 동안에는 사용 중 감속이 없다. (전기톱은 서버가 따로 구속을 건다) */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
	@Redirect(method = "tickMovement", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"))
	private boolean fryingpan$runAndGun(ClientPlayerEntity player) {
		return player.isUsingItem() && !player.getActiveItem().isOf(FryingPanMod.SAUCE_BOTTLES)
				&& !player.getActiveItem().isOf(FryingPanMod.ELECTRIC_CHAINSAW);
	}
}
