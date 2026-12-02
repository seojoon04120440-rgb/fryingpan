package kr.fryingpan.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/** 3인칭: 카빙 나이프를 든 사람의 반대 손에 연마봉을 그린다. (바닐라는 비어 있는 반대 손에 아무것도 그리지 않는다) */
final class CarverFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	CarverFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !CarverClient.twoHanded(player)) {
			return;
		}
		Arm arm = player.getMainArm().getOpposite();
		matrices.push();
		this.getContextModel().setArmAngle(arm, matrices);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
		matrices.translate((arm == Arm.LEFT ? -1 : 1) / 16.0F, 0.125F, -0.625F);
		client.getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, CarverClient.rodStack(player),
				arm == Arm.LEFT ? ModelTransformationMode.THIRD_PERSON_LEFT_HAND : ModelTransformationMode.THIRD_PERSON_RIGHT_HAND,
				arm == Arm.LEFT, matrices, vertexConsumers, light);
		matrices.pop();
	}
}
