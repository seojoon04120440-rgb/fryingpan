package com.forearm_saw_gauntlet.client.render;

import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.fx.SawRibbon;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;

/** 3인칭: 두 팔뚝에 건틀릿을 채우고, 휘두르는 동안 날이 지나간 자리를 리본에 넘긴다. */
public class WornGauntletsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	public WornGauntletsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
			float tickDelta, float animationProgress, float headYaw, float headPitch) {
		if (!ForearmSawGauntletItem.isHeld(player) || player.isInvisible()) {
			return;
		}
		ClientGauntletState state = ClientGauntletState.of(player);
		float center = "slim".equals(player.getModel()) ? 0.5f : 1f;
		// 갑옷 소매를 입었으면 그 위로 덮는다
		float fit = player.getEquippedStack(EquipmentSlot.CHEST).isEmpty() ? 1f : 1.13f;
		for (int i = 0; i < 2; i++) {
			boolean left = i == 1;
			ModelPart arm = left ? getContextModel().leftArm : getContextModel().rightArm;
			matrices.push();
			arm.rotate(matrices);
			matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
			matrices.translate(left ? center : -center, 0f, 0f);
			matrices.scale(fit, 1f, fit);
			GauntletPainter.draw(matrices, consumers, state.open(), state.run(), left, false, light, OverlayTexture.DEFAULT_UV);
			// 인벤토리 화면의 인형은 기록하지 않는다
			if (MinecraftClient.getInstance().currentScreen == null) {
				SawRibbon.record(player, state, left, matrices.peek().getPositionMatrix());
			}
			matrices.pop();
		}
	}
}
