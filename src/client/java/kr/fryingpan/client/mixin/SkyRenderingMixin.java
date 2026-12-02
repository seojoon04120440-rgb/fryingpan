package kr.fryingpan.client.mixin;

import kr.fryingpan.client.EclipseSkyClient;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** 백식의 해체도의 개기일식 동안 하늘의 진짜 태양을 개기일식 태양으로 바꿔 그린다. (다른 모드와 겹치면 조용히 건너뛴다) */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
	@ModifyArg(method = "renderSun", require = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/RenderLayer;getCelestial(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"))
	private Identifier fryingpan$eclipseSun(Identifier texture) {
		return EclipseSkyClient.active() ? EclipseSkyClient.SUN : texture;
	}

	@ModifyConstant(method = "renderSun", require = 0, constant = @Constant(floatValue = 30.0F))
	private float fryingpan$eclipseSunSize(float size) {
		return EclipseSkyClient.active() ? size * EclipseSkyClient.scale() : size;
	}
}
