package kr.hwando.client.render;

import kr.hwando.client.ClientHwando;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/** 환도를 든 플레이어의 허리에 칼집을 그린다. 납도 중이면 칼까지 꽂혀 있다. */
public final class ScabbardFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	public ScabbardFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player,
			float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
		ItemStack stack = player.getMainHandStack();
		if (!HwandoItem.isHwando(stack) || player.isInvisible()) {
			return;
		}
		matrices.push();
		this.getContextModel().body.rotate(matrices);
		HwandoRenderer.renderOnHip(stack, ClientHwando.INSTANCE.isSheathed(player), player.getMainArm() == Arm.LEFT, matrices, vertexConsumers, light);
		matrices.pop();
	}
}
