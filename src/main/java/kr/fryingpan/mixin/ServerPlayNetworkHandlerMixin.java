package kr.fryingpan.mixin;

import kr.fryingpan.FryingPanMod;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 손 바꾸기(F) 요청이 와도 프라이팬은 왼손으로 가지 않는다. */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin {
	@Shadow
	public ServerPlayerEntity player;

	@Inject(method = "onPlayerAction", at = @At("HEAD"), cancellable = true)
	private void fryingpan$noOffhandSwap(PlayerActionC2SPacket packet, CallbackInfo ci) {
		// 네트워크 스레드에서의 첫 호출은 건너뛰고, 서버 스레드에서만 검사한다.
		if (this.player.getServer().isOnThread()
				&& packet.getAction() == PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND
				&& this.player.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)) {
			ci.cancel();
		}
	}
}
