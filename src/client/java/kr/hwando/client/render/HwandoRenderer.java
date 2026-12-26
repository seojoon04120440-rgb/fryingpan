package kr.hwando.client.render;

import kr.hwando.HwandoArt;
import kr.hwando.client.ClientHwando;
import kr.hwando.combat.HwandoManager;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 곡면 메시를 실제로 그리는 곳. 1인칭 손, 3인칭 손, 허리춤이 모두 여기를 거친다. */
public final class HwandoRenderer {
	private static final Identifier TEXTURE = HwandoArt.id("textures/entity/hwando.png");

	private static final int TRAIL_STEPS = 10;
	private static final float TRAIL_TICKS = 0.26F;

	private HwandoRenderer() {
	}

	// ------------------------------------------------------------------ 1인칭

	public static void renderFirstPerson(AbstractClientPlayerEntity player, float tickDelta, ItemStack stack, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		if (player.isUsingSpyglass()) {
			return;
		}
		HwandoPose.Input in = FirstPersonAnimator.INSTANCE.sample(tickDelta);
		if (!HwandoItem.isHwando(player.getMainHandStack())) {
			// 다른 것으로 바꾸는 중에는 바닐라가 내리는 만큼 내린다.
			in.lowered = Math.max(in.lowered, equipProgress);
		}

		boolean left = player.getMainArm() == Arm.LEFT;
		Matrix4f root = left ? new Matrix4f().scaling(-1.0F, 1.0F, 1.0F) : new Matrix4f();
		Matrix4f sword = HwandoPose.sword(in, new Matrix4f());

		VertexConsumer steel = consumer(consumers, stack);
		draw(HwandoMesh.SWORD, matrices, new Matrix4f(root).mul(sword), steel, light);

		VertexConsumer plain = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		// 끈은 칼이 어떻게 돌든 아래로 늘어진다.
		Vector3f knot = sword.transformPosition(new Vector3f(HwandoMesh.curve(HwandoMesh.POMMEL_Y), HwandoMesh.POMMEL_Y, 0.0F));
		Matrix4f tassel = new Matrix4f(root).translate(knot)
				.rotateZ(FirstPersonAnimator.INSTANCE.tasselZ(tickDelta))
				.rotateX(FirstPersonAnimator.INSTANCE.tasselX(tickDelta))
				.scale(HwandoPose.SCALE);
		draw(HwandoMesh.TASSEL, matrices, tassel, plain, light);
		if (HwandoPose.scabbardVisible(in)) {
			draw(HwandoMesh.SCABBARD, matrices, new Matrix4f(root).mul(HwandoPose.scabbard(in, new Matrix4f())), plain, light);
		}

		if (!player.isInvisible()) {
			renderArm(player, matrices, new Matrix4f(root).mul(HwandoPose.arm(sword, new Matrix4f())), consumers, light, left);
		}
		if (in.slash >= 0) {
			renderTrail(in, root, matrices, consumers);
		}
	}

	private static void renderArm(AbstractClientPlayerEntity player, MatrixStack matrices, Matrix4f model, VertexConsumerProvider consumers,
			int light, boolean left) {
		boolean slim = "slim".equals(player.getModel());
		Identifier skin = player.getSkinTexture();
		draw(HwandoMesh.arm(slim, left, false), matrices, model, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(skin)), light);
		if (player.isPartVisible(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
			draw(HwandoMesh.arm(slim, left, true), matrices, model, consumers.getBuffer(RenderLayer.getEntityTranslucent(skin)), light);
		}
	}

	/** 베는 동안 칼끝이 지나간 자리에 옅은 바람결을 남긴다. */
	private static void renderTrail(HwandoPose.Input in, Matrix4f root, MatrixStack matrices, VertexConsumerProvider consumers) {
		float now = in.slashTime;
		float power = HwandoPose.slashPower(in.slash, now);
		if (power <= 0.01F) {
			return;
		}
		Matrix4f view = new Matrix4f(matrices.peek().getPositionMatrix()).mul(root);
		Vector3f[] tip = new Vector3f[TRAIL_STEPS + 1];
		Vector3f[] mid = new Vector3f[TRAIL_STEPS + 1];
		Matrix4f past = new Matrix4f();
		for (int i = 0; i <= TRAIL_STEPS; i++) {
			in.slashTime = Math.max(0.0F, now - i * TRAIL_TICKS);
			HwandoPose.sword(in, past);
			tip[i] = view.transformPosition(past.transformPosition(new Vector3f(HwandoMesh.curve(16.6F), 16.6F, 0.0F)));
			mid[i] = view.transformPosition(past.transformPosition(new Vector3f(HwandoMesh.curve(8.0F), 8.0F, 0.0F)));
		}
		in.slashTime = now;
		VertexConsumer glow = consumers.getBuffer(RenderLayer.getLightning());
		for (int i = 0; i < TRAIL_STEPS; i++) {
			int a = (int) (95.0F * power * fade(i));
			int b = (int) (95.0F * power * fade(i + 1));
			// 번개 층은 뒷면을 그리지 않으므로 앞뒤로 두 번 낸다.
			trail(glow, tip[i], a);
			trail(glow, tip[i + 1], b);
			trail(glow, mid[i + 1], 0);
			trail(glow, mid[i], 0);
			trail(glow, mid[i], 0);
			trail(glow, mid[i + 1], 0);
			trail(glow, tip[i + 1], b);
			trail(glow, tip[i], a);
		}
	}

	private static float fade(int step) {
		float t = 1.0F - (float) step / TRAIL_STEPS;
		return t * t;
	}

	private static void trail(VertexConsumer glow, Vector3f p, int alpha) {
		glow.vertex(p.x, p.y, p.z).color(188, 200, 218, alpha).next();
	}

	// ------------------------------------------------------------------ 3인칭

	/** 손에 든 모습. 납도한 플레이어는 허리춤에 그리므로 손에는 아무것도 없다. */
	public static void renderInHand(LivingEntity entity, ItemStack stack, boolean leftHanded, MatrixStack matrices,
			VertexConsumerProvider consumers, int light) {
		boolean guard = false;
		if (entity instanceof PlayerEntity player && player.getMainHandStack() == stack) {
			if (ClientHwando.INSTANCE.isSheathed(player)) {
				return;
			}
			guard = HwandoManager.isGuarding(player);
		}
		Matrix4f model = HwandoPose.inHand(guard, new Matrix4f());
		if (leftHanded) {
			model = new Matrix4f().scaling(-1.0F, 1.0F, 1.0F).mul(model);
		}
		draw(HwandoMesh.SWORD, matrices, model, consumer(consumers, stack), light);
		drawTassel(matrices, model, consumers, light);
	}

	/** 허리에 찬 칼집. matrices 는 몸통 좌표계여야 한다. */
	public static void renderOnHip(ItemStack stack, boolean sheathed, boolean mirrored, MatrixStack matrices,
			VertexConsumerProvider consumers, int light) {
		Matrix4f model = HwandoPose.onHip(new Matrix4f());
		if (mirrored) {
			model = new Matrix4f().scaling(-1.0F, 1.0F, 1.0F).mul(model);
		}
		draw(HwandoMesh.SCABBARD, matrices, model, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light);
		if (sheathed) {
			draw(HwandoMesh.SWORD, matrices, model, consumer(consumers, stack), light);
			drawTassel(matrices, model, consumers, light);
		}
	}

	/** 끈은 자루 끝에서 세상의 아래쪽으로 늘어진다. */
	private static void drawTassel(MatrixStack matrices, Matrix4f sword, VertexConsumerProvider consumers, int light) {
		Matrix4f view = new Matrix4f(matrices.peek().getPositionMatrix()).mul(sword);
		Vector3f knot = view.transformPosition(new Vector3f(HwandoMesh.curve(HwandoMesh.POMMEL_Y), HwandoMesh.POMMEL_Y, 0.0F));
		float size = view.transformDirection(new Vector3f(0.0F, 1.0F, 0.0F)).length();
		Vector3f down;
		if (size > 0.5F) {
			// 인벤토리 화면 속 플레이어: 화면 좌표는 아래가 +Y
			down = new Vector3f(0.0F, 1.0F, 0.0F);
		} else {
			Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
			down = new Vector3f(camera.getDiagonalPlane().y(), -camera.getVerticalPlane().y(), camera.getHorizontalPlane().y()).normalize();
		}
		Quaternionf hang = new Quaternionf().rotationTo(0.0F, -1.0F, 0.0F, down.x, down.y, down.z);
		Matrix4f model = new Matrix4f().translationRotateScale(knot.x, knot.y, knot.z, hang.x, hang.y, hang.z, hang.w, size, size, size);
		emit(HwandoMesh.TASSEL, model, new Matrix3f().rotation(hang), consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light);
	}

	// ------------------------------------------------------------------ 메시

	private static VertexConsumer consumer(VertexConsumerProvider consumers, ItemStack stack) {
		return ItemRenderer.getDirectItemGlintConsumer(consumers, RenderLayer.getEntityCutoutNoCull(TEXTURE), true, stack.hasGlint());
	}

	private static void draw(HwandoMesh mesh, MatrixStack matrices, Matrix4f model, VertexConsumer out, int light) {
		MatrixStack.Entry entry = matrices.peek();
		Matrix4f position = new Matrix4f(entry.getPositionMatrix()).mul(model);
		Matrix3f normal = new Matrix3f(entry.getNormalMatrix()).mul(new Matrix3f(model));
		emit(mesh, position, normal, out, light);
	}

	private static void emit(HwandoMesh mesh, Matrix4f position, Matrix3f normal, VertexConsumer out, int light) {
		float[] d = mesh.data();
		Vector3f p = new Vector3f();
		Vector3f n = new Vector3f();
		int count = mesh.vertexCount();
		for (int v = 0; v < count; v++) {
			int i = v * HwandoMesh.STRIDE;
			position.transformPosition(d[i], d[i + 1], d[i + 2], p);
			normal.transform(d[i + 5], d[i + 6], d[i + 7], n).normalize();
			float shade = HwandoMesh.sheen(n.x, n.y, n.z, d[i + 8]);
			out.vertex(p.x, p.y, p.z, shade, shade, shade, 1.0F, d[i + 3], d[i + 4], OverlayTexture.DEFAULT_UV, light, n.x, n.y, n.z);
		}
	}
}
