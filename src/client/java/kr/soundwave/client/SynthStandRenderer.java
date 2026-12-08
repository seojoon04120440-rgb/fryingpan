package kr.soundwave.client;

import kr.soundwave.SynthStandEntity;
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
 * 펼친 스테이지 신디사이저 (SynthStandEntity 자리에 그린다). 모델은 블록 실제 크기 (tools/gen_synth.py):
 * 연주자가 서는 곳 = 모델 (8, 0, STAND_Z), 앞(건반 쪽) = 모델 -Z.
 */
public final class SynthStandRenderer extends EntityRenderer<SynthStandEntity, SynthStandRenderer.State> {
	private static final float STAND_Z = 12.0F;
	private static ItemStack stage;

	public static final class State extends EntityRenderState {
		float yaw;
	}

	public SynthStandRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(SynthStandEntity entity, State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.yaw = entity.getYaw(tickDelta);
	}

	@Override
	protected Box getBoundingBox(SynthStandEntity entity) {
		return entity.getBoundingBox().expand(1.4, 1.0, 1.4).offset(0.0, 0.5, 0.0);
	}

	@Override
	public void render(State state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (stage == null) {
			stage = SynthProps.model(1);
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
