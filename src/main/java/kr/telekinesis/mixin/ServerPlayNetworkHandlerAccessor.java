package kr.telekinesis.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 붙잡혀 떠 있는 플레이어가 "비행" 으로 추방되지 않게 공중 체류 틱을 초기화. */
@Mixin(ServerPlayNetworkHandler.class)
public interface ServerPlayNetworkHandlerAccessor {
	@Accessor("floatingTicks")
	void telekinesis$setFloatingTicks(int ticks);
}
