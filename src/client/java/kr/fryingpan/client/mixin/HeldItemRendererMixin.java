package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.ModelFlag;
import kr.fryingpan.client.HexDollClient;
import kr.fryingpan.client.FirstPersonRigs;
import kr.fryingpan.client.FryingPanAnimation;
import kr.fryingpan.client.GloveFirstPerson;
import kr.fryingpan.client.CarverClient;
import kr.fryingpan.client.TwinClient;
import kr.fryingpan.client.KnifeClient;
import kr.fryingpan.client.SauceClient;
import kr.fryingpan.client.GrabClient;
import kr.fryingpan.client.SpinState;
import kr.fryingpan.client.TongsAnimState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1인칭: 내려찍기 모션과 방패 자세를 직접 그린다. 평소에는 바닐라에 맡긴다. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void fryingpan$render(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
			float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		// 고무장갑은 양팔을 한꺼번에 직접 그린다. 왼손 아이템은 그리지 않는다.
		if (player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES) && !player.isUsingSpyglass()) {
			if (hand == Hand.MAIN_HAND) {
				GloveFirstPerson.render(player, tickDelta, swingProgress, matrices, vertexConsumers, light);
			}
			ci.cancel();
			return;
		}
		// 케첩 & 머스타드는 양손을 한꺼번에 그린다.
		if (player.getMainHandStack().isOf(FryingPanMod.SAUCE_BOTTLES) && !player.isUsingSpyglass()) {
			if (hand == Hand.MAIN_HAND) {
				SauceClient.renderFirstPerson(player, equipProgress, matrices, vertexConsumers, light);
			}
			ci.cancel();
			return;
		}
		if (hand != Hand.MAIN_HAND || !KitchenWeapons.isWeapon(item) || player.isUsingSpyglass()) {
			return;
		}
		// 카빙 나이프는 반대 손에 연마봉을 함께 든다. 칼은 아래에서 그대로 그린다.
		if (item.isOf(FryingPanMod.CHEF_CARVER) && player.getOffHandStack().isEmpty()) {
			CarverClient.renderRodFirstPerson((HeldItemRenderer) (Object) this, player, tickDelta, equipProgress, matrices,
					vertexConsumers, light);
		}
		if (item.isOf(FryingPanMod.TWIN_CARVERS) && player.getOffHandStack().isEmpty()) {
			TwinClient.renderDawnFirstPerson((HeldItemRenderer) (Object) this, player, tickDelta, equipProgress, matrices,
					vertexConsumers, light);
		}
		// 한 손 무기의 전용 모션: 평소에는 바닐라에 맡기고, 동작 중이거나 돌아가는 중일 때만 직접 그린다.
		if (FirstPersonRigs.handles(item)) {
			if (FirstPersonRigs.render((HeldItemRenderer) (Object) this, player, tickDelta, item, equipProgress,
					matrices, vertexConsumers, light)) {
				ci.cancel();
			}
			return;
		}
		// 나이프 블록은 블록과 칼을 양손에 나눠 그린다. 다른 손에 아이템이 있으면 바닐라대로 둔다.
		if (item.isOf(FryingPanMod.KNIFE_BLOCK)) {
			if (player.getOffHandStack().isEmpty()) {
				KnifeClient.renderFirstPerson(player, equipProgress, matrices, vertexConsumers, light);
				ci.cancel();
			}
			return;
		}
		// 저주인형은 인형과 압정을 양손에 나눠 그린다. 다른 손에 아이템이 있으면 바닐라대로 둔다.
		if (item.isOf(FryingPanMod.HEX_DOLL)) {
			if (player.getOffHandStack().isEmpty()) {
				HexDollClient.renderFirstPerson(player, equipProgress, matrices, vertexConsumers, light);
				ci.cancel();
			}
			return;
		}
		boolean blocking = player.isUsingItem() && player.getActiveHand() == hand;
		boolean torch = item.isOf(FryingPanMod.CULINARY_TORCH);
		boolean lowering = fryingpan$blockedWith == item.getItem()
				&& Util.getMeasuringTimeMs() - fryingpan$blockedAt < 160L;
		if (torch && !blocking && (!lowering || swingProgress > 0.0F)) {
			return; // 토치는 불을 뿜을 때만 전용 자세
		}
		boolean mixer = item.isOf(FryingPanMod.HAND_MIXER);
		if (mixer && !blocking && swingProgress <= 0.0F && !lowering) {
			return;
		}
		boolean tongs = item.isOf(FryingPanMod.KITCHEN_TONGS);
		float flip = tongs ? TongsAnimState.progress(player.getId()) : -1.0F;
		boolean closed = tongs && ModelFlag.isSet(item);
		float spinning = item.isOf(FryingPanMod.ROLLING_PIN) ? SpinState.progress(player.getId()) : -1.0F;
		long now = Util.getMeasuringTimeMs();
		// 붙잡는 자세는 서서히 들어가고 나온다.
		float grab = tongs ? fryingpan$grab(GrabClient.isHolding(), now) : 0.0F;
		// 방패·분사 자세를 풀면 아래에서 다시 올라온다.
		if (blocking) {
			fryingpan$blockedAt = now;
			fryingpan$blockedWith = item.getItem();
		}
		float settle = !blocking && fryingpan$blockedWith == item.getItem()
				? 1.0F - MathHelper.clamp((now - fryingpan$blockedAt) / 160.0F, 0.0F, 1.0F) : 0.0F;
		if (!blocking && swingProgress <= 0.0F && spinning < 0.0F && flip < 0.0F && !closed && grab <= 0.0F) {
			if (settle <= 0.0F) {
				return;
			}
			boolean rightHand = player.getMainArm() == Arm.RIGHT;
			matrices.push();
			matrices.translate((rightHand ? 0.56F : -0.56F), -0.52F - 0.22F * settle * settle - 0.6F * equipProgress,
					-0.72F);
			((HeldItemRenderer) (Object) this).renderItem(player, item, rightHand
					? ModelTransformationMode.FIRST_PERSON_RIGHT_HAND : ModelTransformationMode.FIRST_PERSON_LEFT_HAND,
					!rightHand, matrices, vertexConsumers, light);
			matrices.pop();
			ci.cancel();
			return;
		}

		Arm arm = player.getMainArm();
		boolean right = arm == Arm.RIGHT;
		int side = right ? 1 : -1;

		matrices.push();
		ItemStack shown = item;
		if (mixer) {
			float time = player.age + tickDelta;
			float shakeX = MathHelper.sin(time * 4.3F) * 0.008F;
			float shakeY = MathHelper.cos(time * 5.1F) * 0.008F;
			if (blocking) { // 소용돌이: 앞으로 겨누고 떨림 (위치는 hand_mixer_vortex 모델이 정함)
				float raise = MathHelper.clamp((player.getItemUseTime() + tickDelta) / 3.0F, 0.0F, 1.0F);
				matrices.translate(side * 0.56F + shakeX, -0.52F - (1.0F - raise) * 0.12F + shakeY, -0.72F);
			} else { // 연타: 앞으로 짧게 찌르며 거품기를 돌림
				float jab = MathHelper.sin(swingProgress * MathHelper.PI);
				matrices.translate(side * (0.56F - 0.16F * jab) + shakeX * jab,
						-0.52F + 0.08F * jab + shakeY * jab, -0.72F - 0.28F * jab);
				shown = item.copy();
				ModelFlag.set(shown, true);
			}
		} else if (tongs) {
			if (flip >= 0.0F) {
				fryingpan$tongsMove(matrices, side, flip, TongsAnimState.anim(player.getId()));
			} else {
				// 콱! 벌린 채 내밀다가 닿는 순간 오므린다.
				float jab = MathHelper.sin(swingProgress * MathHelper.PI);
				float grip = swingProgress <= 0.0F ? grab : 0.0F;
				float shake = grip * MathHelper.sin((player.age + tickDelta) * 1.9F) * 0.006F;
				matrices.translate(side * (0.56F - 0.26F * jab - 0.12F * grip) + shake,
						-0.52F + 0.1F * jab - 0.02F * grip, -0.72F - 0.35F * jab - 0.12F * grip);
				if (swingProgress > 0.25F) {
					shown = item.copy();
					ModelFlag.set(shown, true);
				}
			}
		} else if (torch) {
			// 최종 위치는 culinary_torch_spraying.json 이 정하고, 여기서는 올리는 동작과 떨림만 준다.
			float time = player.getItemUseTime() + tickDelta;
			float raise = MathHelper.clamp(time / 3.0F, 0.0F, 1.0F);
			float shakeX = MathHelper.sin(time * 2.7F) * 0.006F;
			float shakeY = MathHelper.cos(time * 3.9F) * 0.006F;
			matrices.translate(side * 0.56F + shakeX, -0.52F - (1.0F - raise) * 0.12F + shakeY, -0.72F);
		} else if (blocking) {
			// 아래에서 위로 방패를 들어올린다. 최종 자세는 frying_pan_blocking.json 이 정한다.
			float raise = MathHelper.clamp((player.getItemUseTime() + tickDelta) / 4.0F, 0.0F, 1.0F);
			matrices.translate(side * 0.56F, -0.52F - (1.0F - raise) * 0.35F, -0.72F);
		} else if (spinning >= 0.0F) {
			fryingpan$spinPin(matrices, side, spinning);
		} else if (item.isOf(FryingPanMod.ROLLING_PIN)) {
			fryingpan$pushPin(matrices, side, swingProgress, equipProgress);
		} else {
			// 공격 직후 바닐라는 아이템을 내려버리므로, 내려찍는 동안에는 그 효과를 끈다.
			float equip = equipProgress * MathHelper.clamp((swingProgress - 0.66F) / 0.34F, 0.0F, 1.0F);
			matrices.translate(side * 0.56F, -0.52F - equip * 0.6F, -0.72F);

			float[] k = FryingPanAnimation.sample(FryingPanAnimation.FIRST_PERSON, swingProgress);
			// 손잡이를 축으로 회전
			float px = side * 0.082F;
			float py = -0.050F;
			float pz = 0.028F;
			matrices.translate(side * k[0], k[1], k[2]);
			matrices.translate(px, py, pz);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * k[4]));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * k[5]));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(k[3]));
			matrices.translate(-px, -py, -pz);
		}

		((HeldItemRenderer) (Object) this).renderItem(player, shown,
				right ? ModelTransformationMode.FIRST_PERSON_RIGHT_HAND : ModelTransformationMode.FIRST_PERSON_LEFT_HAND,
				!right, matrices, vertexConsumers, light);
		matrices.pop();
		ci.cancel();
	}

	@Unique
	private static float fryingpan$grabbed;
	@Unique
	private static long fryingpan$grabAt;
	@Unique
	private static long fryingpan$blockedAt;
	@Unique
	private static Item fryingpan$blockedWith;

	/** 0(안 잡음) ~ 1(붙잡는 자세) 사이를 시간에 따라 옮긴다. */
	@Unique
	private static float fryingpan$grab(boolean holding, long now) {
		float step = MathHelper.clamp((now - fryingpan$grabAt) / 110.0F, 0.0F, 1.0F);
		fryingpan$grabAt = now;
		fryingpan$grabbed = holding ? Math.min(1.0F, fryingpan$grabbed + step)
				: Math.max(0.0F, fryingpan$grabbed - step);
		return fryingpan$grabbed;
	}

	/** 집게 뒤집기(0: 아래에서 위로 젖히기), 패대기(1: 들었다 내리찍기), 던지기(2: 앞으로 뿌리기) */
	@Unique
	private static void fryingpan$tongsMove(MatrixStack matrices, int side, float progress, int anim) {
		float arc = MathHelper.sin(progress * MathHelper.PI);
		float y = 0.0F;
		float z = 0.0F;
		float tilt = 0.0F;
		float roll = 0.0F;
		if (anim == 0) {
			// 살짝 내렸다가(퍼 담기) 위로 젖힌다. 시작과 끝은 평소 위치
			float dip = MathHelper.sin(MathHelper.clamp(progress / 0.3F, 0.0F, 1.0F) * MathHelper.PI);
			y = -0.12F * dip + 0.34F * arc * arc;
			z = -0.2F * arc;
			tilt = 75.0F * arc;
			roll = 120.0F * MathHelper.clamp((progress - 0.15F) / 0.6F, 0.0F, 1.0F) * arc;
		} else if (anim == 1) {
			float up = MathHelper.clamp(progress / 0.25F, 0.0F, 1.0F);
			float down = MathHelper.clamp((progress - 0.25F) / 0.25F, 0.0F, 1.0F);
			float back = MathHelper.clamp((progress - 0.7F) / 0.3F, 0.0F, 1.0F);
			y = (0.3F * up - 0.65F * down) * (1.0F - back);
			z = -0.25F * down * (1.0F - back);
			tilt = (35.0F * up - 95.0F * down) * (1.0F - back);
		} else {
			y = 0.18F * arc;
			z = -0.55F * arc;
			tilt = -25.0F * arc;
		}
		matrices.translate(side * (0.56F - 0.22F * arc), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tilt));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
	}

	/** 밀대를 눕혀 화면 오른쪽에서 왼쪽으로 크게 휘두른다. */
	@Unique
	private static void fryingpan$spinPin(MatrixStack matrices, int side, float progress) {
		matrices.translate(side * 0.56F, -0.52F, -0.72F);
		float weight = MathHelper.clamp(Math.min(progress, 1.0F - progress) / 0.15F, 0.0F, 1.0F);
		float sweep = MathHelper.clamp((progress - 0.1F) / 0.8F, 0.0F, 1.0F);
		sweep = sweep * sweep * (3.0F - 2.0F * sweep);
		float degrees = side * (50.0F - 100.0F * sweep); // 정면 기준 좌우 각도
		float radians = degrees * MathHelper.RADIANS_PER_DEGREE;

		float cx = side * -0.030625F;
		float cy = 0.319375F;
		float cz = -0.01375F;
		float x = MathHelper.sin(radians) * 1.15F;
		float z = -0.75F - MathHelper.cos(radians) * 0.5F;
		matrices.translate((x - side * 0.56F - cx) * weight, (-0.42F + 0.52F - cy) * weight,
				(z + 0.72F - cz) * weight);
		matrices.translate(cx, cy, cz);
		Quaternionf target = new Quaternionf().rotationY(radians * 0.9F)
				.mul(0.14048432677478684F, side * 0.10206783792008485F, side * -0.796726208379082F, 0.5788554735638644F);
		matrices.multiply(new Quaternionf().slerp(target, weight));
		matrices.translate(-cx, -cy, -cz);
	}

	/** 밀대를 가로로 눕혀서 앞으로 굴리며 민다. */
	@Unique
	private static void fryingpan$pushPin(MatrixStack matrices, int side, float swingProgress, float equipProgress) {
		float equip = equipProgress * MathHelper.clamp((swingProgress - 0.68F) / 0.32F, 0.0F, 1.0F);
		matrices.translate(side * 0.56F, -0.52F - equip * 0.6F, -0.72F);

		float[] k = FryingPanAnimation.sample(FryingPanAnimation.PIN_FIRST_PERSON, swingProgress);
		float weight = k[0];
		// 평소 위치에서 밀대의 중심
		float cx = side * -0.030625F;
		float cy = 0.319375F;
		float cz = -0.01375F;
		matrices.translate((k[1] - side * 0.56F - cx) * weight, (k[2] + 0.52F - cy) * weight,
				(k[3] + 0.72F - cz) * weight);
		matrices.translate(cx, cy, cz);
		float spin = MathHelper.clamp((swingProgress - 0.25F) / 0.43F, 0.0F, 1.0F);
		spin = spin * spin * (3.0F - 2.0F * spin);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-360.0F * spin));
		matrices.multiply(new Quaternionf().slerp(
				new Quaternionf(0.14048432677478684F, side * 0.10206783792008485F, side * -0.796726208379082F, 0.5788554735638644F), weight));
		matrices.translate(-cx, -cy, -cz);
	}
}
