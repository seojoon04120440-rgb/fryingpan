package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KnifeBlockItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/** 3인칭: 반대 손에 나이프 블록, 주로 쓰는 손에 뽑아 든 칼. 다른 손에 아이템이 있으면 블록만 주 손에. */
final class KnifeFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	KnifeFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !player.getMainHandStack().isOf(FryingPanMod.KNIFE_BLOCK)) {
			return;
		}
		HeldItemRenderer renderer = client.getEntityRenderDispatcher().getHeldItemRenderer();
		boolean twoHanded = KnifeClient.twoHanded(player);
		Arm main = player.getMainArm();

		// 블록 (아이템 정의에서 바닐라의 손 위치에는 그리지 않게 해 두었다)
		matrices.push();
		this.hand(twoHanded ? main.getOpposite() : main, matrices);
		matrices.translate(0.0F, 2.5F / 16.0F, 0.5F / 16.0F);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(70.0F));
		matrices.scale(0.5F, 0.5F, 0.5F);
		renderer.renderItem(player, player.getMainHandStack(), ModelTransformationMode.NONE, false, matrices,
				vertexConsumers, light);
		matrices.pop();

		if (twoHanded && KnifeClient.showsKnife(player)) {
			ItemStack knife = KnifeBlockItem.knife(KnifeBlockItem.CHEF_KNIFE);
			matrices.push();
			this.hand(main, matrices);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(75.0F)); // 칼끝이 앞을 향한다.
			matrices.scale(0.55F, 0.55F, 0.55F);
			matrices.translate(0.0F, 0.0F, -5.5F / 16.0F); // 손잡이가 손에 오도록
			renderer.renderItem(player, knife, ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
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
