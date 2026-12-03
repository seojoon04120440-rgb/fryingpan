package kr.soundwave.client;

import kr.soundwave.SoundwaveMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/**
 * 3인칭: 기타를 든 사람은 스트랩으로 몸 앞에 기타를 메고 있다 (손에 든 아이템은 그리지 않는다).
 * 스트랩은 저음 쪽 뿔 끝 → 왼쪽 어깨 위 → 등을 가로질러 → 오른쪽 허리 → 바디 아래 끝으로 이어진다.
 * 핫바에만 있고 손에 들지 않았으면 등에 비스듬히 메고 다닌다.
 */
final class GuitarFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	private static final Identifier STRAP = SoundwaveMod.id("textures/entity/guitar_strap.png");
	private static final float STRAP_WIDTH = 1.3F;
	private static ItemStack display;

	GuitarFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	private static boolean onHotbar(PlayerEntity player) {
		for (int i = 0; i < PlayerInventory.getHotbarSize(); i++) {
			if (player.getInventory().getStack(i).isOf(SoundwaveMod.DISTORTION_GUITAR)) {
				return true;
			}
		}
		return player.getOffHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state.invisible || client.world == null || !(client.world.getEntityById(state.id) instanceof PlayerEntity player)
				|| player.isSpectator()) {
			return;
		}
		boolean worn = player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR);
		if (!worn && !onHotbar(player)) {
			return;
		}
		if (display == null) {
			display = new ItemStack(SoundwaveMod.DISTORTION_GUITAR);
		}
		matrices.push();
		this.getContextModel().body.rotate(matrices);
		Vector3f[] axes = worn ? GuitarPose.wornAxes() : GuitarPose.backAxes();
		Vector3f at = worn ? GuitarPose.WORN_AT : GuitarPose.BACK_AT;
		if (worn) {
			strap(matrices, vertexConsumers, light);
		}
		matrices.push();
		matrices.translate(at.x / 16.0F, at.y / 16.0F, at.z / 16.0F);
		matrices.multiply(GuitarPose.rotation(axes[0], axes[1], axes[2]));
		float k = GuitarPose.WORN_SCALE;
		matrices.scale(k, k, k);
		Vector3f anchor = GuitarPose.ANCHOR;
		matrices.translate((8.0F - anchor.x) / 16.0F, (8.0F - anchor.y) / 16.0F, (8.0F - anchor.z) / 16.0F);
		client.getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, display,
				ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
		matrices.pop();
		matrices.pop();
	}

	/** 검은 나일론 스트랩: 몸 표면을 따라가는 띠 */
	private static void strap(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		Vector3f horn = GuitarPose.worn(GuitarPose.HORN_BUTTON);
		Vector3f tail = GuitarPose.worn(GuitarPose.TAIL_BUTTON);
		// {점, 그 점에서 다음 점까지 띠가 붙는 몸 표면의 바깥 방향}
		Vector3f[] points = {horn, new Vector3f(2.8F, -0.1F, -2.25F), new Vector3f(2.8F, -0.35F, 0.0F),
				new Vector3f(2.8F, -0.1F, 2.25F), new Vector3f(-4.25F, 12.3F, 2.25F), new Vector3f(-4.3F, 13.0F, 0.0F),
				tail};
		Vector3f[] normals = {new Vector3f(0, 0, -1), new Vector3f(0, -1, 0), new Vector3f(0, -1, 0),
				new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0), new Vector3f(-0.7F, 0, -0.7F)};
		VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(STRAP));
		MatrixStack.Entry entry = matrices.peek();
		for (int i = 0; i < normals.length; i++) {
			Vector3f a = points[i];
			Vector3f b = points[i + 1];
			Vector3f n = normals[i];
			Vector3f dir = new Vector3f(b).sub(a);
			if (dir.lengthSquared() < 1.0E-4F) {
				continue;
			}
			Vector3f side = new Vector3f(dir).cross(n);
			if (side.lengthSquared() < 1.0E-6F) {
				continue;
			}
			side.normalize().mul(STRAP_WIDTH / 2.0F);
			Vector3f lift = new Vector3f(n).mul(0.12F);
			Vector3f a0 = new Vector3f(a).add(lift).sub(side);
			Vector3f a1 = new Vector3f(a).add(lift).add(side);
			Vector3f b1 = new Vector3f(b).add(lift).add(side);
			Vector3f b0 = new Vector3f(b).add(lift).sub(side);
			float v1 = Math.min(1.0F, dir.length() / 16.0F + 0.2F);
			vertex(consumer, entry, light, a0, 0.0F, 0.0F, n);
			vertex(consumer, entry, light, a1, 1.0F, 0.0F, n);
			vertex(consumer, entry, light, b1, 1.0F, v1, n);
			vertex(consumer, entry, light, b0, 0.0F, v1, n);
		}
	}

	private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, int light, Vector3f p, float u, float v,
			Vector3f n) {
		consumer.vertex(entry, p.x / 16.0F, p.y / 16.0F, p.z / 16.0F).color(-1).texture(u, v)
				.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, n.x, n.y, n.z);
	}
}
