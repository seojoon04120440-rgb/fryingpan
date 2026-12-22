package com.kinetic_ripper.client.render;

import com.kinetic_ripper.entity.GrappleHookEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 갈고리와, 손목에서 갈고리까지 이어지는 꼬인 강철 와이어. */
public class GrappleHookRenderer extends EntityRenderer<GrappleHookEntity> {
	private static final int SEGMENTS = 20;
	private static final float WIRE = 0.028f;

	public GrappleHookRenderer(EntityRendererFactory.Context context) {
		super(context);
	}

	@Override
	public Identifier getTexture(GrappleHookEntity entity) {
		return RipperGauntletRenderer.TEXTURE;
	}

	/** 갈고리가 화면 밖에 있어도 줄은 보여야 한다. */
	@Override
	public boolean shouldRender(GrappleHookEntity entity, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void render(GrappleHookEntity hook, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		if (!(hook.getOwner() instanceof PlayerEntity owner)) {
			return;
		}
		Vec3d origin = hook.getLerpedPos(tickDelta);
		Vec3d hand = muzzle(owner, tickDelta).subtract(origin);
		Vec3d dir = hook.isLatched() || hook.getVelocity().lengthSquared() < 1.0e-4 ? hand.negate() : hook.getVelocity();
		if (dir.lengthSquared() < 1.0e-5) {
			return;
		}
		dir = dir.normalize();
		VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(RipperGauntletRenderer.TEXTURE));

		matrices.push();
		matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z)));
		matrices.scale(0.11f, 0.11f, 0.11f);
		matrices.translate(0f, -2.6f, 0f);
		RipperGauntletRenderer.quads(RipperMesh.HOOK, matrices, out, light, OverlayTexture.DEFAULT_UV, 0xFFFFFF);
		matrices.pop();

		wire(hook, hand, dir.multiply(-0.28), tickDelta, matrices, out, light);
		super.render(hook, yaw, tickDelta, matrices, consumers, light);
	}

	private static void wire(GrappleHookEntity hook, Vec3d hand, Vec3d tail, float tickDelta, MatrixStack matrices, VertexConsumer out, int hookLight) {
		Vec3d line = tail.subtract(hand);
		double length = line.length();
		if (length < 0.05) {
			return;
		}
		Vec3d along = line.normalize();
		Vec3d a = along.crossProduct(Math.abs(along.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
		Vec3d b = along.crossProduct(a);
		// 날아가는 동안에는 느슨하게 출렁이고, 걸리면 팽팽해진다
		double slack = hook.isLatched() ? 0.012 : Math.min(0.35, length * 0.03);
		float time = hook.age + tickDelta;
		int handLight = WorldRenderer.getLightmapCoordinates(hook.getWorld(), BlockPos.ofFloored(hand.add(hook.getPos())));
		Vec3d previous = null;
		for (int i = 0; i <= SEGMENTS; i++) {
			double f = i / (double) SEGMENTS;
			double envelope = Math.sin(f * Math.PI) * slack;
			Vec3d point = hand.add(line.multiply(f))
					.add(a.multiply(Math.sin(f * 14 - time * 2.4) * envelope))
					.add(b.multiply(Math.cos(f * 11 - time * 2.1) * envelope));
			if (previous != null) {
				int light = i * 2 < SEGMENTS ? handLight : hookLight;
				float v = (float) (length / SEGMENTS * 3.0);
				strand(matrices, out, previous, point, a, b, WIRE, v, light);
			}
			previous = point;
		}
	}

	/** 네모 단면 관 한 토막. */
	private static void strand(MatrixStack matrices, VertexConsumer out, Vec3d p, Vec3d q, Vec3d a, Vec3d b, double w, float v, int light) {
		MatrixStack.Entry entry = matrices.peek();
		// 아틀라스의 밧줄 칸 (1, 1)
		float u0 = 0.26f, u1 = 0.31f, v0 = 0.26f, v1 = v0 + 0.22f * MathHelper.clamp(v / 4f, 0.2f, 1f);
		for (int i = 0; i < 4; i++) {
			Vec3d s = corner(a, b, i, w), t = corner(a, b, i + 1, w);
			Vec3d n = s.add(t).normalize();
			vertex(entry, out, p.add(s), u0, v0, n, light);
			vertex(entry, out, p.add(t), u1, v0, n, light);
			vertex(entry, out, q.add(t), u1, v1, n, light);
			vertex(entry, out, q.add(s), u0, v1, n, light);
		}
	}

	private static Vec3d corner(Vec3d a, Vec3d b, int i, double w) {
		double angle = Math.PI / 2 * i;
		return a.multiply(Math.cos(angle) * w).add(b.multiply(Math.sin(angle) * w));
	}

	private static void vertex(MatrixStack.Entry entry, VertexConsumer out, Vec3d p, float u, float v, Vec3d n, int light) {
		out.vertex(entry.getPositionMatrix(), (float) p.x, (float) p.y, (float) p.z).color(205, 208, 214, 255).texture(u, v)
				.overlay(OverlayTexture.DEFAULT_UV).light(light)
				.normal(entry.getNormalMatrix(), (float) n.x, (float) n.y, (float) n.z).next();
	}

	/** 와이어가 나오는 손목 위치 (월드 좌표). */
	private static Vec3d muzzle(PlayerEntity owner, float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		double side = owner.getMainArm() == Arm.RIGHT ? 1 : -1;
		if (owner == client.player && client.options.getPerspective().isFirstPerson()) {
			float yaw = owner.getYaw(tickDelta), pitch = owner.getPitch(tickDelta);
			Vec3d look = Vec3d.fromPolar(pitch, yaw), up = Vec3d.fromPolar(pitch - 90f, yaw);
			Vec3d right = look.crossProduct(up);
			return owner.getCameraPosVec(tickDelta).add(look.multiply(0.85)).add(right.multiply(0.42 * side)).add(up.multiply(-0.3));
		}
		float yaw = MathHelper.lerpAngleDegrees(tickDelta, owner.prevBodyYaw, owner.bodyYaw);
		Vec3d forward = Vec3d.fromPolar(0, yaw), right = Vec3d.fromPolar(0, yaw + 90f);
		Vec3d aim = owner.getRotationVec(tickDelta);
		// 어깨에서 시선 쪽으로 팔 길이만큼
		return owner.getLerpedPos(tickDelta).add(0, owner.isInSneakingPose() ? 1.05 : 1.32, 0)
				.add(right.multiply(0.42 * side)).add(forward.multiply(0.05)).add(aim.multiply(0.62));
	}
}
