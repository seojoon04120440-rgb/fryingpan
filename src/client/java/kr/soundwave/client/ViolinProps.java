package kr.soundwave.client;

import java.util.List;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.core.util.Vec3f;
import kr.soundwave.GuitarAnim;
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
 * 콘서트 바이올린 그리기 (tools/gen_violin_anims.py 가 계산한 값).
 * 바이올린은 몸에 붙어 턱 아래 왼쪽 가슴 위에서 스크롤이 왼쪽 앞을 향한다 (PLACE_*).
 * 활은 오른손 주먹에 붙고 붙는 모양은 동작의 "rightProp" (회전 + 위치) 를 읽는다: 활 털이 늘 현 위에 닿게 계산돼 있다.
 * 송진은 자세히 보기 중 송진을 문지르는 동안만 왼손에 ("leftProp").
 * F 로 왼손 칸에 넣으면 하드케이스에 넣어 왼손에 든다 (오른손이 다른 악기면 등에 멘다).
 * 모델은 2배 설계 좌표라 0.46배로 줄여 그린다.
 */
final class ViolinProps {
	private static final PartKey RIGHT_PROP = PartKey.keyForId("rightProp");
	private static final PartKey LEFT_PROP = PartKey.keyForId("leftProp");
	static final float SCALE = 0.46F;
	/** 몸 좌표 (픽셀, +X 왼쪽, +Y 아래, -Z 앞): 엔드핀 자리와 바이올린 축 회전 (도, ZYX) */
	private static final float[] PLACE_AT = {0.4F, 1.6F, -2.5F};
	private static final float[] PLACE_ROT = {-18.405F, 20.017F, 146.903F};
	/** 모델에서 엔드핀 가운데 (gen_violin: 바이올린 전체를 +Z 로 2 옮긴 좌표) */
	private static final float[] ENDPIN = {8.0F, 1.3F, 17.0F};
	/** 활을 쥐는 곳 (프로그 위 스틱) */
	private static final float[] GRIP = {8.0F, -0.35F, 25.3F};
	/** 송진 바닥 가운데 */
	private static final float[] ROSIN = {8.0F, 7.5F, 8.0F};
	/** 동작이 없을 때 (gen_violin_anims 의 쉬는 자세: A 현 가운데에 활) */
	private static final float[] REST_ROT = {-49.84F, 11.56F, 80.72F};
	private static final float[] REST_POS = {0.063F, -0.048F, -0.558F};
	/** 자세히 보기에서 송진을 든 틱 (violin_inspect: 4~28틱 문지르기) */
	private static final float ROSIN_FROM = 2.0F;
	private static final float ROSIN_TO = 31.0F;
	/** 동작이 송진 자리를 주지 않을 때 (그리지 않는다) */
	private static final float NONE = 9999.0F;
	private static final ItemStack[] MODELS = new ItemStack[4];
	/** 하드케이스 (gen_violin.build_case): 손잡이 가운데, 등에 멜 때 등에 닿는 옆면 가운데 */
	private static final float CASE_SCALE = 0.5F;
	private static final float[] CASE_HANDLE = {8.0F, 12.6F, 1.0F};
	private static final float[] CASE_BACK = {5.0F, 6.0F, 1.0F};
	/** 왼손 주먹 안에서 손잡이를 쥐는 곳 (팔 모델 픽셀) */
	private static final float[] FIST = {1.0F, 9.6F, 0.0F};

	private ViolinProps() {
	}

	static ItemStack model(int cmd) {
		if (MODELS[cmd - 1] == null) {
			ItemStack stack = new ItemStack(SoundwaveMod.CONCERT_VIOLIN);
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) cmd), List.of(), List.of(), List.of()));
			MODELS[cmd - 1] = stack;
		}
		return MODELS[cmd - 1];
	}

	/**
	 * 바이올린 + 활 + (송진). body 가 null 이면 몸이 기울지 않은 모델 공간 (1인칭)에 그린다.
	 */
	static void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, AnimationStack anim, ModelPart body, ModelPart rightArm, ModelPart leftArm,
			float tickDelta) {
		float d = MathHelper.RADIANS_PER_DEGREE;
		matrices.push();
		if (body != null) {
			body.rotate(matrices);
		}
		matrices.translate(PLACE_AT[0] / 16.0F, PLACE_AT[1] / 16.0F, PLACE_AT[2] / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(PLACE_ROT[2] * d, PLACE_ROT[1] * d, PLACE_ROT[0] * d));
		draw(matrices, vertexConsumers, light, player, model(1), ENDPIN);
		matrices.pop();

		Vec3f rot = DrumSticks.transform(anim, RIGHT_PROP, TransformType.ROTATION, tickDelta,
				new Vec3f(REST_ROT[0] * d, REST_ROT[1] * d, REST_ROT[2] * d));
		Vec3f pos = DrumSticks.transform(anim, RIGHT_PROP, TransformType.POSITION, tickDelta,
				new Vec3f(REST_POS[0], REST_POS[1], REST_POS[2]));
		matrices.push();
		rightArm.rotate(matrices);
		matrices.translate((-1.0F + pos.getX()) / 16.0F, (9.5F + pos.getY()) / 16.0F, pos.getZ() / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(rot.getZ(), rot.getY(), rot.getX()));
		draw(matrices, vertexConsumers, light, player, model(2), GRIP);
		matrices.pop();

		float tick = GuitarAnimations.inspectTicks(player.getId(), GuitarAnim.VIOLIN_INSPECT);
		if (tick >= ROSIN_FROM && tick <= ROSIN_TO && anim != null && anim.isActive()) {
			Vec3f none = new Vec3f(NONE, NONE, NONE);
			Vec3f rrot = DrumSticks.transform(anim, LEFT_PROP, TransformType.ROTATION, tickDelta, none);
			Vec3f rpos = DrumSticks.transform(anim, LEFT_PROP, TransformType.POSITION, tickDelta, none);
			if (rrot.getX() < NONE / 2 && rpos.getX() < NONE / 2) {
				matrices.push();
				leftArm.rotate(matrices);
				matrices.translate((1.0F + rpos.getX()) / 16.0F, (9.5F + rpos.getY()) / 16.0F, rpos.getZ() / 16.0F);
				matrices.multiply(new Quaternionf().rotationZYX(rrot.getZ(), rrot.getY(), rrot.getX()));
				draw(matrices, vertexConsumers, light, player, model(3), ROSIN);
				matrices.pop();
			}
		}
	}

	/**
	 * F 로 왼손 칸에 넣은 바이올린: 하드케이스에 넣어 왼손에 든다. 손잡이를 주먹에 쥐고, 팔이 흔들려도 케이스는
	 * 몸 기준으로 똑바로 매달려 있다 (긴 축은 앞뒤, 좁은 스크롤 쪽이 앞).
	 */
	static void renderCaseInHand(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, ModelPart leftArm) {
		matrices.push();
		leftArm.rotate(matrices);
		matrices.translate(FIST[0] / 16.0F, FIST[1] / 16.0F, FIST[2] / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(leftArm.roll, leftArm.yaw, leftArm.pitch).conjugate());
		matrices.multiply(new Quaternionf().rotationZ((float) Math.PI)); // 모델 위(+Y) → 몸 위(-Y)
		draw(matrices, vertexConsumers, light, player, model(4), CASE_HANDLE, CASE_SCALE);
		matrices.pop();
	}

	/** 오른손에 다른 악기를 들고 있어 왼손이 바쁘면: 하드케이스를 등에 세로로 비스듬히 멘다 (몸 좌표, body 를 돌린 뒤) */
	static void renderCaseOnBack(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player) {
		matrices.push();
		matrices.translate(0.0F, 9.4F / 16.0F, 2.15F / 16.0F);
		// 모델 두께(+X) → 등 바깥(+Z), 손잡이 쪽(+Y) → 오른쪽(-X), 긴 축(+Z) → 위(-Y), 그리고 10도 비스듬히
		Quaternionf axes = new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(0.0F, 0.0F, 1.0F),
				new Vector3f(-1.0F, 0.0F, 0.0F), new Vector3f(0.0F, -1.0F, 0.0F)));
		matrices.multiply(new Quaternionf().rotationZ(10.0F * MathHelper.RADIANS_PER_DEGREE).mul(axes));
		draw(matrices, vertexConsumers, light, player, model(4), CASE_BACK, CASE_SCALE);
		matrices.pop();
	}

	/** 1인칭: 왼손 칸의 하드케이스가 화면 왼쪽 아래에 손잡이째 보인다 (손에 든 아이템 자리) */
	static void renderCaseFirstPerson(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, float equipProgress) {
		matrices.push();
		matrices.translate(-0.56F, -0.42F - equipProgress * 0.6F, -0.72F);
		matrices.multiply(new Quaternionf().rotationY((float) Math.PI + 12.0F * MathHelper.RADIANS_PER_DEGREE));
		draw(matrices, vertexConsumers, light, player, model(4), CASE_HANDLE, CASE_SCALE);
		matrices.pop();
	}

	/** 모델의 anchor 점을 지금 자리에 맞춰 SCALE 배로 그린다 */
	private static void draw(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, ItemStack stack, float[] anchor) {
		draw(matrices, vertexConsumers, light, player, stack, anchor, SCALE);
	}

	private static void draw(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, ItemStack stack, float[] anchor, float scale) {
		matrices.scale(scale, scale, scale);
		matrices.translate((8.0F - anchor[0]) / 16.0F, (8.0F - anchor[1]) / 16.0F, (8.0F - anchor[2]) / 16.0F);
		MinecraftClient.getInstance().getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, light,
				OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, player.getWorld(), 0);
	}
}
