package kr.gravityvector.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 벽/천장에 서 있거나 특이점에 붙잡힌 플레이어가 "비행" 으로 추방되지 않게. */
@Mixin(ServerPlayNetworkHandler.class)
public interface ServerPlayNetworkHandlerAccessor {
	@Accessor("floatingTicks")
	void gravityvector$setFloatingTicks(int ticks);
}
