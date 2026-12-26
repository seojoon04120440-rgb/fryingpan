package com.forearm_saw_gauntlet.client.render;

import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.fx.SawRibbon;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** 1인칭: 카메라 앞에 두 팔과 건틀릿, 그리고 톱니 리본 궤적을 그린다. */
public final class FirstPersonGauntlets {
	private FirstPersonGauntlets() {
	}

	public static void render(AbstractClientPlayerEntity player, float tickDelta, float swing, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		ClientGauntletState state = ClientGauntletState.of(player);
		Anim anim = state.anim();
		float p = state.progress(), open = state.open();
		boolean both = player.getOffHandStack().isEmpty();
		boolean mainLeft = player.getMainArm() == Arm.LEFT;
		matrices.push();
		// 아이템을 바꿔 들 때 아래에서 올라온다
		matrices.translate(0f, equip * -0.6f, 0f);
		// 접힌 채로 치는 맨주먹
		float jab = MathHelper.sin(MathHelper.sqrt(swing) * MathHelper.PI);
		for (int i = 0; i < 2; i++) {
			boolean left = i == 1;
			if (!both && left != mainLeft) {
				continue;
			}
			matrices.push();
			if (left == mainLeft && jab > 0f) {
				matrices.translate((left ? 0.16f : -0.16f) * jab, 0.10f * jab, -0.34f * jab);
			}
			arm(player, state, anim, p, open, left, matrices, consumers, light);
			matrices.pop();
		}
		SawRibbon.firstPerson(state, anim, p, open, both, mainLeft, matrices.peek().getPositionMatrix(), consumers);
		matrices.pop();
	}

	/** 왼팔은 오른팔 자세의 거울이다. */
	public static Matrix4f pose(ClientGauntletState state, Anim anim, float p, float open, boolean left) {
		Matrix4f m = GauntletPainter.toMatrix(ArmPose.matrix(anim, state.leads(left), p, open, left));
		return left ? new Matrix4f().scaling(-1f, 1f, 1f).mul(m).scale(-1f, 1f, 1f) : m;
	}

	private static void arm(AbstractClientPlayerEntity player, ClientGauntletState state, Anim anim, float p, float open, boolean left,
			MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		matrices.push();
		Matrix4f pose = pose(state, anim, p, open, left);
		matrices.multiplyPositionMatrix(pose);
		matrices.peek().getNormalMatrix().mul(new Matrix3f(pose).scale(20f));
		skin(player, left, matrices, consumers, light);
		GauntletPainter.draw(matrices, consumers, open, state.run(), left, false, light, OverlayTexture.DEFAULT_UV);
		matrices.pop();
	}

	/** 플레이어 스킨 팔. 크게 휘두를 때 어깨 끝이 잘려 보이지 않도록 위쪽으로 두 토막을 더 잇는다. */
	private static void skin(AbstractClientPlayerEntity player, boolean left, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		if (player.isInvisible() || !(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer)) {
			return;
		}
		PlayerEntityModel<AbstractClientPlayerEntity> model = renderer.getModel();
		float center = "slim".equals(player.getModel()) ? 0.5f : 1f;
		VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(player.getSkinTexture()));
		for (int i = 0; i < 3; i++) {
			matrices.push();
			matrices.translate(left ? -center : center, i == 1 ? -4f : i == 2 ? -24f : 0f, 0f);
			matrices.scale(16f, i == 1 ? -16f : 16f, 16f);
			part(left ? model.leftArm : model.rightArm, matrices, out, light);
			part(left ? model.leftSleeve : model.rightSleeve, matrices, out, light);
			matrices.pop();
		}
	}

	private static void part(ModelPart part, MatrixStack matrices, VertexConsumer out, int light) {
		ModelTransform saved = part.getTransform();
		boolean visible = part.visible;
		part.setTransform(ModelTransform.NONE);
		part.visible = true;
		part.render(matrices, out, light, OverlayTexture.DEFAULT_UV);
		part.setTransform(saved);
		part.visible = visible;
	}
}
