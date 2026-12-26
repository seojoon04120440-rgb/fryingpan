package com.forearm_saw_gauntlet.client.render;

import java.util.ArrayList;
import java.util.List;

/**
 * 코드로 만드는 건틀릿 모양. 마인크래프트 클래스를 쓰지 않아서 tools/Preview 로 게임 밖에서도 그려 볼 수 있다.
 *
 * <p>오른팔 기준 픽셀 좌표(1/16 블록), 원점은 팔 중심축이다.
 * y+ = 주먹 쪽, x- = 바깥쪽(새끼손가락 쪽), z- = 손등을 위로 하고 팔을 뻗었을 때 위쪽. 왼팔은 x 를 뒤집어 그린다.
 *
 * <p>모양은 사용자가 사진에 그린 빨간 선을 따른다: 팔뚝 바깥선 → 주먹 앞을 감싸고 → 안쪽선으로 돌아오는 한 줄의 톱날 띠와,
 * 바깥선에서 팔꿈치 쪽으로 누운 큰 삼각 날 세 개. 손가락 사이에서 나오는 날은 없다.
 */
public final class GauntletMesh {
	/** 텍스처 아틀라스(4x4 칸) 번호. */
	public static final int BRASS = 0, DARK = 1, PLATE = 2, STEEL = 3, EDGE = 4, RED = 5, CYAN = 6, LEATHER = 7, COPPER = 8, BRASS_DARK = 9;

	public static final class Quad {
		public final float[] pos = new float[12];
		public final float[] uv = new float[8];
		public float nx, ny, nz;
		/** 어두운 곳에서도 빛나는 면. */
		public boolean glow;
	}

	/** 띠와 날이 놓이는 높이. */
	public static final float BLADE_Z = -0.7f;
	public static final float RAIL_X = -3.75f;
	/** 큰 삼각 날 세 개의 뿌리 위치 (손목 → 팔꿈치). */
	public static final float[] FIN_Y = {7.5f, 4.3f, 1.1f};
	/** 삼각 날이 손등 쪽으로 들린 각도(라디안). 1인칭에서 세 날이 다 보이게 한다. */
	public static final float FIN_TILT = 0.42f;
	/** 삼각 날 끝 (뿌리 기준). */
	public static final float FIN_OUT = -5.0f, FIN_BACK = -3.9f;

	public static final List<Quad> BRACER = new ArrayList<>();
	public static final List<Quad> PISTON = new ArrayList<>();
	public static final List<Quad> FIN = new ArrayList<>();
	/** 톱날 띠 한 마디. y+ = 진행 방향, x- = 바깥. 이빨이 있는 것과 없는 것. */
	public static final List<Quad> LINK = new ArrayList<>();
	public static final List<Quad> LINK_SMOOTH = new ArrayList<>();

	private static final float[][] LOOP;
	private static final float[] LOOP_AT;
	public static final float LOOP_LENGTH;
	public static final float LINK_STEP = 1.06f;
	public static final int LINKS;

	static {
		// 바깥선 → 주먹 앞 → 안쪽선. 주먹 쪽은 모서리를 둥글린다
		List<float[]> p = new ArrayList<>();
		p.add(new float[] {RAIL_X, -0.6f});
		p.add(new float[] {RAIL_X, 8.0f});
		float[][] c = {{RAIL_X, 8.0f}, {RAIL_X, 11.0f}, {-0.1f, 11.3f}, {3.5f, 11.0f}, {3.5f, 8.0f}};
		for (int i = 1; i <= 8; i++) {
			p.add(bezier(c[0], c[1], c[2], i / 8f));
		}
		for (int i = 1; i <= 8; i++) {
			p.add(bezier(c[2], c[3], c[4], i / 8f));
		}
		p.add(new float[] {3.4f, 1.2f});
		LOOP = p.toArray(new float[0][]);
		LOOP_AT = new float[LOOP.length];
		for (int i = 1; i < LOOP.length; i++) {
			LOOP_AT[i] = LOOP_AT[i - 1] + (float) Math.hypot(LOOP[i][0] - LOOP[i - 1][0], LOOP[i][1] - LOOP[i - 1][1]);
		}
		LOOP_LENGTH = LOOP_AT[LOOP.length - 1];
		LINKS = (int) (LOOP_LENGTH / LINK_STEP);
		bracer(BRACER);
		piston(PISTON);
		fin(FIN);
		link(LINK, 0.62f);
		link(LINK_SMOOTH, 0f);
	}

	private GauntletMesh() {
	}

	/** 띠 위의 자리. {x, y, 진행 방향 각(라디안, y+ 에서 x+ 로), 이빨 크기 0~1}. */
	public static float[] loop(float s) {
		s = Math.max(0, Math.min(LOOP_LENGTH - 0.001f, s));
		int i = 1;
		while (i < LOOP.length - 1 && LOOP_AT[i] < s) {
			i++;
		}
		float f = (s - LOOP_AT[i - 1]) / (LOOP_AT[i] - LOOP_AT[i - 1]);
		float dx = LOOP[i][0] - LOOP[i - 1][0], dy = LOOP[i][1] - LOOP[i - 1][1];
		float y = LOOP[i - 1][1] + dy * f;
		// 주먹 앞면에는 이빨을 두지 않는다
		float tooth = Math.max(0f, Math.min(1f, (9.4f - y) / 1.4f));
		return new float[] {LOOP[i - 1][0] + dx * f, y, (float) Math.atan2(dx, dy), tooth};
	}

	private static float[] bezier(float[] a, float[] b, float[] c, float t) {
		float u = 1 - t;
		return new float[] {u * u * a[0] + 2 * u * t * b[0] + t * t * c[0], u * u * a[1] + 2 * u * t * b[1] + t * t * c[1]};
	}

	// ---- 부품 ------------------------------------------------------------

	private static void bracer(List<Quad> o) {
		float[][] p = {{-1.0f, 2.45f}, {-0.7f, 2.85f}, {0.2f, 2.9f}, {0.4f, 2.62f}, {3.0f, 2.62f}, {3.2f, 2.78f}, {4.0f, 2.78f}, {4.2f, 2.62f}, {6.8f, 2.58f},
				{7.0f, 2.86f}, {7.9f, 2.8f}, {8.2f, 2.45f}};
		int[] m = {BRASS, BRASS, DARK, PLATE, BRASS_DARK, BRASS_DARK, BRASS_DARK, PLATE, DARK, BRASS, BRASS};
		for (int i = 0; i + 1 < p.length; i++) {
			sleeve(o, p[i][0], p[i][1], p[i + 1][0], p[i + 1][1], m[i]);
		}
		ring(o, -1.0f, 2.45f, 2.27f, -1);
		ring(o, 8.2f, 2.45f, 2.27f, 1);
		// 바깥쪽 날집: 접힌 날이 들어가는 홈이 있는 황동 등뼈
		box(o, -3.55f, -0.9f, -1.75f, -2.5f, 8.3f, -1.05f, BRASS);
		box(o, -3.55f, -0.9f, -0.35f, -2.5f, 8.3f, 0.35f, BRASS);
		box(o, -3.2f, -0.7f, -1.06f, -2.6f, 8.1f, -0.34f, DARK);
		for (float y : FIN_Y) {
			// 삼각 날 경첩
			box(o, -3.72f, y - 0.55f, -1.95f, -2.6f, y + 0.55f, 0.55f, DARK);
			cylinder(o, 2, -3.1f, y, -2.12f, 0.72f, 0.36f, 8, BRASS_DARK);
		}
		// 래칫 톱니: 날집 윗면을 따라
		for (int i = 0; i < 9; i++) {
			float y = -0.4f + i * 0.93f;
			quadBoth(o, BRASS_DARK, -3.35f, y, -1.74f, -2.75f, y, -1.74f, -2.75f, y + 0.55f, -2.02f, -3.35f, y + 0.55f, -2.02f);
			box(o, -3.35f, y + 0.5f, -2.02f, -2.75f, y + 0.62f, -1.7f, BRASS_DARK);
		}
		// 윗면: 겹친 장갑판과 피스톤 받침
		wedge(o, -1.75f, 0.1f, -3.35f, 1.6f, 3.3f, -2.5f, 0.3f, PLATE);
		wedge(o, -1.55f, 3.5f, -3.25f, 1.4f, 7.2f, -2.5f, 0.3f, PLATE);
		box(o, -1.0f, 0.4f, -3.85f, 0.9f, 0.95f, -3.2f, BRASS);
		box(o, -1.0f, 2.75f, -3.85f, 0.9f, 3.35f, -3.2f, BRASS);
		cylinder(o, 1, -0.05f, -3.95f, 0.2f, 3.6f, 0.62f, 10, COPPER);
		cylinder(o, 1, -0.05f, -3.95f, 3.45f, 3.85f, 0.74f, 10, BRASS);
		cylinder(o, 1, -0.05f, -3.95f, -0.05f, 0.25f, 0.74f, 10, BRASS);
		// 상태 창
		box(o, -0.75f, 6.0f, -3.5f, 0.6f, 6.75f, -3.2f, DARK);
		glow(o, () -> box(o, -0.6f, 6.15f, -3.56f, 0.45f, 6.6f, -3.45f, CYAN));
		// 안쪽 띠 물림쇠와 가죽끈
		box(o, 2.5f, 0.6f, -1.6f, 3.2f, 2.0f, 0.2f, BRASS);
		box(o, -2.72f, 1.2f, 0.9f, 2.72f, 2.3f, 2.74f, LEATHER);
		box(o, -2.72f, 5.0f, 0.9f, 2.72f, 6.1f, 2.74f, LEATHER);
		box(o, -0.6f, 1.05f, 2.6f, 0.6f, 2.45f, 2.95f, BRASS);
		box(o, -0.6f, 4.85f, 2.6f, 0.6f, 6.25f, 2.95f, BRASS);
		for (int s = -1; s <= 1; s += 2) {
			for (float y : new float[] {-0.25f, 7.45f}) {
				cylinder(o, 2, s * 1.75f, y, -3.0f, -2.7f, 0.26f, 6, BRASS_DARK);
				cylinder(o, 2, s * 1.75f, y, 2.7f, 3.0f, 0.26f, 6, BRASS_DARK);
			}
		}
	}

	/** 전개할 때 앞으로 밀려 나오는 피스톤 봉. */
	private static void piston(List<Quad> o) {
		cylinder(o, 1, -0.05f, -3.95f, 0.4f, 4.6f, 0.34f, 8, STEEL);
		cylinder(o, 1, -0.05f, -3.95f, 4.5f, 5.0f, 0.58f, 8, BRASS);
	}

	/** 원점 = 경첩. 팔꿈치 쪽 바깥으로 누운 삼각 날. 앞날은 살짝 볼록하고 톱니가 있다. */
	private static void fin(List<Quad> o) {
		List<float[]> e = new ArrayList<>();
		// 앞날: 뿌리 앞 → 끝. 톱니 다섯
		float ax = 0.35f, ay = 1.75f, bx = FIN_OUT, by = FIN_BACK;
		int teeth = 5;
		for (int i = 0; i < teeth; i++) {
			float t0 = i / (float) teeth, t1 = (i + 0.72f) / teeth;
			e.add(front(ax, ay, bx, by, t0, 0f));
			e.add(front(ax, ay, bx, by, t1, 0.34f - 0.03f * i));
		}
		e.add(new float[] {bx, by});
		int front = e.size() - 1;
		// 뒷날: 오목하게 뿌리로
		for (int i = 1; i <= 5; i++) {
			float t = i / 5f;
			e.add(new float[] {bx + (0.35f - bx) * t, by + (-1.5f - by) * t + (float) Math.sin(t * Math.PI) * 0.42f});
		}
		int n = e.size();
		float h = 0.24f;
		// 안쪽 평평한 면: 뿌리에서 끝으로 가는 중심선 쪽으로 오므린다
		float[][] in = new float[n][];
		for (int i = 0; i < n; i++) {
			float[] q = e.get(i);
			float t = Math.max(0, Math.min(1, (q[0] - 0.35f) / (bx - 0.35f)));
			float cx = 0.35f + (bx - 0.35f) * t * 0.9f, cy = -0.1f + (by + 0.1f) * t * 0.93f;
			float k = 0.36f;
			in[i] = new float[] {cx + (q[0] - cx) * (1 - k), cy + (q[1] - cy) * (1 - k)};
		}
		float[] c = {-1.6f, -1.1f, 0};
		for (int s = -1; s <= 1; s += 2) {
			float z = s * h;
			float[] ref = {-1.6f, -1.1f, -s * 5};
			for (int i = 0; i < n - 1; i++) {
				float[] a = e.get(i), b = e.get(i + 1);
				quad(o, EDGE, ref, a[0], a[1], 0, b[0], b[1], 0, in[i + 1][0], in[i + 1][1], z, in[i][0], in[i][1], z);
			}
			// 평평한 면은 앞줄과 뒷줄을 이어 채운다
			for (int i = 0; i < front; i++) {
				int j0 = n - 1 - Math.round(i * (n - 1 - front) / (float) front), j1 = n - 1 - Math.round((i + 1) * (n - 1 - front) / (float) front);
				quad(o, STEEL, ref, in[i][0], in[i][1], z, in[i + 1][0], in[i + 1][1], z, in[j1][0], in[j1][1], z, in[j0][0], in[j0][1], z);
			}
			// 날 한가운데의 붉은 홈
			glow(o, () -> quad(o, RED, ref, -0.3f, 0.30f, z * 1.12f, -3.5f, -2.3f, z * 1.12f, -3.4f, -2.6f, z * 1.12f, -0.3f, -0.22f, z * 1.12f));
		}
		box(o, -0.25f, -1.3f, -0.42f, 0.7f, 1.2f, 0.42f, BRASS_DARK);
		if (c[2] != 0) {
			throw new IllegalStateException();
		}
	}

	private static float[] front(float ax, float ay, float bx, float by, float t, float out) {
		float dx = bx - ax, dy = by - ay, l = (float) Math.hypot(dx, dy);
		// 앞날 바깥 방향 = 손끝·바깥쪽
		float nx = dy / l, ny = -dx / l, bow = (float) Math.sin(t * Math.PI) * 0.62f + out;
		return new float[] {ax + dx * t + nx * bow, ay + dy * t + ny * bow};
	}

	private static void link(List<Quad> o, float tooth) {
		float l = LINK_STEP * 0.46f, w = 0.24f, h = 0.62f;
		box(o, -w, -l, -h, w, l, h, STEEL);
		box(o, -w - 0.07f, -l * 0.45f, -h - 0.1f, w + 0.07f, l * 0.45f, h + 0.1f, DARK);
		glow(o, () -> box(o, -w - 0.1f, -l, -0.12f, w + 0.02f, l, 0.12f, RED));
		if (tooth > 0) {
			float[] c = {-w, 0, 0};
			float x = -w - tooth, back = -l * 0.95f;
			for (int s = -1; s <= 1; s += 2) {
				quad(o, EDGE, new float[] {-w, 0, -s * 3}, -w, l, s * 0.34f, x, back, s * 0.05f, -w, -l, s * 0.34f, -w, -l, s * 0.34f);
			}
			quad(o, EDGE, c, -w, l, -0.34f, -w, l, 0.34f, x, back, 0.05f, x, back, -0.05f);
			quad(o, EDGE, c, x, back, -0.05f, x, back, 0.05f, -w, -l, 0.34f, -w, -l, -0.34f);
		}
	}

	// ---- 기본 도형 -------------------------------------------------------

	private static void glow(List<Quad> o, Runnable shape) {
		int from = o.size();
		shape.run();
		for (int i = from; i < o.size(); i++) {
			o.get(i).glow = true;
		}
	}

	private static float[][] octagon(float h) {
		float c = h - h * 0.3f;
		return new float[][] {{-c, -h}, {c, -h}, {h, -c}, {h, c}, {c, h}, {-c, h}, {-h, c}, {-h, -c}};
	}

	private static void sleeve(List<Quad> o, float y0, float h0, float y1, float h1, int mat) {
		float[][] a = octagon(h0), b = octagon(h1);
		float[] ref = {0, (y0 + y1) / 2, 0};
		for (int i = 0; i < 8; i++) {
			int j = (i + 1) % 8;
			quad(o, mat, ref, a[i][0], y0, a[i][1], a[j][0], y0, a[j][1], b[j][0], y1, b[j][1], b[i][0], y1, b[i][1]);
		}
	}

	private static void ring(List<Quad> o, float y, float outer, float inner, int dir) {
		float[][] a = octagon(outer), b = octagon(inner);
		float[] ref = {0, y - dir * 50, 0};
		for (int i = 0; i < 8; i++) {
			int j = (i + 1) % 8;
			quad(o, DARK, ref, a[i][0], y, a[i][1], a[j][0], y, a[j][1], b[j][0], y, b[j][1], b[i][0], y, b[i][1]);
		}
	}

	private static void box(List<Quad> o, float x0, float y0, float z0, float x1, float y1, float z1, int m) {
		float[] c = {(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2};
		quad(o, m, c, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
		quad(o, m, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		quad(o, m, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		quad(o, m, c, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
		quad(o, m, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(o, m, c, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
	}

	private static void wedge(List<Quad> o, float x0, float y0, float z0, float x1, float y1, float z1, float in, int m) {
		float[] c = {(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2};
		quad(o, m, c, x0 + in, y0 + in, z0, x1 - in, y0 + in, z0, x1 - in, y1 - in, z0, x0 + in, y1 - in, z0);
		quad(o, m, c, x0 + in, y0 + in, z0, x0, y0, z1, x0, y1, z1, x0 + in, y1 - in, z0);
		quad(o, m, c, x1 - in, y0 + in, z0, x1, y0, z1, x1, y1, z1, x1 - in, y1 - in, z0);
		quad(o, m, c, x0 + in, y0 + in, z0, x1 - in, y0 + in, z0, x1, y0, z1, x0, y0, z1);
		quad(o, m, c, x0 + in, y1 - in, z0, x1 - in, y1 - in, z0, x1, y1, z1, x0, y1, z1);
	}

	/** axis 1: 중심 (x,z)=(p,q), 2: (x,y)=(p,q). */
	private static float[] at(int axis, float along, float a, float b) {
		return axis == 1 ? new float[] {a, along, b} : new float[] {a, b, along};
	}

	private static void cylinder(List<Quad> o, int axis, float p, float q, float lo, float hi, float r, int n, int m) {
		float[] c = at(axis, (lo + hi) / 2, p, q);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			float ax = p + (float) Math.cos(a) * r, ay = q + (float) Math.sin(a) * r, bx = p + (float) Math.cos(b) * r, by = q + (float) Math.sin(b) * r;
			quad4(o, m, c, at(axis, lo, ax, ay), at(axis, lo, bx, by), at(axis, hi, bx, by), at(axis, hi, ax, ay));
			quad4(o, m, c, at(axis, lo, p, q), at(axis, lo, ax, ay), at(axis, lo, bx, by), at(axis, lo, bx, by));
			quad4(o, m, c, at(axis, hi, p, q), at(axis, hi, ax, ay), at(axis, hi, bx, by), at(axis, hi, bx, by));
		}
	}

	private static void quadBoth(List<Quad> o, int m, float... p) {
		quad(o, m, new float[] {(p[0] + p[6]) / 2, (p[1] + p[7]) / 2, 5}, p);
	}

	private static void quad4(List<Quad> o, int m, float[] inside, float[] a, float[] b, float[] c, float[] d) {
		quad(o, m, inside, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
	}

	/** inside 의 반대쪽을 향하도록 법선을 잡는다. */
	private static void quad(List<Quad> o, int m, float[] inside, float... p) {
		Quad k = new Quad();
		System.arraycopy(p, 0, k.pos, 0, 12);
		float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2], bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1.0e-6f) {
			return;
		}
		nx /= len;
		ny /= len;
		nz /= len;
		float mx = (p[0] + p[3] + p[6] + p[9]) / 4 - inside[0], my = (p[1] + p[4] + p[7] + p[10]) / 4 - inside[1], mz = (p[2] + p[5] + p[8] + p[11]) / 4 - inside[2];
		if (nx * mx + ny * my + nz * mz < 0) {
			for (int i = 0; i < 3; i++) {
				float t = k.pos[3 + i];
				k.pos[3 + i] = k.pos[9 + i];
				k.pos[9 + i] = t;
			}
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}
		k.nx = nx;
		k.ny = ny;
		k.nz = nz;
		float w = dist(k.pos, 0, 3), h = dist(k.pos, 3, 6);
		float fu = Math.min(1f, Math.max(0.1f, w / 6f)), fv = Math.min(1f, Math.max(0.1f, h / 6f));
		float[] uv = {0, 0, fu, 0, fu, fv, 0, fv};
		for (int i = 0; i < 4; i++) {
			k.uv[i * 2] = ((m % 4) + 0.03f + 0.94f * uv[i * 2]) / 4f;
			k.uv[i * 2 + 1] = ((m / 4) + 0.03f + 0.94f * uv[i * 2 + 1]) / 4f;
		}
		o.add(k);
	}

	private static float dist(float[] p, int a, int b) {
		float x = p[a] - p[b], y = p[a + 1] - p[b + 1], z = p[a + 2] - p[b + 2];
		return (float) Math.sqrt(x * x + y * y + z * z);
	}
}
