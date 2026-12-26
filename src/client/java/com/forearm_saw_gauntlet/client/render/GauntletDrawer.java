package com.forearm_saw_gauntlet.client.render;

import java.util.List;

/** 부품을 전개 정도에 맞춰 늘어놓는다. 그리는 일은 받은 쪽이 한다. 마인크래프트 클래스를 쓰지 않는다. */
public final class GauntletDrawer {
	@FunctionalInterface
	public interface Sink {
		/** @param local 부품 좌표 → 팔 좌표 (3x4, 행 우선) */
		void part(List<GauntletMesh.Quad> mesh, float[] local);
	}

	private static final float[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

	private GauntletDrawer() {
	}

	/**
	 * @param open 전개 정도 0(수납)~1. 손목 쪽 날부터 차례로 나오고, 띠는 팔꿈치 쪽에서 풀려 주먹을 감싸고 돌아온다
	 * @param run 톱날 띠가 흐른 마디 수. 소수 부분만 쓰인다
	 */
	public static void draw(float open, float run, Sink sink) {
		sink.part(GauntletMesh.BRACER, IDENTITY);
		float push = step(open, 0f, 0.35f);
		sink.part(GauntletMesh.PISTON, move(0, push * 2.1f, 0));
		if (open <= 0.001f) {
			return;
		}
		for (int i = 0; i < GauntletMesh.FIN_Y.length; i++) {
			float k = overshoot(step(open, 0.12f + i * 0.16f, 0.5f + i * 0.16f));
			if (k <= 0) {
				continue;
			}
			// 날집 안에 누워 있던 날이 밀려 나오며 선다
			float a = (1 - k) * 0.62f;
			float c = (float) Math.cos(a), s = (float) Math.sin(a);
			float x = GauntletMesh.RAIL_X + (1 - k) * 4.4f;
			sink.part(GauntletMesh.FIN, fin(c, s, x, GauntletMesh.FIN_Y[i], GauntletMesh.FIN_TILT * k));
		}
		float reach = step(open, 0.05f, 0.95f) * GauntletMesh.LOOP_LENGTH;
		float shift = run - (float) Math.floor(run);
		for (int i = 0; i < GauntletMesh.LINKS; i++) {
			float at = (i + shift) * GauntletMesh.LINK_STEP;
			float k = Math.min(1f, (reach - at) / 1.5f) * Math.min(1f, Math.min(at + 0.15f, GauntletMesh.LOOP_LENGTH - at) / 0.5f);
			if (k <= 0.02f) {
				continue;
			}
			float[] p = GauntletMesh.loop(at);
			float c = (float) Math.cos(p[2]) * k, s = (float) Math.sin(p[2]) * k;
			sink.part(p[3] > 0.5f ? GauntletMesh.LINK : GauntletMesh.LINK_SMOOTH,
					new float[] {c, s, 0, p[0], -s, c, 0, p[1], 0, 0, k, GauntletMesh.BLADE_Z});
		}
	}

	/** 날집에서 선 각도(c, s) 다음에 y 축으로 tilt 만큼 들어 올린다. */
	private static float[] fin(float c, float s, float x, float y, float tilt) {
		float ct = (float) Math.cos(tilt), st = (float) Math.sin(tilt);
		return new float[] {ct * c, -ct * s, -st, x, s, c, 0, y, st * c, -st * s, ct, GauntletMesh.BLADE_Z};
	}

	private static float[] move(float x, float y, float z) {
		return new float[] {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
	}

	private static float step(float v, float a, float b) {
		float t = Math.max(0, Math.min(1, (v - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	/** 철컥 하고 살짝 지나쳤다 돌아온다. */
	private static float overshoot(float t) {
		return t + (float) Math.sin(t * Math.PI) * 0.12f * t;
	}
}
