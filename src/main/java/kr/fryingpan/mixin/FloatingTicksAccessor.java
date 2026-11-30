package kr.fryingpan.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 집게에 들린 플레이어가 "비행" 으로 오해받아 서버에서 쫓겨나지 않게 한다. */
@Mixin(ServerPlayNetworkHandler.class)
public interface FloatingTicksAccessor {
	@Accessor("floatingTicks")
	void fryingpan$setFloatingTicks(int ticks);
}
