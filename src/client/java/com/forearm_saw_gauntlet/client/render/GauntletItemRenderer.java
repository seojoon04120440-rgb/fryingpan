package com.forearm_saw_gauntlet.client.render;

import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

/** 인벤토리·바닥·액자의 모습. 자리와 각도는 models/item 의 display 값이 정한다. 플레이어가 찬 모습은 WornGauntletsFeature 가 그린다. */
public final class GauntletItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
	private static final float PX = 1f / 16f;

	@Override
	public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		boolean thirdPerson = mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND || mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND;
		if (thirdPerson && wornByPlayer(stack)) {
			return;
		}
		float open = ForearmSawGauntletItem.isDeployed(stack) ? 1f : 0f;
		matrices.push();
		matrices.translate(0.5f, 0.5f, 0.5f);
		if (thirdPerson) {
			// 좀비처럼 손에 든 다른 생물: 손 좌표를 팔 좌표로 되돌려 팔뚝에 끼운다
			boolean right = mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND;
			matrices.translate(right ? -PX : PX, -0.125f, 0.625f);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-180f));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
			matrices.scale(PX, PX, PX);
			matrices.translate(right ? -1f : 1f, 0f, 0f);
			GauntletPainter.draw(matrices, consumers, open, 0.3f, !right, false, light, overlay);
		} else {
			matrices.scale(PX, PX, PX);
			matrices.translate(1.2f, -4.6f, 0f);
			GauntletPainter.draw(matrices, consumers, open, 0.3f, false, mode == ModelTransformationMode.GUI, light, overlay);
		}
		matrices.pop();
	}

	private static boolean wornByPlayer(ItemStack stack) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world != null) {
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if (player.getMainHandStack() == stack) {
					return true;
				}
			}
		}
		return false;
	}
}
