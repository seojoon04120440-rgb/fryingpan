package com.kinetic_ripper.client.render;

import com.kinetic_ripper.client.ClientRipperState;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** 고속 기동 중에 플레이어의 그 순간 자세를 찍어 두었다가 반투명 잔상으로 그린다. */
public class AfterimageFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	private static final float LIFE = 8f;
	private static final List<Ghost> GHOSTS = new ArrayList<>();
	/** 이번 프레임의 카메라 회전을 되돌리는 행렬. */
	private static final Matrix4f INVERSE_VIEW = new Matrix4f();

	private record Ghost(int playerId, PlayerEntityModel<AbstractClientPlayerEntity> model, Identifier skin, Matrix4f position, Matrix3f normal,
			Vec3d camera, List<ModelTransform> parts, float born, boolean hot) {
	}

	public AfterimageFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	private static List<ModelPart> parts(PlayerEntityModel<?> model) {
		return List.of(model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
			float tickDelta, float animationProgress, float headYaw, float headPitch) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientRipperState state = ClientRipperState.of(player);
		// 인벤토리 화면의 인형까지 찍히지 않게 한다
		if (state.ghostTicks <= 0 || client.currentScreen != null || player.isInvisible()) {
			return;
		}
		float now = ClientRipperState.now();
		for (Ghost ghost : GHOSTS) {
			if (ghost.playerId == player.getId() && now - ghost.born < 1.6f) {
				return;
			}
		}
		PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
		List<ModelTransform> transforms = new ArrayList<>();
		for (ModelPart part : parts(model)) {
			transforms.add(part.getTransform());
		}
		GHOSTS.add(new Ghost(player.getId(), model, player.getSkinTexture(), new Matrix4f(INVERSE_VIEW).mul(matrices.peek().getPositionMatrix()),
				new Matrix3f(INVERSE_VIEW).mul(matrices.peek().getNormalMatrix()), client.gameRenderer.getCamera().getPos(), transforms, now, state.overdrive > 0));
	}

	public static void captureView(WorldRenderContext context) {
		context.matrixStack().peek().getPositionMatrix().invert(INVERSE_VIEW);
	}

	public static void clear() {
		GHOSTS.clear();
	}

	public static void renderGhosts(VertexConsumerProvider.Immediate consumers, Vec3d camera, Matrix4f view) {
		if (GHOSTS.isEmpty()) {
			return;
		}
		float now = ClientRipperState.now();
		GHOSTS.removeIf(ghost -> now - ghost.born > LIFE || now < ghost.born);
		for (Ghost ghost : GHOSTS) {
			float age = now - ghost.born;
			if (age < 0.8f) {
				continue; // 본체와 겹쳐 번쩍이지 않게 조금 늦게 나타난다
			}
			float alpha = 0.42f * (1f - age / LIFE);
			Vec3d shift = ghost.camera.subtract(camera);
			// 찍을 때의 카메라 위치 기준이므로 카메라가 움직인 만큼 옮기고, 지금의 카메라 회전을 곱한다
			MatrixStack matrices = new MatrixStack();
			matrices.peek().getPositionMatrix().set(view).translate((float) shift.x, (float) shift.y, (float) shift.z).mul(ghost.position);
			matrices.peek().getNormalMatrix().set(new Matrix3f(view)).mul(ghost.normal);
			RenderLayer layer = RenderLayer.getEntityTranslucent(ghost.skin);
			VertexConsumer out = consumers.getBuffer(layer);
			List<ModelPart> parts = parts(ghost.model);
			for (int i = 0; i < parts.size(); i++) {
				ModelPart part = parts.get(i);
				ModelTransform saved = part.getTransform();
				boolean visible = part.visible;
				part.setTransform(ghost.parts.get(i));
				part.visible = true;
				part.render(matrices, out, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV,
						1f, ghost.hot ? 0.5f : 0.78f, ghost.hot ? 0.2f : 0.42f, alpha);
				part.setTransform(saved);
				part.visible = visible;
			}
			consumers.draw(layer);
		}
	}
}
