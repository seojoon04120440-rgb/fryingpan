package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/** 3인칭: 왼손(반대 손)에 저주인형, 오른손(주로 쓰는 손)에 흑철 압정. 다른 손에 아이템이 있으면 인형만 주 손에. */
final class HexDollFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	HexDollFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)) {
			return;
		}
		HeldItemRenderer renderer = client.getEntityRenderDispatcher().getHeldItemRenderer();
		boolean twoHanded = player.getOffHandStack().isEmpty();
		Arm main = player.getMainArm();
		Arm dollArm = twoHanded ? main.getOpposite() : main;
		float side = dollArm == Arm.LEFT ? 1.0F : -1.0F;

		// 인형: 허리를 뒤에서 쥐고, 얼굴은 압정을 든 손 쪽 앞을 본다. (아이템 정의에서 바닐라의 손 위치에는 그리지 않는다)
		matrices.push();
		this.hand(dollArm, matrices);
		matrices.translate(0.0F, 2.0F / 16.0F, 1.0F / 16.0F);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(24.0F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-50.0F * side));
		matrices.scale(0.6F, 0.6F, 0.6F);
		matrices.translate(0.0F, 2.0F / 16.0F, -1.5F / 16.0F);
		renderer.renderItem(player, player.getMainHandStack(), ModelTransformationMode.NONE, false, matrices,
				vertexConsumers, light);
		matrices.pop();

		if (twoHanded && HexDollClient.holding(player)) {
			matrices.push();
			this.hand(main, matrices);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(75.0F)); // 끝이 앞을 향한다.
			matrices.scale(0.5F, 0.5F, 0.5F);
			matrices.translate(0.0F, 0.0F, -1.5F / 16.0F); // 머리를 손가락으로 쥔다.
			renderer.renderItem(player, HexDollClient.tack(), ModelTransformationMode.NONE, false, matrices,
					vertexConsumers, light);
			matrices.pop();
		}
	}

	/** 바닐라가 손에 든 아이템을 그리는 자리로 옮긴다. */
	private void hand(Arm arm, MatrixStack matrices) {
		this.getContextModel().setArmAngle(arm, matrices);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
		matrices.translate((arm == Arm.LEFT ? -1 : 1) / 16.0F, 0.125F, -0.625F);
	}
}
