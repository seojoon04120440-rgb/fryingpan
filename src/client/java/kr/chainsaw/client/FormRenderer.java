package kr.chainsaw.client;

import kr.chainsaw.ChainsawMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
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

	/**
	 * 1인칭: 내 몸을 머리(와 머리에 붙은 톱·혀)만 숨긴 채 그린다. 내려다보면 몸과 팔 톱이 보이고,
	 * 휘두르면 톱이 시야에 들어온다.
	 */
	void renderFirstPerson(AbstractClientPlayerEntity player, Camera camera, float tickDelta, MatrixStack matrices,
			VertexConsumerProvider consumers) {
		EntityRenderState state = getAndUpdateRenderState(player, tickDelta);
		Vec3d pos = player.getLerpedPos(tickDelta).subtract(camera.getPos());
		int light = MinecraftClient.getInstance().getEntityRenderDispatcher().getLight(player, tickDelta);
		var head = getGeoModel().getBone("head");
		head.ifPresent(bone -> bone.setHidden(true));
		matrices.push();
		matrices.translate(pos.x, pos.y, pos.z);
		try {
			render(state, matrices, consumers, light);
		} finally {
			matrices.pop();
			head.ifPresent(bone -> bone.setHidden(false));
		}
	}
}
