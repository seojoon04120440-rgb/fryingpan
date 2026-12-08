package kr.soundwave.client;

import java.util.List;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.core.util.Vec3f;
import kr.soundwave.SoundwaveMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 알토 색소폰 그리기 (tools/gen_sax_anims.py 가 계산한 값).
 * 색소폰은 몸에 붙어 넥 스트랩에 걸려 있고, 놓임은 동작의 "saxProp" (회전 + 모델 원점이 오는 몸 좌표) 를 읽는다:
 * 마우스피스 끝이 늘 입에 오도록 계산돼 있다. 두 손은 동작이 펄 키에 맞춰 둔다.
 * F 로 왼손 칸에 넣으면 셰이프 하드케이스를 왼손에 든다 (오른손이 다른 악기면 등에 멘다).
 * 모델은 2배 설계 좌표라 0.5배로 그린다.
 */
final class SaxProps {
	private static final PartKey SAX_PROP = PartKey.keyForId("saxProp");
	private static final float SCALE = 0.5F;
	/** 동작이 없을 때 (gen_sax_anims 의 쉬는 자세) */
	private static final float[] REST_ROT = {-11.828F, 27.105F, -154.935F};
	private static final float[] REST_POS = {1.514F, 11.185F, -8.094F};
	/** 몸통 뒤 스트랩 고리 (모델 좌표) */
	private static final Vector3f RING = new Vector3f(8.0F, 4.75F, 10.0F);
	/** 케이스: 손잡이 가운데, 등에 닿는 옆면 가운데 (gen_sax.build_case) */
	private static final float[] CASE_HANDLE = {8.0F, 10.7F, 2.0F};
	private static final float[] CASE_BACK = {4.5F, 4.4F, 2.0F};
	private static final float[] FIST = {1.0F, 9.6F, 0.0F};
	private static final float[] ORIGIN = {0.0F, 0.0F, 0.0F};
	private static final ItemStack[] MODELS = new ItemStack[2];

	private SaxProps() {
	}

	static ItemStack model(int cmd) {
		if (MODELS[cmd - 1] == null) {
			ItemStack stack = new ItemStack(SoundwaveMod.ALTO_SAXOPHONE);
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) cmd), List.of(), List.of(), List.of()));
			MODELS[cmd - 1] = stack;
		}
		return MODELS[cmd - 1];
	}

	/** 색소폰 (+ 3인칭이면 넥 스트랩). body 가 null 이면 1인칭 모델 공간. */
	static void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, AnimationStack anim, ModelPart body, float tickDelta) {
		float d = MathHelper.RADIANS_PER_DEGREE;
		Vec3f rot = DrumSticks.transform(anim, SAX_PROP, TransformType.ROTATION, tickDelta,
				new Vec3f(REST_ROT[0] * d, REST_ROT[1] * d, REST_ROT[2] * d));
		Vec3f pos = DrumSticks.transform(anim, SAX_PROP, TransformType.POSITION, tickDelta,
				new Vec3f(REST_POS[0], REST_POS[1], REST_POS[2]));
		Quaternionf q = new Quaternionf().rotationZYX(rot.getZ(), rot.getY(), rot.getX());
		matrices.push();
		if (body != null) {
			body.rotate(matrices);
			// 넥 스트랩: 목 뒤 → 양 어깨 위 → 가슴 앞 → 스트랩 고리
			Vector3f ring = q.transform(new Vector3f(RING).mul(SCALE)).add(pos.getX(), pos.getY(), pos.getZ());
			for (int side = -1; side <= 1; side += 2) {
				float s = side;
				Vector3f[] points = {new Vector3f(1.6F * s, -0.25F, 2.25F), new Vector3f(2.2F * s, -0.35F, 0.0F),
						new Vector3f(1.8F * s, 0.4F, -2.25F), ring};
				Vector3f[] normals = {new Vector3f(0, -0.7F, 0.7F), new Vector3f(0, -0.7F, -0.7F), new Vector3f(0, 0, -1)};
				GuitarFeatureRenderer.ribbon(matrices, vertexConsumers, light, points, normals, new float[] {0.9F, 0.9F, 0.7F});
			}
		}
		matrices.translate(pos.getX() / 16.0F, pos.getY() / 16.0F, pos.getZ() / 16.0F);
		matrices.multiply(q);
		draw(matrices, vertexConsumers, light, player, model(1), ORIGIN);
		matrices.pop();
	}

	/** 왼손 칸: 셰이프 케이스를 손잡이째 왼손에 (팔이 흔들려도 몸 기준으로 똑바로) */
	static void renderCaseInHand(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, ModelPart leftArm) {
		matrices.push();
		leftArm.rotate(matrices);
		matrices.translate(FIST[0] / 16.0F, FIST[1] / 16.0F, FIST[2] / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(leftArm.roll, leftArm.yaw, leftArm.pitch).conjugate());
		matrices.multiply(new Quaternionf().rotationZ((float) Math.PI));
		draw(matrices, vertexConsumers, light, player, model(2), CASE_HANDLE);
		matrices.pop();
	}

	/** 오른손이 다른 악기면: 케이스를 등에 세로로 (몸 좌표, body 를 돌린 뒤) */
	static void renderCaseOnBack(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player) {
		matrices.push();
		matrices.translate(0.0F, 9.6F / 16.0F, 2.15F / 16.0F);
		Quaternionf axes = new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(0.0F, 0.0F, 1.0F),
				new Vector3f(-1.0F, 0.0F, 0.0F), new Vector3f(0.0F, -1.0F, 0.0F)));
		matrices.multiply(new Quaternionf().rotationZ(-8.0F * MathHelper.RADIANS_PER_DEGREE).mul(axes));
		draw(matrices, vertexConsumers, light, player, model(2), CASE_BACK);
		matrices.pop();
	}

	/** 1인칭: 왼손 칸의 케이스가 화면 왼쪽 아래에 */
	static void renderCaseFirstPerson(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, float equipProgress) {
		matrices.push();
		matrices.translate(-0.56F, -0.42F - equipProgress * 0.6F, -0.72F);
		matrices.multiply(new Quaternionf().rotationY((float) Math.PI + 12.0F * MathHelper.RADIANS_PER_DEGREE));
		draw(matrices, vertexConsumers, light, player, model(2), CASE_HANDLE);
		matrices.pop();
	}

	private static void draw(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, ItemStack stack, float[] anchor) {
		matrices.scale(SCALE, SCALE, SCALE);
		matrices.translate((8.0F - anchor[0]) / 16.0F, (8.0F - anchor[1]) / 16.0F, (8.0F - anchor[2]) / 16.0F);
		MinecraftClient.getInstance().getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, light,
				OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, player.getWorld(), 0);
	}
}
