package com.kinetic_ripper.client.render;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.client.ClientRipperState;
import com.kinetic_ripper.item.KineticRipperItem;
import com.kinetic_ripper.item.RipperState;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** 건틀릿 아이템 렌더러. 손에 "들지" 않고 팔뚝에 끼워진 모습으로 그린다. */
public final class RipperGauntletRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
	public static final Identifier TEXTURE = KineticRipperMod.id("textures/entity/kinetic_ripper.png");
	private static final float PX = 1f / 16f;

	@Override
	public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		matrices.push();
		// 모델 JSON 쪽에서 더한 -0.5 를 되돌린다
		matrices.translate(0.5f, 0.5f, 0.5f);
		switch (mode) {
			case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> thirdPerson(stack, mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, matrices, consumers, light, overlay);
			case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> firstPerson(stack, mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, matrices, consumers, light, overlay);
			default -> display(stack, mode, matrices, consumers, light, overlay);
		}
		matrices.pop();
	}

	/** HeldItemFeatureRenderer 가 팔에서 손으로 옮겨 놓은 행렬을 거꾸로 풀어 팔 좌표계로 돌아간다. */
	private static void thirdPerson(ItemStack stack, boolean right, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		matrices.translate(right ? -PX : PX, -0.125f, 0.625f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-180f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
		matrices.scale(PX, PX, PX);
		matrices.translate(right ? -1f : 1f, 0f, 0f);
		if (!right) {
			matrices.scale(-1f, 1f, 1f);
		}
		draw(matrices, consumers, light, overlay, ownerOf(stack), stack);
	}

	private static void firstPerson(ItemStack stack, boolean right, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		AbstractClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (player == null) {
			return;
		}
		ClientRipperState state = ClientRipperState.of(player);
		// 인벤토리 동기화로 스택 객체가 바뀌어도 동작이 끊기지 않게 손 방향으로 판단한다
		if (KineticRipperItem.isHeld(player) && right == (player.getMainArm() == Arm.RIGHT)) {
			RipperPose.applyFirstPerson(matrices, state, right);
		}
		float side = right ? 1f : -1f;
		matrices.translate(0f, 0.10f, -0.26f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(16f * side));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15f));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f - 16f * side));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
		matrices.scale(0.05f, 0.05f, 0.05f);
		matrices.translate(0f, -7f, 0f);
		arm(player, right, matrices, consumers, light);
		if (!right) {
			matrices.scale(-1f, 1f, 1f);
		}
		draw(matrices, consumers, light, overlay, state, stack);
	}

	/** 플레이어 스킨 팔. 팔 중심축이 원점에 오도록 그린다. */
	private static void arm(AbstractClientPlayerEntity player, boolean right, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		if (player.isInvisible() || !(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer)) {
			return;
		}
		PlayerEntityModel<AbstractClientPlayerEntity> model = renderer.getModel();
		boolean slim = "slim".equals(player.getModel());
		matrices.push();
		matrices.scale(16f, 16f, 16f);
		matrices.translate((right ? 1f : -1f) * (slim ? 0.5f : 1f) * PX, 0f, 0f);
		ModelPart skin = right ? model.rightArm : model.leftArm, sleeve = right ? model.rightSleeve : model.leftSleeve;
		// 크게 휘두를 때 어깨 끝이 화면에 잘려 보이지 않도록, 위쪽으로 팔을 두 토막 더 이어 그린다
		for (int i = 0; i < 3; i++) {
			matrices.push();
			if (i == 1) {
				matrices.translate(0f, -4f * PX, 0f);
				matrices.scale(1f, -1f, 1f);
			} else if (i == 2) {
				matrices.translate(0f, -24f * PX, 0f);
			}
			part(skin, matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(player.getSkinTexture())), light);
			part(sleeve, matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(player.getSkinTexture())), light);
			matrices.pop();
		}
		matrices.pop();
	}

	private static void part(ModelPart part, MatrixStack matrices, VertexConsumer vertices, int light) {
		ModelTransform saved = part.getTransform();
		boolean visible = part.visible;
		part.setTransform(ModelTransform.NONE);
		part.visible = true;
		part.render(matrices, vertices, light, OverlayTexture.DEFAULT_UV);
		part.setTransform(saved);
		part.visible = visible;
	}

	private static void display(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		float scale = switch (mode) {
			case GUI -> 1f / 19f;
			case GROUND -> 1f / 34f;
			case HEAD -> 1f / 16f;
			default -> 1f / 21f;
		};
		if (mode == ModelTransformationMode.FIXED) {
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
		}
		if (mode != ModelTransformationMode.GROUND) {
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(22f));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(38f));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-42f));
		}
		matrices.scale(scale, scale, scale);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90f));
		matrices.translate(0f, -8.2f, 1.2f);
		draw(matrices, consumers, light, overlay, null, stack);
	}

	/** 같은 ItemStack 객체를 주 손에 든 플레이어를 찾는다. */
	private static ClientRipperState ownerOf(ItemStack stack) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world != null) {
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (player.getMainHandStack() == stack && KineticRipperItem.isHeld(player)) {
					return ClientRipperState.of(player);
				}
			}
		}
		return null;
	}

	/** 팔 좌표계(픽셀 단위, 원점 = 팔 중심축)에서 건틀릿 전체를 그린다. */
	private static void draw(MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay, ClientRipperState state, ItemStack stack) {
		VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		float delta = MinecraftClient.getInstance().getTickDelta();
		float rpm = state != null ? state.rpm : RipperState.read(stack).rpm;
		float saw = state != null ? state.sawAngle(delta) : 0f;
		float spool = state != null ? state.spoolAngle(delta) : 0f;
		boolean overdrive = state != null && state.overdrive > 0;
		boolean hookOut = state != null && state.hookActive;

		// RPM 60 부터 날이 달아오른다
		float heat = overdrive ? 1f : MathHelper.clamp((rpm - 60f) / 40f, 0f, 1f);
		int hot = MathHelper.packRgb(1f, 1f - 0.38f * heat, 1f - 0.72f * heat);
		int sawLight = heat > 0f ? glow(light, heat) : light;

		quads(RipperMesh.BODY, matrices, out, light, overlay, 0xFFFFFF);
		spun(RipperMesh.MAIN_SAW, RipperMesh.MAIN_SAW_AXLE, 1f, RotationAxis.POSITIVE_X.rotationDegrees(-saw), matrices, out, sawLight, overlay, hot);
		spun(RipperMesh.SIDE_SAW, RipperMesh.SIDE_SAW_AXLE, 1f, RotationAxis.POSITIVE_X.rotationDegrees(saw * 1.6f), matrices, out, sawLight, overlay, hot);
		spun(RipperMesh.SIDE_SAW, RipperMesh.SIDE_SAW_AXLE, -1f, RotationAxis.POSITIVE_X.rotationDegrees(saw * 1.6f + 11f), matrices, out, sawLight, overlay, hot);
		spun(RipperMesh.SPOOL, RipperMesh.SPOOL_AXLE, 1f, RotationAxis.POSITIVE_X.rotationDegrees(spool), matrices, out, light, overlay, 0xFFFFFF);
		// 바늘: 왼쪽 아래(0) → 오른쪽 아래(100)
		float needle = -135f + 270f * rpm / 100f + (rpm > 85f ? MathHelper.sin(ClientRipperState.now() * 4f) * 4f : 0f);
		spun(RipperMesh.NEEDLE, RipperMesh.GAUGE_CENTER, 1f, RotationAxis.POSITIVE_Z.rotationDegrees(needle), matrices, out, light, overlay, 0xFFFFFF);
		if (!hookOut) {
			spun(RipperMesh.HOOK, RipperMesh.HOOK_BASE, 1f, RotationAxis.POSITIVE_Y.rotationDegrees(0f), matrices, out, light, overlay, 0xFFFFFF);
		}
	}

	private static int glow(int light, float heat) {
		int block = Math.max(LightmapTextureManager.getBlockLightCoordinates(light), Math.round(15 * heat));
		return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(light));
	}

	private static void spun(List<RipperMesh.Quad> mesh, float[] axle, float mirrorX, Quaternionf rotation, MatrixStack matrices, VertexConsumer out, int light, int overlay, int color) {
		matrices.push();
		matrices.translate(axle[0] * mirrorX, axle[1], axle[2]);
		matrices.multiply(rotation);
		quads(mesh, matrices, out, light, overlay, color);
		matrices.pop();
	}

	public static void quads(List<RipperMesh.Quad> mesh, MatrixStack matrices, VertexConsumer out, int light, int overlay, int color) {
		Matrix4f pos = matrices.peek().getPositionMatrix();
		Matrix3f normal = matrices.peek().getNormalMatrix();
		int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
		for (RipperMesh.Quad quad : mesh) {
			for (int i = 0; i < 4; i++) {
				out.vertex(pos, quad.pos[i * 3], quad.pos[i * 3 + 1], quad.pos[i * 3 + 2]).color(r, g, b, 255)
						.texture(quad.uv[i * 2], quad.uv[i * 2 + 1]).overlay(overlay).light(light)
						.normal(normal, quad.nx, quad.ny, quad.nz).next();
			}
		}
	}
}
