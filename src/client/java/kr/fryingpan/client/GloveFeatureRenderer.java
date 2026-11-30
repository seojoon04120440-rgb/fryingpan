package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;

/** 3인칭: 팔꿈치까지 올라오는 고무장갑을 양팔에 씌운다. */
final class GloveFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	GloveFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null
				|| !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| !player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
			return;
		}
		boolean slim = state.skinTextures.model() == SkinTextures.Model.SLIM;
		float bulk = state.equippedChestStack.isEmpty() ? 1.0F : 1.28F;
		VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(GloveRenderer.TEXTURE));
		int overlay = LivingEntityRenderer.getOverlay(state, 0.0F);
		for (boolean right : new boolean[] {true, false}) {
			ModelPart arm = right ? this.getContextModel().rightArm : this.getContextModel().leftArm;
			matrices.push();
			arm.rotate(matrices);
			GloveRenderer.drawGlove(matrices, consumer, light, overlay, right, slim, bulk);
			matrices.pop();
		}
	}
}
