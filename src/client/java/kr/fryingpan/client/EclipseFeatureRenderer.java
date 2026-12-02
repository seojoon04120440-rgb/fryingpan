package kr.fryingpan.client;

import java.util.List;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.RotationAxis;

/**
 * 3인칭: 백식의 해체도를 든 사람의 왼쪽 허리춤에 칼집을 그린다. 평소에는 칼이 칼집에 든 채(손은 비어 있다),
 * 발도하는 동안에는 빈 칼집만 남는다. 칼집 입이 허리에 오고, 칼끝 쪽은 뒤로 비스듬히 내려간다.
 */
final class EclipseFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	private static ItemStack sheathed;
	private static ItemStack empty;

	EclipseFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	private static ItemStack withModel(int model) {
		ItemStack stack = new ItemStack(FryingPanMod.ECLIPSE_CLEAVER);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of()));
		return stack;
	}

	/** 손에 든 칼의 모습: 0 이면 칼집에 들어 있다. */
	static int look(PlayerEntity player) {
		CustomModelDataComponent data = player.getMainHandStack().get(DataComponentTypes.CUSTOM_MODEL_DATA);
		return data != null && !data.floats().isEmpty() ? (int) data.floats().get(0).floatValue() : 0;
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER)) {
			return;
		}
		if (sheathed == null) {
			sheathed = withModel(20);
			empty = withModel(21);
		}
		matrices.push();
		this.getContextModel().body.rotate(matrices);
		matrices.translate(0.30F, 0.70F, 0.02F);                         // 왼쪽 허리
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(62.0F)); // 칼끝은 뒤로 비스듬히 내려가고 손잡이는 앞으로
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));  // 칼날 면이 몸 바깥을 향하게
		matrices.translate(0.0F, 0.34F, 0.0F);                            // 칼집 입이 허리에 오도록
		client.getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, look(player) == 0 ? sheathed : empty,
				ModelTransformationMode.FIXED, false, matrices, vertexConsumers, light);
		matrices.pop();
	}
}
