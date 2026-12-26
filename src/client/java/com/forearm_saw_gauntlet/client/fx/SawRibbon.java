package com.forearm_saw_gauntlet.client.fx;

import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import com.forearm_saw_gauntlet.client.render.FirstPersonGauntlets;
import com.forearm_saw_gauntlet.client.render.GauntletMesh;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 톱니 리본 궤적. 팔뚝 바깥선(팔꿈치 → 손목 → 주먹 앞)이 지나간 자리를 이어 붙이고, 앞쪽 가장자리를 톱니로 자른다.
 * 큰 삼각 날 세 개의 끝은 밝은 줄 세 가닥을 남긴다.
 */
public final class SawRibbon {
	private static final int RED = 0xFF2E1C, EMBER = 0xFF6A34, HOT = 0xFFE6C8;
	/** 한 단면을 이루는 점: 팔꿈치 쪽, 손목, 주먹 앞, 톱니 끝, 그리고 삼각 날 끝 셋. */
	private static final int ELBOW = 0, WRIST = 1, FIST = 2, TOOTH = 3, FINS = 4, POINTS = 7;
	private static final float STEP = 0.1f;
	private static final int SAMPLES = 62;
	/** 톱니 하나의 길이와 높이 (팔 픽셀 단위). */
	private static final float TOOTH_LENGTH = 2.9f, TOOTH_HEIGHT = 3.4f;

	private static final Map<Integer, Deque<Section>> TRAILS = new HashMap<>();
	private static final Matrix4f INVERSE_VIEW = new Matrix4f();
	private static Vec3d camera = Vec3d.ZERO;

	private record Section(float time, float travelled, Vec3d[] points) {
	}

	private SawRibbon() {
	}

	public static void clear() {
		TRAILS.clear();
	}

	/** 날이 지나가는 구간. 여기서만 궤적이 남는다. */
	private static float from(Anim anim) {
		return switch (anim) {
			case SWING -> 0.32f;
			case RETURN -> 0.2f;
			case DASH -> 0.16f;
			case OVERLOAD -> 0.26f;
			default -> 2f;
		};
	}

	private static float to(Anim anim) {
		return switch (anim) {
			case SWING, RETURN -> 0.76f;
			case DASH -> 0.4f;
			case OVERLOAD -> 0.64f;
			default -> -1f;
		};
	}

	private static Vector3f[] line(Matrix4f m, boolean left) {
		float s = left ? -1f : 1f, x = GauntletMesh.RAIL_X, z = GauntletMesh.BLADE_Z;
		Vector3f[] out = new Vector3f[POINTS];
		out[ELBOW] = new Vector3f(x * s, -3f, z);
		out[WRIST] = new Vector3f(x * s, 8f, z);
		out[FIST] = new Vector3f((x + 1.2f) * s, 12f, z);
		out[TOOTH] = new Vector3f((x + 0.6f) * s, 13.4f, z);
		for (int i = 0; i < 3; i++) {
			float tilt = GauntletMesh.FIN_TILT;
			out[FINS + i] = new Vector3f((x + GauntletMesh.FIN_OUT * MathHelper.cos(tilt)) * s, GauntletMesh.FIN_Y[i] + GauntletMesh.FIN_BACK, z + GauntletMesh.FIN_OUT * MathHelper.sin(tilt));
		}
		for (Vector3f v : out) {
			m.transformPosition(v);
		}
		return out;
	}

	// ---- 1인칭 -----------------------------------------------------------

	/** 자세가 시간의 함수라서, 조금 전 시각들의 자세를 다시 계산해 이으면 프레임 수와 상관없이 매끈하다. */
	public static void firstPerson(ClientGauntletState state, Anim anim, float p, float open, boolean both, boolean mainLeft, Matrix4f matrix, VertexConsumerProvider consumers) {
		float from = from(anim), to = to(anim);
		if (p < from || open < 0.3f) {
			return;
		}
		float step = STEP / anim.length;
		int newest = MathHelper.floor(Math.min(p, to) / step);
		for (int i = 0; i < 2; i++) {
			boolean left = i == 1;
			if (!both && left != mainLeft || anim != Anim.OVERLOAD && !state.leads(left)) {
				continue;
			}
			List<Vector3f[]> lines = new ArrayList<>();
			List<Float> heat = new ArrayList<>();
			List<Float> travelled = new ArrayList<>();
			// 처음부터 지나온 거리를 재야 톱니가 제자리에 박혀 있다
			float distance = 0f;
			Vector3f last = null;
			int first = MathHelper.ceil(from / step);
			for (int k = first; k <= newest + 1; k++) {
				float at = k > newest ? Math.min(p, to) : k * step;
				Vector3f[] line = line(FirstPersonGauntlets.pose(state, anim, at, open, left), left);
				if (last != null) {
					distance += last.distance(line[FIST]);
				}
				last = line[FIST];
				float age = (p - at) / (step * SAMPLES);
				if (age < 1f) {
					lines.add(line);
					heat.add(1f - age);
					travelled.add(distance);
				}
			}
			draw(lines, heat, travelled, matrix, consumers, 0.9f);
		}
	}

	// ---- 3인칭 -----------------------------------------------------------

	public static void beginFrame(WorldRenderContext context) {
		context.matrixStack().peek().getPositionMatrix().invert(INVERSE_VIEW);
		camera = context.camera().getPos();
	}

	/** 그려진 팔의 행렬에서 날의 월드 위치를 읽어 둔다. */
	public static void record(PlayerEntity player, ClientGauntletState state, boolean left, Matrix4f arm) {
		Anim anim = state.anim();
		float p = state.progress();
		if (p < from(anim) || p > to(anim) || state.open() < 0.3f || anim != Anim.OVERLOAD && !state.leads(left)) {
			return;
		}
		Deque<Section> trail = TRAILS.computeIfAbsent(player.getId() * 2 + (left ? 1 : 0), id -> new ArrayDeque<>());
		float now = ClientGauntletState.now();
		if (!trail.isEmpty() && now - trail.peekFirst().time < 0.1f || state.frozen()) {
			return;
		}
		Vector3f[] line = line(new Matrix4f(INVERSE_VIEW).mul(arm), left);
		Vec3d[] points = new Vec3d[line.length];
		for (int i = 0; i < line.length; i++) {
			points[i] = camera.add(line[i].x, line[i].y, line[i].z);
		}
		// 프레임이 느려 단면이 듬성하면 사이를 채워 톱니가 뭉개지지 않게 한다
		Section previous = trail.peekFirst();
		int fill = previous == null || now - previous.time > 3f ? 1 : MathHelper.clamp((int) (previous.points[FIST].distanceTo(points[FIST]) / 0.05), 1, 24);
		for (int k = 1; k <= fill; k++) {
			float f = k / (float) fill;
			Vec3d[] mid = new Vec3d[POINTS];
			for (int i = 0; i < POINTS; i++) {
				mid[i] = fill == 1 ? points[i] : previous.points[i].lerp(points[i], f);
			}
			Section head = trail.peekFirst();
			float travelled = head == null ? 0f : head.travelled + (float) head.points[FIST].distanceTo(mid[FIST]);
			trail.addFirst(new Section(fill == 1 ? now : MathHelper.lerp(f, previous.time, now), travelled, mid));
		}
	}

	public static void renderWorld(WorldRenderContext context, VertexConsumerProvider.Immediate consumers) {
		float now = ClientGauntletState.now();
		Iterator<Deque<Section>> it = TRAILS.values().iterator();
		while (it.hasNext()) {
			Deque<Section> trail = it.next();
			while (!trail.isEmpty() && (now - trail.peekLast().time > 6f || now < trail.peekLast().time)) {
				trail.removeLast();
			}
			if (trail.isEmpty()) {
				it.remove();
				continue;
			}
			List<Vector3f[]> lines = new ArrayList<>();
			List<Float> heat = new ArrayList<>();
			List<Float> travelled = new ArrayList<>();
			for (Section section : trail) {
				travelled.add(section.travelled);
				Vector3f[] line = new Vector3f[POINTS];
				for (int i = 0; i < POINTS; i++) {
					line[i] = section.points[i].subtract(context.camera().getPos()).toVector3f();
				}
				lines.add(line);
				heat.add(1f - (now - section.time) / 6f);
			}
			draw(lines, heat, travelled, context.matrixStack().peek().getPositionMatrix(), consumers, 0.85f);
		}
	}

	// ---- 그리기 ----------------------------------------------------------

	private static void draw(List<Vector3f[]> lines, List<Float> heat, List<Float> travelled, Matrix4f matrix, VertexConsumerProvider consumers, float strength) {
		if (lines.size() < 2) {
			return;
		}
		// 톱니: 지나온 거리에 맞춰 천천히 솟았다가 뚝 떨어진다
		for (int i = 0; i < lines.size(); i++) {
			Vector3f[] line = lines.get(i);
			float pixel = line[ELBOW].distance(line[WRIST]) / 11f;
			float phase = travelled.get(i) / (TOOTH_LENGTH * pixel);
			Vector3f out = new Vector3f(line[TOOTH]).sub(line[FIST]).normalize();
			line[TOOTH].add(out.mul((phase - MathHelper.floor(phase)) * TOOTH_HEIGHT * pixel));
		}
		for (int pass = 0; pass < 2; pass++) {
			VertexConsumer out = consumers.getBuffer(pass == 0 ? FxLayers.COLOR : FxLayers.GLOW);
			float k = strength * (pass == 0 ? 0.85f : 0.4f);
			for (int i = 0; i + 1 < lines.size(); i++) {
				Vector3f[] a = lines.get(i), b = lines.get(i + 1);
				float ha = heat.get(i) * k, hb = heat.get(i + 1) * k;
				// 팔꿈치 쪽은 옅고 주먹 앞으로 갈수록 진하다
				quad(out, matrix, a[ELBOW], a[WRIST], b[WRIST], b[ELBOW], RED, RED, 0f, ha * 0.6f, hb * 0.6f, 0f);
				quad(out, matrix, a[WRIST], a[FIST], b[FIST], b[WRIST], RED, RED, ha * 0.6f, ha, hb, hb * 0.6f);
				quad(out, matrix, a[FIST], a[TOOTH], b[TOOTH], b[FIST], RED, EMBER, ha, ha, hb, hb);
				// 톱니 끝을 따라가는 가는 백열선
				Vector3f ea = new Vector3f(a[TOOTH]).lerp(a[FIST], 0.16f), eb = new Vector3f(b[TOOTH]).lerp(b[FIST], 0.16f);
				quad(out, matrix, ea, a[TOOTH], b[TOOTH], eb, EMBER, HOT, 0f, ha, hb, 0f);
				for (int f = 0; f < 3; f++) {
					Vector3f p = a[FINS + f], q = b[FINS + f];
					// 줄의 굵기는 팔 방향으로 준다
					Vector3f w = new Vector3f(a[FIST]).sub(a[ELBOW]).normalize().mul(0.017f * heat.get(i) * scale(a));
					Vector3f v = new Vector3f(b[FIST]).sub(b[ELBOW]).normalize().mul(0.017f * heat.get(i + 1) * scale(b));
					quad(out, matrix, new Vector3f(p).add(w), new Vector3f(p).sub(w), new Vector3f(q).sub(v), new Vector3f(q).add(v), HOT, HOT, ha, ha, hb, hb);
				}
			}
		}
	}

	/** 1인칭은 팔이 작게 그려지므로 줄도 그만큼 가늘게. */
	private static float scale(Vector3f[] line) {
		return line[ELBOW].distance(line[WRIST]) / 0.6f;
	}

	private static void quad(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int inner, int outer, float fa, float fb, float fc, float fd) {
		put(out, m, a, inner, fa);
		put(out, m, b, outer, fb);
		put(out, m, c, outer, fc);
		put(out, m, d, inner, fd);
	}

	private static void put(VertexConsumer out, Matrix4f m, Vector3f p, int color, float alpha) {
		out.vertex(m, p.x, p.y, p.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, MathHelper.clamp(Math.round(alpha * 255), 0, 255)).next();
	}
}
