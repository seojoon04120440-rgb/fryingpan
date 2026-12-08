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
 * 들고 다니는 미니 건반: 왼손 주먹에 붙여 그린다. 붙는 모양은 playerAnimator 동작의 "leftProp" 부분
 * (회전 + 위치, tools/gen_synth_anims.py 가 몸 앞에 수평으로 받쳐 든 모양이 되도록 계산) 을 읽는다.
 * 미니 건반 모델은 4배 설계 좌표라 0.25배로 줄이고, 왼쪽 가장자리 가운데(GRIP)를 주먹에 맞춘다.
 */
final class SynthProps {
	private static final PartKey LEFT_PROP = PartKey.keyForId("leftProp");
	private static final float SCALE = 0.25F;
	private static final float[] GRIP = {0.5F, 1.1F, 9.0F};
	/** 동작이 없을 때 (gen_synth_anims 의 들고 다니는 자세) */
	private static final float[] REST_ROT = {-40.4F, 17.11F, 164.73F};
	private static final float[] REST_POS = {0.098F, 0.873F, -0.008F};
	private static ItemStack mini;

	private SynthProps() {
	}

	static ItemStack model(int cmd) {
		ItemStack stack = new ItemStack(SoundwaveMod.STAGE_SYNTH);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) cmd), List.of(), List.of(), List.of()));
		return stack;
	}

	static void renderMini(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, AnimationStack anim, ModelPart leftArm, float tickDelta) {
		if (mini == null) {
			mini = model(2);
		}
		float d = MathHelper.RADIANS_PER_DEGREE;
		Vec3f rot = DrumSticks.transform(anim, LEFT_PROP, TransformType.ROTATION, tickDelta,
				new Vec3f(REST_ROT[0] * d, REST_ROT[1] * d, REST_ROT[2] * d));
		Vec3f pos = DrumSticks.transform(anim, LEFT_PROP, TransformType.POSITION, tickDelta,
				new Vec3f(REST_POS[0], REST_POS[1], REST_POS[2]));
		matrices.push();
		leftArm.rotate(matrices);
		matrices.translate((1.0F + pos.getX()) / 16.0F, (9.5F + pos.getY()) / 16.0F, pos.getZ() / 16.0F);
		matrices.multiply(new Quaternionf().rotationZYX(rot.getZ(), rot.getY(), rot.getX()));
		matrices.scale(SCALE, SCALE, SCALE);
		matrices.translate((8.0F - GRIP[0]) / 16.0F, (8.0F - GRIP[1]) / 16.0F, (8.0F - GRIP[2]) / 16.0F);
		MinecraftClient.getInstance().getItemRenderer().renderItem(mini, ModelTransformationMode.NONE, light,
				OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, player.getWorld(), 0);
		matrices.pop();
	}
}
