package kr.telekinesis.client.render;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.client.TrinketRenderer;
import kr.telekinesis.TelekinesisMod;
import kr.telekinesis.client.trail.TrailManager;
import kr.telekinesis.item.TelekineticBraceletItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 오른쪽 손목에 감긴 황동 밴드 + 발광 코어 보석 (3인칭/다른 플레이어에게 보임).
 * 염력을 쓰는 중이면 보석이 맥동한다.
 */
public class BraceletTrinketRenderer implements TrinketRenderer {
	private static final Identifier[] TEXTURES = {
			TelekinesisMod.id("textures/entity/bracelet_band_amethyst.png"),
			TelekinesisMod.id("textures/entity/bracelet_band_diamond.png"),
			TelekinesisMod.id("textures/entity/bracelet_band_netherite.png"),
	};

	// 팔 아래 끝(손) 기준. 모델 공간에서 -Y 가 어깨 쪽.
	private static final float HALF = 0.145f;
	private static final float Y0 = -0.24f;
	private static final float Y1 = -0.10f;

	@Override
	@SuppressWarnings("unchecked")
	public void render(ItemStack stack, SlotReference slotReference, EntityModel<? extends LivingEntity> contextModel,
					   MatrixStack matrices, VertexConsumerProvider vcp, int light, LivingEntity entity,
					   float limbAngle, float limbDistance, float tickDelta, float animationProgress,
					   float headYaw, float headPitch) {
		if (!(entity instanceof AbstractClientPlayerEntity player)) return;
		if (!(contextModel instanceof PlayerEntityModel<?>)) return;
		if (!(stack.getItem() instanceof TelekineticBraceletItem bracelet)) return;

		matrices.push();
		TrinketRenderer.translateToRightArm(matrices, (PlayerEntityModel<AbstractClientPlayerEntity>) contextModel, player);

		Identifier tex = TEXTURES[bracelet.getCore().ordinal()];
		VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(tex));
		MatrixStack.Entry entry = matrices.peek();
		Matrix4f pos = entry.getPositionMatrix();
		Matrix3f nrm = entry.getNormalMatrix();
		int overlay = OverlayTexture.DEFAULT_UV;

		float h = HALF;
		// 밴드 네 면 (텍스처 위쪽 절반: v 0..0.5)
		quad(vc, pos, nrm, light, overlay, -h, Y0, -h, -h, Y1, h, -1, 0, 0); // 바깥 (-X)
		quad(vc, pos, nrm, light, overlay, h, Y0, h, h, Y1, -h, 1, 0, 0);    // 안쪽 (+X)
		quad(vc, pos, nrm, light, overlay, h, Y0, -h, -h, Y1, -h, 0, 0, -1); // 앞
		quad(vc, pos, nrm, light, overlay, -h, Y0, h, h, Y1, h, 0, 0, 1);    // 뒤

		// 바깥쪽 코어 보석 (발광, 사용 중 맥동)
		boolean active = TrailManager.isHeld(player.getId()) || isUsing(player);
		float pulse = active ? 0.75f + 0.25f * MathHelper.sin((player.age + tickDelta) * 0.5f) : 1f;
		int gemLight = LightmapTextureManager.MAX_LIGHT_COORDINATE;
		float gy = (Y0 + Y1) * 0.5f;
		float gs = 0.05f * (active ? 1.1f : 1f);
		float gx = -h - 0.012f;
		int c = (int) (255 * pulse);
		vc.vertex(pos, gx, gy - gs, -gs).color(c, c, c, 255).texture(0f, 0.75f).overlay(overlay).light(gemLight).normal(nrm, -1, 0, 0).next();
		vc.vertex(pos, gx, gy + gs, -gs).color(c, c, c, 255).texture(0f, 0.5f).overlay(overlay).light(gemLight).normal(nrm, -1, 0, 0).next();
		vc.vertex(pos, gx, gy + gs, gs).color(c, c, c, 255).texture(0.25f, 0.5f).overlay(overlay).light(gemLight).normal(nrm, -1, 0, 0).next();
		vc.vertex(pos, gx, gy - gs, gs).color(c, c, c, 255).texture(0.25f, 0.75f).overlay(overlay).light(gemLight).normal(nrm, -1, 0, 0).next();

		matrices.pop();
	}

	private static boolean isUsing(AbstractClientPlayerEntity player) {
		for (TrailManager.Trail t : TrailManager.trails()) {
			if (t.live && t.ownerId == player.getId()) return true;
		}
		return false;
	}

	/** (x0,y0,z0) 아래쪽 한 모서리 → (x1,y1,z1) 위쪽 반대 모서리, 세로 사각형. */
	private static void quad(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, int light, int overlay,
							 float x0, float y0, float z0, float x1, float y1, float z1,
							 float nx, float ny, float nz) {
		vc.vertex(pos, x0, y1, z0).color(255, 255, 255, 255).texture(0f, 0.5f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x0, y0, z0).color(255, 255, 255, 255).texture(0f, 0f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x1, y0, z1).color(255, 255, 255, 255).texture(1f, 0f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x1, y1, z1).color(255, 255, 255, 255).texture(1f, 0.5f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
	}
}
