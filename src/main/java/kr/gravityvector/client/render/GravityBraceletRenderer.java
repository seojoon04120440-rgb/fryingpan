package kr.gravityvector.client.render;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.client.TrinketRenderer;
import kr.gravityvector.GravityVectorMod;
import kr.gravityvector.gravity.Gravity;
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

/** 왼쪽 손목의 강철 밴드 + 청록 발광 코어. 중력이 바뀌어 있으면 코어가 맥동한다. */
public class GravityBraceletRenderer implements TrinketRenderer {
	private static final Identifier TEXTURE = GravityVectorMod.id("textures/entity/gravity_band.png");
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

		matrices.push();
		TrinketRenderer.translateToLeftArm(matrices, (PlayerEntityModel<AbstractClientPlayerEntity>) contextModel, player);
		VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		MatrixStack.Entry entry = matrices.peek();
		Matrix4f pos = entry.getPositionMatrix();
		Matrix3f nrm = entry.getNormalMatrix();
		int overlay = OverlayTexture.DEFAULT_UV;
		float h = HALF;
		quad(vc, pos, nrm, light, overlay, h, Y0, h, h, Y1, -h, 1, 0, 0);    // 바깥 (+X, 왼팔)
		quad(vc, pos, nrm, light, overlay, -h, Y0, -h, -h, Y1, h, -1, 0, 0); // 안쪽
		quad(vc, pos, nrm, light, overlay, h, Y0, -h, -h, Y1, -h, 0, 0, -1); // 앞
		quad(vc, pos, nrm, light, overlay, -h, Y0, h, h, Y1, h, 0, 0, 1);    // 뒤

		boolean active = Gravity.isShifted(player);
		float pulse = active ? 0.7f + 0.3f * MathHelper.sin((player.age + tickDelta) * 0.4f) : 1f;
		int c = (int) (255 * pulse);
		int gemLight = LightmapTextureManager.MAX_LIGHT_COORDINATE;
		float gy = (Y0 + Y1) * 0.5f;
		float gs = active ? 0.055f : 0.048f;
		float gx = h + 0.012f;
		vc.vertex(pos, gx, gy - gs, gs).color(c, c, c, 255).texture(0f, 0.75f).overlay(overlay).light(gemLight).normal(nrm, 1, 0, 0).next();
		vc.vertex(pos, gx, gy + gs, gs).color(c, c, c, 255).texture(0f, 0.5f).overlay(overlay).light(gemLight).normal(nrm, 1, 0, 0).next();
		vc.vertex(pos, gx, gy + gs, -gs).color(c, c, c, 255).texture(0.25f, 0.5f).overlay(overlay).light(gemLight).normal(nrm, 1, 0, 0).next();
		vc.vertex(pos, gx, gy - gs, -gs).color(c, c, c, 255).texture(0.25f, 0.75f).overlay(overlay).light(gemLight).normal(nrm, 1, 0, 0).next();
		matrices.pop();
	}

	private static void quad(VertexConsumer vc, Matrix4f pos, Matrix3f nrm, int light, int overlay,
							 float x0, float y0, float z0, float x1, float y1, float z1,
							 float nx, float ny, float nz) {
		vc.vertex(pos, x0, y1, z0).color(255, 255, 255, 255).texture(0f, 0.5f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x0, y0, z0).color(255, 255, 255, 255).texture(0f, 0f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x1, y0, z1).color(255, 255, 255, 255).texture(1f, 0f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
		vc.vertex(pos, x1, y1, z1).color(255, 255, 255, 255).texture(1f, 0.5f).overlay(overlay).light(light).normal(nrm, nx, ny, nz).next();
	}
}
