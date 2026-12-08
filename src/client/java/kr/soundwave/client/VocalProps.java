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
import org.joml.Quaternionf;

/**
 * 손에 든 보컬 마이크: 오른손 주먹에 붙여 그린다. 붙는 모양은 동작의 "rightProp" (회전 + 위치, tools/gen_vocal_anims.py):
 * 마이크 머리가 입 바로 앞에 오도록 계산돼 있다. 마이크 모델은 4배 설계 좌표라 0.25배, 쥐는 곳 GRIP 을 주먹에 맞춘다.
 */
final class VocalProps {
	private static final PartKey RIGHT_PROP = PartKey.keyForId("rightProp");
	private static final float SCALE = 0.25F;
	private static final float[] GRIP = {8.0F, 6.0F, 8.0F};
	/** 동작이 없을 때 (gen_vocal_anims 의 입에 댄 자세) */
	private static final float[] REST_ROT = {-128.69F, -12.49F, 32.43F};
	private static final float[] REST_POS = {0.039F, -0.302F, 0.008F};
	private static final ItemStack[] MODELS = new ItemStack[2];

	private VocalProps() {
	}

	static ItemStack model(int cmd) {
		if (MODELS[cmd - 1] == null) {
			ItemStack stack = new ItemStack(SoundwaveMod.VOCAL_MIC);
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) cmd), List.of(), List.of(), List.of()));
			MODELS[cmd - 1] = stack;
		}
		return MODELS[cmd - 1];
	}

	static void renderMic(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, AnimationStack anim, ModelPart rightArm, float tickDelta) {
		float d = MathHelper.RADIANS_PER_DEGREE;
		Vec3f rot = DrumSticks.transform(anim, RIGHT_PROP, TransformType.ROTATION, tickDelta,
				new Vec3f(REST_ROT[0] * d, REST_ROT[1] * d, REST_ROT[2] * d));
		Vec3f pos = DrumSticks.transform(anim, RIGHT_PROP, TransformType.POSITION, tickDelta,
				new Vec3f(REST_POS[0], REST_POS[1], REST_POS[2]));
		matrices.push();
		rightArm.rotate(matrices);
		matrices.translate((-1.0F + pos.getX()) / 16.0F, (9.5F + pos.getY()) / 16.0F, pos.getZ() / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(rot.getZ(), rot.getY(), rot.getX()));
		matrices.scale(SCALE, SCALE, SCALE);
		matrices.translate((8.0F - GRIP[0]) / 16.0F, (8.0F - GRIP[1]) / 16.0F, (8.0F - GRIP[2]) / 16.0F);
		MinecraftClient.getInstance().getItemRenderer().renderItem(model(2), ModelTransformationMode.NONE, light,
				OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, player.getWorld(), 0);
		matrices.pop();
	}
}
