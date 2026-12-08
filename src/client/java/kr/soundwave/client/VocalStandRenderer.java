package kr.soundwave.client;

import kr.soundwave.VocalStandEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;

/**
 * 세운 마이크 스탠드 (VocalStandEntity 자리에 그린다). 모델은 블록 실제 크기 (tools/gen_mic.py):
 * 가수가 서는 곳 = 모델 (8, 0, STAND_Z), 앞(스탠드 쪽) = 모델 -Z. 마이크 머리는 입 바로 앞.
 */
public final class VocalStandRenderer extends EntityRenderer<VocalStandEntity, VocalStandRenderer.State> {
	private static final float STAND_Z = 13.0F;
	private static ItemStack stage;

	public static final class State extends EntityRenderState {
		float yaw;
	}

	public VocalStandRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(VocalStandEntity entity, State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.yaw = entity.getYaw(tickDelta);
	}

	@Override
	protected Box getBoundingBox(VocalStandEntity entity) {
		return entity.getBoundingBox().expand(0.8, 1.6, 0.8).offset(0.0, 0.8, 0.0);
	}

	@Override
	public void render(State state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (stage == null) {
			stage = VocalProps.model(1);
		}
		MinecraftClient client = MinecraftClient.getInstance();
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.translate(0.0F, 0.5F, (8.0F - STAND_Z) / 16.0F);
		client.getItemRenderer().renderItem(stage, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
				matrices, vertexConsumers, client.world, 0);
		matrices.pop();
		super.render(state, matrices, vertexConsumers, light);
	}
}
