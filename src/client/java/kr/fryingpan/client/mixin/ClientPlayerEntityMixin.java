package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 머스타드를 연사하는 동안에는 걸음이 느려지지 않는다. */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
	@Redirect(method = "tickMovement", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"))
	private boolean fryingpan$runAndGun(ClientPlayerEntity player) {
		return player.isUsingItem() && !player.getActiveItem().isOf(FryingPanMod.SAUCE_BOTTLES);
	}
}
