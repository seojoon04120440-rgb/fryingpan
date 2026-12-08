package kr.soundwave.client;

import kr.soundwave.DjStandEntity;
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
 * 펼친 DJ 컨트롤러 + 스탠드 + 노트북 (DjStandEntity 자리에 그린다). 모델은 블록 실제 크기 (tools/gen_dj.py):
 * 연주자가 서는 곳 = 모델 (8, 0, STAND_Z), 앞(컨트롤러 쪽) = 모델 -Z. 두 조그 플래터는 따로 그려 천천히 돌린다
 * (서로 반대 방향, 33⅓rpm 쯤).
 */
public final class DjDeckRenderer extends EntityRenderer<DjStandEntity, DjDeckRenderer.State> {
	private static final float STAND_Z = 13.0F;
	private static final float DECK_TOP = 13.4F;
	private static final float[][] JOGS = {{1.4F, 4.3F}, {14.6F, 4.3F}};
	private static ItemStack deck;
	private static ItemStack platter;

	public static final class State extends EntityRenderState {
		float yaw;
		float spin;
	}

	public DjDeckRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0.0F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(DjStandEntity entity, State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.yaw = entity.getYaw(tickDelta);
		state.spin = (entity.age + tickDelta) * 10.0F;
	}

	@Override
	protected Box getBoundingBox(DjStandEntity entity) {
		return entity.getBoundingBox().expand(1.4, 1.2, 1.4).offset(0.0, 0.6, 0.0);
	}

	@Override
	public void render(State state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (deck == null) {
			deck = DjProps.model(1);
			platter = DjProps.model(3);
		}
		MinecraftClient client = MinecraftClient.getInstance();
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.translate(0.0F, 0.5F, (8.0F - STAND_Z) / 16.0F);
		client.getItemRenderer().renderItem(deck, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
				matrices, vertexConsumers, client.world, 0);
		for (int i = 0; i < JOGS.length; i++) {
			matrices.push();
			matrices.translate((JOGS[i][0] - 8.0F) / 16.0F, (DECK_TOP + 0.3F) / 16.0F, (JOGS[i][1] - 8.0F) / 16.0F);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i == 0 ? state.spin : -state.spin));
			client.getItemRenderer().renderItem(platter, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
					matrices, vertexConsumers, client.world, 0);
			matrices.pop();
		}
		matrices.pop();
		super.render(state, matrices, vertexConsumers, light);
	}
}
