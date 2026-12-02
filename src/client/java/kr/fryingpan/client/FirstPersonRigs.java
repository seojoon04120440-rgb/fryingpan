package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.motion.PoseBlender;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

/**
 * 한 손 무기의 1인칭 전용 모션. 무기마다 "지금 동작"과 "그 자세"만 알려 주면
 * 여기서 자세를 이어 붙여 그린다. 평소에는 바닐라에 맡긴다.
 * 자세는 {x, y, z, pitch, yaw, roll} 이고, 바닐라의 평소 위치에서 얼마나 움직였는지다.
 */
public final class FirstPersonRigs {
	/** 손잡이를 축으로 돌리는 무기의 축 높이 */
	private static final float GRIP = -0.08F;

	private static final PoseBlender BLENDER = new PoseBlender();

	private FirstPersonRigs() {
	}

	/** 이 클래스가 맡는 무기인지 */
	public static boolean handles(ItemStack stack) {
		return stack.isOf(FryingPanMod.KITCHEN_SHEARS) || singleHand(stack.getItem());
	}

	private static boolean singleHand(Item item) {
		return item == FryingPanMod.CHINESE_CLEAVER || item == FryingPanMod.INDUCTION
				|| item == FryingPanMod.MEAT_TENDERIZER || item == FryingPanMod.CHEESE_GRATER
				|| item == FryingPanMod.MEAT_HOOK || item == FryingPanMod.PIZZA_CUTTER
				|| item == FryingPanMod.PIZZA_WHEEL || item == FryingPanMod.CAST_IRON_WOK
				|| item == FryingPanMod.REFRIGERATOR || item == FryingPanMod.WOK_BURNER
				|| item == FryingPanMod.MICROWAVE_CANNON || item == FryingPanMod.TOASTER_LAUNCHER
				|| item == FryingPanMod.ELECTRIC_CHAINSAW || item == FryingPanMod.PRESSURE_COOKER
				|| item == FryingPanMod.BONE_LADLE || item == FryingPanMod.ESPRESSO_MACHINE
				|| item == FryingPanMod.WAFFLE_IRON || item == FryingPanMod.NOODLE_MAKER
				|| item == FryingPanMod.FRY_BASKET || item == FryingPanMod.CHEF_CARVER
				|| item == FryingPanMod.ROTISSERIE_SKEWER || item == FryingPanMod.BREAD_KNIFE
				|| item == FryingPanMod.PURGATORY_CLEAVER
				|| item == FryingPanMod.GLUTTONY_SILVERWARE
				|| item == FryingPanMod.HOURGLASS_RUIN
				|| item == FryingPanMod.BANQUET_HARVESTER
				|| item == FryingPanMod.TWIN_CARVERS
				|| item == FryingPanMod.REVOLVING_SCYTHE
				|| item == FryingPanMod.ECLIPSE_CLEAVER;
	}

	/** 직접 그렸으면 true. false 면 바닐라가 그린다. */
	public static boolean render(HeldItemRenderer renderer, AbstractClientPlayerEntity player, float tickDelta,
			ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers,
			int light) {
		boolean right = player.getMainArm() == Arm.RIGHT;
		int side = right ? 1 : -1;
		long now = Util.getMeasuringTimeMs();
		Item weapon = item.getItem();
		if (weapon == FryingPanMod.KITCHEN_SHEARS) {
			Object motion = ShearClient.motionKey(player);
			float[] target = motion == null ? ShearClient.restPose() : ShearClient.firstPerson(player);
			float[] pose = BLENDER.update(weapon, motion, target, now);
			if (motion == null && !BLENDER.blending()) {
				return false;
			}
			ShearClient.renderFirstPerson(renderer, player, item, side, pose, matrices, vertexConsumers, light);
			return true;
		}
		Object motion = motionKey(weapon, player);
		float[] target = motion == null ? new float[] {0.0F, -0.6F * equipProgress, 0.0F, 0.0F, 0.0F, 0.0F}
				: pose(weapon, player, tickDelta);
		float[] pose = BLENDER.update(weapon, motion, target, now);
		if (motion == null && !BLENDER.blending()) {
			return false;
		}
		float pivot = weapon == FryingPanMod.CHINESE_CLEAVER || weapon == FryingPanMod.INDUCTION
				|| weapon == FryingPanMod.MEAT_TENDERIZER ? GRIP : 0.0F;
		matrices.push();
		matrices.translate(side * (0.56F + pose[0]), -0.52F + pose[1], -0.72F + pose[2]);
		matrices.translate(0.0F, pivot, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * pose[4]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * pose[5]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[3]));
		matrices.translate(0.0F, -pivot, 0.0F);
		renderer.renderItem(player, item, right ? ModelTransformationMode.FIRST_PERSON_RIGHT_HAND
				: ModelTransformationMode.FIRST_PERSON_LEFT_HAND, !right, matrices, vertexConsumers, light);
		matrices.pop();
		return true;
	}

	private static Object motionKey(Item weapon, AbstractClientPlayerEntity player) {
		if (weapon == FryingPanMod.CHINESE_CLEAVER) {
			return CleaverFirstPerson.motionKey(player);
		} else if (weapon == FryingPanMod.INDUCTION) {
			return InductionClient.motionKey(player);
		} else if (weapon == FryingPanMod.MEAT_TENDERIZER) {
			return HammerClient.motionKey(player);
		} else if (weapon == FryingPanMod.CHEESE_GRATER) {
			return GraterClient.motionKey(player);
		} else if (weapon == FryingPanMod.MEAT_HOOK) {
			return MeatHookClient.motionKey(player);
		} else if (weapon == FryingPanMod.PIZZA_CUTTER) {
			return PizzaClient.motionKey(player);
		} else if (weapon == FryingPanMod.PIZZA_WHEEL) {
			return WheelClient.motionKey(player);
		} else if (weapon == FryingPanMod.CAST_IRON_WOK) {
			return IronWokClient.motionKey(player);
		} else if (weapon == FryingPanMod.REFRIGERATOR) {
			return FridgeClient.motionKey(player);
		} else if (weapon == FryingPanMod.WOK_BURNER) {
			return WokClient.motionKey(player);
		} else if (weapon == FryingPanMod.MICROWAVE_CANNON) {
			return MicrowaveClient.motionKey(player);
		} else if (weapon == FryingPanMod.ELECTRIC_CHAINSAW) {
			return ChainsawClient.motionKey(player);
		} else if (weapon == FryingPanMod.PRESSURE_COOKER) {
			return PressureClient.motionKey(player);
		} else if (weapon == FryingPanMod.BONE_LADLE) {
			return LadleClient.motionKey(player);
		} else if (weapon == FryingPanMod.ESPRESSO_MACHINE) {
			return EspressoClient.motionKey(player);
		} else if (weapon == FryingPanMod.WAFFLE_IRON) {
			return WaffleClient.motionKey(player);
		} else if (weapon == FryingPanMod.NOODLE_MAKER) {
			return NoodleClient.motionKey(player);
		} else if (weapon == FryingPanMod.FRY_BASKET) {
			return BasketClient.motionKey(player);
		} else if (weapon == FryingPanMod.CHEF_CARVER) {
			return CarverClient.motionKey(player);
		} else if (weapon == FryingPanMod.ROTISSERIE_SKEWER) {
			return SkewerClient.motionKey(player);
		} else if (weapon == FryingPanMod.BREAD_KNIFE) {
			return BreadClient.motionKey(player);
		} else if (weapon == FryingPanMod.PURGATORY_CLEAVER) {
			return PurgatoryClient.motionKey(player);
		} else if (weapon == FryingPanMod.GLUTTONY_SILVERWARE) {
			return GluttonyClient.motionKey(player);
		} else if (weapon == FryingPanMod.HOURGLASS_RUIN) {
			return HourglassClient.motionKey(player);
		} else if (weapon == FryingPanMod.BANQUET_HARVESTER) {
			return HarvestClient.motionKey(player);
		} else if (weapon == FryingPanMod.TWIN_CARVERS) {
			return TwinClient.motionKey(player);
		} else if (weapon == FryingPanMod.REVOLVING_SCYTHE) {
			return RevolveClient.motionKey(player);
		} else if (weapon == FryingPanMod.ECLIPSE_CLEAVER) {
			return EclipseClient.motionKey(player);
		}
		return ToasterClient.motionKey(player);
	}

	private static float[] pose(Item weapon, AbstractClientPlayerEntity player, float tickDelta) {
		if (weapon == FryingPanMod.CHINESE_CLEAVER) {
			return CleaverFirstPerson.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.INDUCTION) {
			return InductionClient.firstPerson(player);
		} else if (weapon == FryingPanMod.MEAT_TENDERIZER) {
			return HammerClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.CHEESE_GRATER) {
			return GraterClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.MEAT_HOOK) {
			return MeatHookClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.PIZZA_CUTTER) {
			return PizzaClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.PIZZA_WHEEL) {
			return WheelClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.CAST_IRON_WOK) {
			return IronWokClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.REFRIGERATOR) {
			return FridgeClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.WOK_BURNER) {
			return WokClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.MICROWAVE_CANNON) {
			return MicrowaveClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.ELECTRIC_CHAINSAW) {
			return ChainsawClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.PRESSURE_COOKER) {
			return PressureClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.BONE_LADLE) {
			return LadleClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.ESPRESSO_MACHINE) {
			return EspressoClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.WAFFLE_IRON) {
			return WaffleClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.NOODLE_MAKER) {
			return NoodleClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.FRY_BASKET) {
			return BasketClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.CHEF_CARVER) {
			return CarverClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.ROTISSERIE_SKEWER) {
			return SkewerClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.BREAD_KNIFE) {
			return BreadClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.PURGATORY_CLEAVER) {
			return PurgatoryClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.GLUTTONY_SILVERWARE) {
			return GluttonyClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.HOURGLASS_RUIN) {
			return HourglassClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.BANQUET_HARVESTER) {
			return HarvestClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.TWIN_CARVERS) {
			return TwinClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.REVOLVING_SCYTHE) {
			return RevolveClient.firstPerson(player, tickDelta);
		} else if (weapon == FryingPanMod.ECLIPSE_CLEAVER) {
			return EclipseClient.firstPerson(player, tickDelta);
		}
		return ToasterClient.firstPerson(player, tickDelta);
	}
}
