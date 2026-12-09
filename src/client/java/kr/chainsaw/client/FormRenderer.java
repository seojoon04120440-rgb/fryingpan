package kr.chainsaw.client;

import kr.chainsaw.ChainsawMod;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

/**
 * 변신한 플레이어를 바닐라 6조각 모델 대신 관절 모델(geo/entity/chainsaw_form.geo.json)로 그린다.
 * 모델과 텍스처는 블록벤치에서 바꿔 끼울 수 있다 (같은 뼈 이름 유지).
 */
public final class FormRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayerEntity, FormAnimatable> {
	public FormRenderer(EntityRendererFactory.Context context) {
		super(context, new DefaultedEntityGeoModel<>(ChainsawMod.id("chainsaw_form"), true), FormAnimatable.INSTANCE);
		this.shadowRadius = 0.5F;
	}
}
