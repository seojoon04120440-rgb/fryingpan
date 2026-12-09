package kr.chainsaw.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import kr.chainsaw.client.FormClient;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;

/** 변신한 플레이어는 관절 모델 렌더러로 그린다. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@SuppressWarnings({"unchecked", "rawtypes"})
	@Inject(method = "getRenderer", at = @At("HEAD"), cancellable = true)
	private void chainsawman$form(Entity entity, CallbackInfoReturnable cir) {
		EntityRenderer<?, ?> renderer = FormClient.rendererFor(entity);
		if (renderer != null) {
			cir.setReturnValue(renderer);
		}
	}
}
