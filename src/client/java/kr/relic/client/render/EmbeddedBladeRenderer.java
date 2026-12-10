package kr.relic.client.render;

import kr.relic.spawn.EmbeddedBladeEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 바위에 꽂힌 검. 모델 geo/entity/embedded_blade.geo.json, 텍스처 textures/entity/embedded_blade.png
 * (+ _glowmask.png), 애니메이션 animations/entity/embedded_blade.animation.json (idle / struggle / drawn).
 * 블록벤치에서 같은 이름으로 덮어쓰면 바로 바뀐다.
 */
public class EmbeddedBladeRenderer extends GeoEntityRenderer<EmbeddedBladeEntity> {
	public EmbeddedBladeRenderer(EntityRendererFactory.Context context) {
		super(context, new DefaultedEntityGeoModel<>(BladeModels.EMBEDDED));
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
		this.shadowRadius = 0.45F;
	}

	/** 살아 있는 몹이 아니라 몸 방향이 없으므로 엔티티의 yaw 로 돌린다 */
	@Override
	protected void applyRotations(EmbeddedBladeEntity animatable, MatrixStack poseStack, float ageInTicks, float rotationYaw,
			float partialTick, float nativeScale) {
		super.applyRotations(animatable, poseStack, ageInTicks, animatable.getYaw(), partialTick, nativeScale);
	}
}
