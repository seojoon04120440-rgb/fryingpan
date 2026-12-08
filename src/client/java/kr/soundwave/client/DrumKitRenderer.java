package kr.soundwave.client;

import kr.soundwave.DrumSeatEntity;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * 펼친 드럼 세트 (DrumSeatEntity 자리에 그린다). 모델은 블록 실제 크기 (tools/gen_drums.py):
 * 의자 가운데 = 모델 (8, ·, SEAT_Z), 바닥 = 모델 y 0, 앞(드럼 쪽) = 모델 -Z.
 * 크래시·라이드 심벌은 따로 그려 칠 때마다 흔들린다.
 */
public final class DrumKitRenderer extends EntityRenderer<DrumSeatEntity, DrumKitRenderer.State> {
	// 심벌 가운데 (드럼 모델 좌표, gen_drums.py 의 CRASH, RIDE 와 같다)
	private static final float[] CRASH = {-2.64F, 22.4F, -7.48F};
	private static final float[] RIDE = {21.44F, 20.72F, -6.36F};
	/** 모델에서 의자 가운데 z (gen_drums.SEAT_Z) */
	private static final float SEAT_Z = 11.0F;
	private static ItemStack stand;
	private static ItemStack crash;
	private static ItemStack ride;

	public static final class State extends EntityRenderState {
		float yaw;
		float crashAge = 1000.0F;
		float rideAge = 1000.0F;
	}

	public DrumKitRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(DrumSeatEntity entity, State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.yaw = entity.getYaw(tickDelta);
		state.crashAge = entity.age + tickDelta - entity.crashHit();
		state.rideAge = entity.age + tickDelta - entity.rideHit();
	}

	@Override
	protected Box getBoundingBox(DrumSeatEntity entity) {
		return entity.getBoundingBox().expand(1.7, 1.6, 1.7).offset(0.0, 0.7, 0.0);
	}

	@Override
	public void render(State state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (stand == null) {
			stand = DrumSticks.model(1);
			crash = DrumSticks.model(3);
			ride = DrumSticks.model(4);
		}
		MinecraftClient client = MinecraftClient.getInstance();
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		// 모델 (8, 0, SEAT_Z) 가 의자 자리(엔티티 위치)에 오도록
		matrices.translate(0.0F, 0.5F, (8.0F - SEAT_Z) / 16.0F);
		client.getItemRenderer().renderItem(stand, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
				matrices, vertexConsumers, client.world, 0);
		cymbal(matrices, vertexConsumers, light, crash, CRASH, state.crashAge, 1.0F);
		cymbal(matrices, vertexConsumers, light, ride, RIDE, state.rideAge, 0.7F);
		matrices.pop();
		super.render(state, matrices, vertexConsumers, light);
	}

	/** 친 심벌: 붐 끝을 축으로 앞뒤로 흔들리다 잦아든다. */
	private static void cymbal(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, ItemStack stack,
			float[] at, float age, float strength) {
		MinecraftClient client = MinecraftClient.getInstance();
		matrices.push();
		matrices.translate((at[0] - 8.0F) / 16.0F, (at[1] - 8.0F) / 16.0F, (at[2] - 8.0F) / 16.0F);
		if (age >= 0.0F && age < 40.0F) {
			float swing = 14.0F * strength * (float) Math.exp(-age / 9.0F) * MathHelper.sin(age * 1.15F);
			float wobble = 6.0F * strength * (float) Math.exp(-age / 9.0F) * MathHelper.cos(age * 0.8F);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swing));   // 심벌 가운데를 축으로
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wobble));
		}
		client.getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
				matrices, vertexConsumers, client.world, 0);
		matrices.pop();
	}
}
