package kr.telekinesis.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import kr.telekinesis.client.trail.TrailManager;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 보라색 빛 잔상 (Ribbon Trail).
 *
 * <p>기록된 좌표를 Catmull-Rom 으로 부드럽게 이은 뒤, 카메라를 향하는 띠를 3겹
 * (넓고 옅은 바이올렛 광륜 → 중간 → 가늘고 밝은 라벤더 심지) 으로 그린다.
 * 띠의 가장자리 알파를 0 으로 두고 <b>가산 합성(SRC_ALPHA, ONE)</b> 으로 겹쳐
 * 쉐이더 없이도 블룸처럼 번지는 발광을 낸다. 머리에는 방사형 플레어, 시전자 손목과
 * 대상 사이에는 일렁이는 염동 연결선을 그린다.</p>
 */
public final class RibbonTrailRenderer {
	/** {widthMul, alphaMul, r, g, b} */
	private static final float[][] LAYERS = {
			{3.0f, 0.13f, 0.50f, 0.18f, 1.00f},
			{1.5f, 0.34f, 0.68f, 0.38f, 1.00f},
			{0.5f, 0.85f, 0.95f, 0.88f, 1.00f},
	};
	private static final float[][] TETHER_LAYERS = {
			{2.6f, 0.18f, 0.55f, 0.22f, 1.00f},
			{0.6f, 0.60f, 0.90f, 0.80f, 1.00f},
	};
	private static final int SUBDIV = 4;

	private record Strip(List<Vec3d> pts, List<Float> alpha, float width, float[][] layers) {
	}

	private record Flare(Vec3d pos, float radius, float alpha) {
	}

	private RibbonTrailRenderer() {
	}

	public static void render(WorldRenderContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientWorld world = mc.world;
		MatrixStack ms = ctx.matrixStack();
		if (world == null || ms == null) return;

		float td = ctx.tickDelta();
		Camera camera = ctx.camera();
		Vec3d cam = camera.getPos();
		int clock = TrailManager.clock();

		List<Strip> strips = new ArrayList<>();
		List<Flare> flares = new ArrayList<>();

		for (TrailManager.Trail t : TrailManager.trails()) {
			List<Vec3d> pts = new ArrayList<>();
			List<Float> alpha = new ArrayList<>();
			for (TrailManager.Point p : t.points) {
				float age = (clock - p.born + td) / t.life;
				float a = 1f - age;
				if (a <= 0f) continue;
				pts.add(p.pos.subtract(cam));
				alpha.add((float) Math.pow(a, 1.4));
			}
			Entity e = world.getEntityById(t.entityId);
			Vec3d head = null;
			if (t.live && e != null) {
				head = e.getLerpedPos(td).add(0, e.getHeight() * 0.5, 0).subtract(cam);
				pts.add(head);
				alpha.add(1f);
			}
			if (pts.size() >= 2) {
				strips.add(smooth(pts, alpha, t.width, LAYERS));
			}
			if (head != null) {
				float pulse = 1f + 0.12f * MathHelper.sin((clock + td) * 0.45f + t.entityId);
				flares.add(new Flare(head, t.width * 3.2f * pulse, 0.42f));
				flares.add(new Flare(head, t.width * 1.1f * pulse, 0.75f));

				// 손목 → 대상 염동 연결선
				if (t.ownerId >= 0) {
					Entity owner = world.getEntityById(t.ownerId);
					if (owner instanceof LivingEntity living) {
						Vec3d from = wristRelative(mc, camera, living, td, cam);
						strips.add(tether(from, head, clock + td, t.entityId));
					}
				}
			}
		}
		if (strips.isEmpty() && flares.isEmpty()) return;

		Matrix4f mat = ms.peek().getPositionMatrix();

		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);

		Tessellator tess = Tessellator.getInstance();
		BufferBuilder buf = tess.getBuffer();
		buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		for (Strip s : strips) emitStrip(buf, mat, s);
		for (Flare f : flares) emitFlare(buf, mat, f);
		tess.draw();

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
	}

	// ---------------------------------------------------------------- 기하

	private static Strip smooth(List<Vec3d> p, List<Float> a, float width, float[][] layers) {
		int n = p.size();
		List<Vec3d> out = new ArrayList<>(n * SUBDIV + 1);
		List<Float> oa = new ArrayList<>(n * SUBDIV + 1);
		for (int i = 0; i < n - 1; i++) {
			Vec3d p0 = p.get(Math.max(0, i - 1));
			Vec3d p1 = p.get(i);
			Vec3d p2 = p.get(i + 1);
			Vec3d p3 = p.get(Math.min(n - 1, i + 2));
			for (int s = 0; s < SUBDIV; s++) {
				float t = s / (float) SUBDIV;
				out.add(catmullRom(p0, p1, p2, p3, t));
				oa.add(MathHelper.lerp(t, a.get(i), a.get(i + 1)));
			}
		}
		out.add(p.get(n - 1));
		oa.add(a.get(n - 1));
		return new Strip(out, oa, width, layers);
	}

	private static Vec3d catmullRom(Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3, float t) {
		double t2 = t * t;
		double t3 = t2 * t;
		return new Vec3d(
				cr(p0.x, p1.x, p2.x, p3.x, t, t2, t3),
				cr(p0.y, p1.y, p2.y, p3.y, t, t2, t3),
				cr(p0.z, p1.z, p2.z, p3.z, t, t2, t3));
	}

	private static double cr(double a, double b, double c, double d, double t, double t2, double t3) {
		return 0.5 * (2 * b + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t2 + (-a + 3 * b - 3 * c + d) * t3);
	}

	private static Strip tether(Vec3d from, Vec3d to, float time, int seed) {
		int n = 14;
		Vec3d dir = to.subtract(from);
		Vec3d side = dir.crossProduct(new Vec3d(0, 1, 0));
		if (side.lengthSquared() < 1.0e-6) side = new Vec3d(1, 0, 0);
		side = side.normalize();
		Vec3d up = side.crossProduct(dir).normalize();
		List<Vec3d> pts = new ArrayList<>(n + 1);
		List<Float> alpha = new ArrayList<>(n + 1);
		for (int i = 0; i <= n; i++) {
			float t = i / (float) n;
			float env = MathHelper.sin(t * MathHelper.PI); // 양 끝은 고정
			double w1 = MathHelper.sin(time * 0.55f + t * 9f + seed) * 0.07 * env;
			double w2 = MathHelper.cos(time * 0.43f + t * 7f + seed * 0.7f) * 0.07 * env;
			pts.add(from.add(dir.multiply(t)).add(side.multiply(w1)).add(up.multiply(w2)));
			float flicker = 0.75f + 0.25f * MathHelper.sin(time * 1.3f + t * 20f);
			alpha.add((0.25f + 0.75f * env) * 0.45f * flicker);
		}
		return new Strip(pts, alpha, 0.03f, TETHER_LAYERS);
	}

	private static void emitStrip(BufferBuilder buf, Matrix4f mat, Strip s) {
		List<Vec3d> q = s.pts();
		List<Float> a = s.alpha();
		int n = q.size();
		Vec3d[] side = new Vec3d[n];
		for (int i = 0; i < n; i++) {
			Vec3d tangent = q.get(Math.min(n - 1, i + 1)).subtract(q.get(Math.max(0, i - 1)));
			Vec3d sd = tangent.crossProduct(q.get(i));
			side[i] = sd.lengthSquared() < 1.0e-9 ? new Vec3d(0, 1, 0) : sd.normalize();
		}
		for (float[] layer : s.layers()) {
			float wm = layer[0], am = layer[1], r = layer[2], g = layer[3], b = layer[4];
			for (int i = 0; i < n - 1; i++) {
				float a0 = a.get(i) * am;
				float a1 = a.get(i + 1) * am;
				if (a0 <= 0.002f && a1 <= 0.002f) continue;
				float w0 = s.width() * wm * (0.3f + 0.7f * a.get(i));
				float w1 = s.width() * wm * (0.3f + 0.7f * a.get(i + 1));
				Vec3d c0 = q.get(i), c1 = q.get(i + 1);
				Vec3d l0 = c0.add(side[i].multiply(w0)), l1 = c1.add(side[i + 1].multiply(w1));
				Vec3d r0 = c0.subtract(side[i].multiply(w0)), r1 = c1.subtract(side[i + 1].multiply(w1));
				// 왼쪽 절반: 가장자리 0 → 중심 a
				v(buf, mat, l0, r, g, b, 0f);
				v(buf, mat, c0, r, g, b, a0);
				v(buf, mat, c1, r, g, b, a1);
				v(buf, mat, l1, r, g, b, 0f);
				// 오른쪽 절반
				v(buf, mat, c0, r, g, b, a0);
				v(buf, mat, r0, r, g, b, 0f);
				v(buf, mat, r1, r, g, b, 0f);
				v(buf, mat, c1, r, g, b, a1);
			}
		}
	}

	private static void emitFlare(BufferBuilder buf, Matrix4f mat, Flare f) {
		Vec3d view = f.pos();
		if (view.lengthSquared() < 1.0e-6) return;
		view = view.normalize();
		Vec3d right = view.crossProduct(new Vec3d(0, 1, 0));
		if (right.lengthSquared() < 1.0e-6) right = new Vec3d(1, 0, 0);
		right = right.normalize();
		Vec3d up = right.crossProduct(view).normalize();
		int seg = 12;
		boolean core = f.alpha() > 0.5f;
		float r = core ? 0.96f : 0.62f, g = core ? 0.88f : 0.32f, b = 1f;
		for (int i = 0; i < seg; i++) {
			double t0 = i * Math.PI * 2 / seg;
			double t1 = (i + 1) * Math.PI * 2 / seg;
			Vec3d e0 = f.pos().add(right.multiply(Math.cos(t0) * f.radius())).add(up.multiply(Math.sin(t0) * f.radius()));
			Vec3d e1 = f.pos().add(right.multiply(Math.cos(t1) * f.radius())).add(up.multiply(Math.sin(t1) * f.radius()));
			v(buf, mat, f.pos(), r, g, b, f.alpha());
			v(buf, mat, e0, r, g, b, 0f);
			v(buf, mat, e1, r, g, b, 0f);
			v(buf, mat, f.pos(), r, g, b, f.alpha());
		}
	}

	private static void v(BufferBuilder buf, Matrix4f mat, Vec3d p, float r, float g, float b, float a) {
		buf.vertex(mat, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).next();
	}

	// ---------------------------------------------------------------- 손목 위치

	private static Vec3d wristRelative(MinecraftClient mc, Camera camera, LivingEntity owner, float td, Vec3d cam) {
		boolean firstPerson = owner == mc.getCameraEntity() && mc.options.getPerspective().isFirstPerson();
		if (firstPerson) {
			float yaw = camera.getYaw() * MathHelper.RADIANS_PER_DEGREE;
			Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
			Vec3d right = new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
			return look.multiply(0.55).add(right.multiply(0.33)).add(0, -0.3, 0);
		}
		float bodyYaw = MathHelper.lerpAngleDegrees(td, owner.prevBodyYaw, owner.bodyYaw) * MathHelper.RADIANS_PER_DEGREE;
		Vec3d right = new Vec3d(-MathHelper.cos(bodyYaw), 0, -MathHelper.sin(bodyYaw));
		double h = owner.isInSneakingPose() ? 0.95 : 1.2;
		Vec3d look = owner.getRotationVec(td);
		return owner.getLerpedPos(td).add(0, h, 0).add(right.multiply(0.38)).add(look.multiply(0.22)).subtract(cam);
	}
}
