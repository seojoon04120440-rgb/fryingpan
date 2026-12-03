package kr.soundwave.client;

import kr.soundwave.GuitarAnim;
import kr.soundwave.SoundwaveMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

/**
 * 1인칭: 메고 있는 기타를 내려다본 모습. 3인칭과 같이 넥이 왼쪽 옆으로 뻗고, 앞을 볼 때는 화면 아래에
 * 넥과 손만 조금 보인다. 왼손은 넥을 짚고, 오른손은 줄 위에서 스트로크한다. 손이 갈 곳은 기타 모델 좌표로 정하고, 팔은 어깨에서 손까지 잇는다.
 */
final class GuitarFirstPerson {
	// 기타 모델 좌표의 손 위치
	private static final Vector3f R_REST = new Vector3f(8.9F, -5.2F, 11.4F);
	private static final Vector3f L_REST = new Vector3f(10.0F, 17.5F, 8.8F);
	private static final ItemStack[] DISPLAY = new ItemStack[1];

	// {진행도, x, y, z} 오른손 키프레임 (기타 모델 좌표)
	private static final float[][] STRUM = {{0.0F, 8.9F, -5.2F, 11.4F}, {0.2F, 6.4F, -4.3F, 12.4F},
			{0.4F, 12.0F, -6.5F, 11.0F}, {0.6F, 11.8F, -6.4F, 11.3F}, {1.0F, 8.9F, -5.2F, 11.4F}};
	private static final float[][] STRUM_BIG = {{0.0F, 8.9F, -5.2F, 11.4F}, {0.25F, 3.5F, -2.0F, 17.0F},
			{0.45F, 12.6F, -6.9F, 11.0F}, {0.7F, 12.2F, -6.7F, 11.4F}, {1.0F, 8.9F, -5.2F, 11.4F}};
	private static final float[][] FLICK = {{0.0F, 8.9F, -5.2F, 11.4F}, {0.15F, 9.9F, -5.6F, 10.9F},
			{0.4F, 13.5F, -2.0F, 17.0F}, {0.75F, 13.3F, -2.2F, 16.6F}, {1.0F, 8.9F, -5.2F, 11.4F}};
	/** 솔로 중 왼손이 짚는 프렛 (기타 y), 0.4초마다 */
	private static final float[] SOLO_FRETS = {17.5F, 11.0F, 5.0F, 11.0F, 5.0F, 0.5F, 5.0F, 11.0F, 5.0F, 0.5F, 0.5F,
			5.0F, 0.5F};

	private GuitarFirstPerson() {
	}

	static void render(AbstractClientPlayerEntity player, float tickDelta, float pitch, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		MinecraftClient client = MinecraftClient.getInstance();
		long now = Util.getMeasuringTimeMs();
		float time = (now % 100000L) / 1000.0F;
		float bob = MathHelper.sin(time * 2.4F) * 0.5F;
		Vector3f right = new Vector3f(R_REST).add(0.0F, bob * 0.3F, 0.0F);
		Vector3f left = new Vector3f(L_REST).add(MathHelper.sin(time * 9.0F) * 0.08F, 0.0F, 0.0F);
		float lean = 0.0F;

		GuitarAnimations.Play play = GuitarAnimations.current(player.getId());
		if (GuitarAnimations.chugging(player)) { // 브릿지 위 손날로 짧게 끊어 친다 (0.2초 박자)
			float beat = ((player.getItemUseTime() + tickDelta) % 4.0F) / 4.0F;
			float hit = beat < 0.25F ? beat / 0.25F : 1.0F - (beat - 0.25F) / 0.75F;
			right.set(8.6F + hit * 1.6F, -10.0F - hit * 0.4F, 10.6F - hit * 0.3F);
			lean = 0.012F * hit;
		} else if (play != null) {
			float t = MathHelper.clamp(play.progress(), 0.0F, 1.0F);
			switch (play.anim()) {
				case GuitarAnim.STRUM -> sample(STRUM, t, right);
				case GuitarAnim.STRUM_BIG -> {
					sample(STRUM_BIG, t, right);
					lean = t > 0.3F && t < 0.7F ? 0.03F : 0.0F;
				}
				case GuitarAnim.PINCH -> {
					sample(FLICK, t, right);
					left.x += MathHelper.sin(t * 40.0F) * 0.35F; // 비브라토
					left.y = 11.0F;
				}
				case GuitarAnim.BEND -> {
					sample(FLICK, t, right);
					float push = MathHelper.sin(Math.min(1.0F, t * 3.0F) * MathHelper.HALF_PI);
					left.x -= push * 1.4F + MathHelper.sin(t * 50.0F) * 0.2F * push;
				}
				case GuitarAnim.SOLO -> solo(t * 7.0F, right, left);
				case GuitarAnim.INSPECT -> inspectHands(t * 80.0F, right, left);
				default -> {
				}
			}
		}

		float drop = -0.6F * equipProgress;
		Vector3f at = new Vector3f(GuitarPose.FP_AT).add(0.0F, drop - lean, lean * 0.5F);
		Vector3f[] axes = GuitarPose.firstPersonAxes(bob);
		// 자세히 보기: 기타를 눈앞으로 들어 올려 굴리고 돌린다. 이동안은 고개를 따라 움직이지 않는다.
		float follow = GuitarPose.PITCH_FOLLOW;
		if (play != null && play.anim() == GuitarAnim.INSPECT) {
			float tick = MathHelper.clamp(play.progress(), 0.0F, 1.0F) * 80.0F;
			float[] e = GuitarPose.sample(GuitarPose.FP_INSPECT_KEYS, tick);
			float weight = GuitarPose.sample(INSPECT_WEIGHT, tick)[0];
			follow *= 1.0F - weight;
			at.add(e[0], e[1], e[2]);
			org.joml.Quaternionf turn = new org.joml.Quaternionf()
					.rotationY((float) Math.toRadians(e[4]))
					.rotateX((float) Math.toRadians(e[3]))
					.rotateZ((float) Math.toRadians(e[5]));
			for (int i = 0; i < 3; i++) {
				axes[i] = turn.transform(new Vector3f(axes[i]));
			}
		}
		matrices.push();
		// 몸에 멘 기타: 고개를 숙이면 화면 위로 따라 올라오고, 들면 아래로 내려간다.
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.clamp(pitch, -90.0F, 90.0F) * follow));
		// 기타
		matrices.push();
		matrices.translate(at.x, at.y, at.z);
		matrices.multiply(GuitarPose.rotation(axes[0], axes[1], axes[2]));
		GuitarPose.placeModel(matrices, GuitarPose.FP_SCALE * 16.0F);
		if (DISPLAY[0] == null) {
			DISPLAY[0] = new ItemStack(SoundwaveMod.DISTORTION_GUITAR);
		}
		client.getEntityRenderDispatcher().getHeldItemRenderer().renderItem(player, DISPLAY[0],
				ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
		matrices.pop();
		// 두 팔: 어깨에서 손까지
		if (!player.isInvisible()) {
			Vector3f shoulderShift = new Vector3f(0.0F, drop, 0.0F);
			reach(player, matrices, vertexConsumers, light, true,
					new Vector3f(GuitarPose.R_SHOULDER).add(shoulderShift), GuitarPose.firstPerson(axes, at, right), 0.0F);
			reach(player, matrices, vertexConsumers, light, false,
					new Vector3f(GuitarPose.L_SHOULDER).add(shoulderShift), GuitarPose.firstPerson(axes, at, left), -40.0F);
		}
		matrices.pop();
	}

	private static final float[][] INSPECT_WEIGHT = {{0, 0}, {8, 1}, {56, 1}, {62, 0}, {80, 0}};
	// 자세히 보기의 손 (기타 모델 좌표): {틱, x, y, z}
	private static final float[][] INSPECT_LEFT = {{0, 10.0F, 17.5F, 8.8F}, {8, 10.0F, 15.0F, 8.8F},
			{16, 10.0F, 19.0F, 8.8F}, {22, 2.8F, 24.4F, 8.0F}, {56, 2.8F, 24.4F, 8.0F}, {60, 10.0F, 17.5F, 8.8F},
			{80, 10.0F, 17.5F, 8.8F}};
	private static final float[][] INSPECT_RIGHT = {{0, 8.9F, -5.2F, 11.4F}, {8, 13.0F, -10.0F, 9.5F},
			{18, 13.0F, -10.0F, 9.5F}, {24, 8.6F, -5.0F, 11.0F}, {26, 9.6F, -5.7F, 10.6F}, {30, 8.6F, -5.0F, 11.0F},
			{36, 9.6F, -5.7F, 10.6F}, {40, 8.6F, -5.0F, 11.0F}, {45, 9.6F, -5.7F, 10.6F}, {49, 8.6F, -5.0F, 11.0F},
			{58, 8.9F, -5.2F, 11.4F}, {61, 6.4F, -4.3F, 12.4F}, {64, 12.0F, -6.5F, 11.0F}, {70, 11.8F, -6.4F, 11.3F},
			{80, 8.9F, -5.2F, 11.4F}};

	/** 자세히 보기: 바디를 받쳐 들고 → 왼손은 줄감개를 비틀고 오른손은 줄을 뜯고 → 크게 한 번 */
	private static void inspectHands(float tick, Vector3f right, Vector3f left) {
		float[] r = GuitarPose.sample(INSPECT_RIGHT, tick);
		float[] l = GuitarPose.sample(INSPECT_LEFT, tick);
		right.set(r[0], r[1], r[2]);
		left.set(l[0], l[1], l[2]);
		if (tick > 24.0F && tick < 56.0F) { // 줄감개를 돌리는 손목
			left.y += MathHelper.sin(tick * 0.8F) * 0.35F;
		}
	}

	/** 7초 솔로: 트레몰로 피킹 → 다이브 봄(브릿지) → 피날레 내리치기 → 하늘로 */
	private static void solo(float seconds, Vector3f right, Vector3f left) {
		if (seconds < 4.85F) {
			boolean up = ((int) (seconds * 20.0F)) % 2 == 0;
			right.set(up ? 8.3F : 9.7F, up ? -4.9F : -5.6F, 11.0F);
			int fret = Math.min(SOLO_FRETS.length - 1, (int) (seconds / 0.4F));
			left.y = SOLO_FRETS[fret];
			left.x += MathHelper.sin(seconds * 30.0F) * 0.25F;
		} else if (seconds < 5.65F) {
			float k = (seconds - 4.85F) / 0.8F;
			right.set(8.6F, -10.0F - k * 0.8F, 10.8F);
			left.y = 17.5F;
		} else if (seconds < 5.8F) {
			right.set(3.5F, -2.0F, 17.0F);
		} else if (seconds < 6.05F) {
			right.set(12.6F, -6.9F, 11.0F);
		} else if (seconds < 6.7F) {
			right.set(10.0F, 2.0F, 24.0F); // 화면 밖 위로 치켜든 팔
		}
	}

	private static void sample(float[][] keys, float t, Vector3f out) {
		for (int i = 0; i < keys.length - 1; i++) {
			float[] a = keys[i];
			float[] b = keys[i + 1];
			if (t <= b[0]) {
				float f = (t - a[0]) / Math.max(1.0E-4F, b[0] - a[0]);
				f = f * f * (3.0F - 2.0F * f);
				out.set(MathHelper.lerp(f, a[1], b[1]), MathHelper.lerp(f, a[2], b[2]), MathHelper.lerp(f, a[3], b[3]));
				return;
			}
		}
		float[] last = keys[keys.length - 1];
		out.set(last[1], last[2], last[3]);
	}

	private static void reach(AbstractClientPlayerEntity player, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, boolean right, Vector3f shoulder, Vector3f hand,
			float twist) {
		Vector3f d = new Vector3f(hand).sub(shoulder).normalize();
		float pitch = (float) Math.toDegrees(Math.asin(MathHelper.clamp(d.y, -1.0F, 1.0F)));
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, -d.z));
		ArmMesh.arm(player, matrices, vertexConsumers, light, right, hand.x, hand.y, hand.z, pitch, yaw, twist);
	}
}
