package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/** 3인칭: 오른손에 머스타드, 왼손에 케첩을 쥐여 준다. */
final class SauceFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	SauceFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !player.getMainHandStack().isOf(FryingPanMod.SAUCE_BOTTLES)) {
			return;
		}
		ItemStack shown = SauceClient.handStack(player.getMainHandStack());
		for (Arm arm : Arm.values()) {
			// 주로 쓰는 손이 아닌 쪽에 다른 아이템이 있으면 그쪽은 비워 둔다.
			if (arm != player.getMainArm() && !player.getOffHandStack().isEmpty()) {
				continue;
			}
			boolean left = arm == Arm.LEFT;
			matrices.push();
			this.getContextModel().setArmAngle(arm, matrices);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
			matrices.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
			SauceClient.deform(matrices, SauceClient.squeeze(state.id, left));
			client.getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, shown,
					left ? ModelTransformationMode.THIRD_PERSON_LEFT_HAND : ModelTransformationMode.THIRD_PERSON_RIGHT_HAND,
					left, matrices, vertexConsumers, light);
			matrices.pop();
		}
	}
}
