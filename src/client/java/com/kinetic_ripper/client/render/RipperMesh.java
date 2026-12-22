package com.kinetic_ripper.client.render;

import java.util.ArrayList;
import java.util.List;

/**
 * 코드로 만드는 건틀릿 메시. 마인크래프트 클래스를 쓰지 않으므로 tools/MeshPreview 로 게임 밖에서도 그려 볼 수 있다.
 *
 * <p>좌표 단위는 픽셀(1/16 블록), 기준은 팔 중심축이다.
 * y+ = 손끝, z- = 팔을 앞으로 뻗었을 때 위쪽, x- = 오른팔의 바깥쪽.
 */
public final class RipperMesh {
	/** 텍스처 아틀라스(4x4 칸) 번호. */
	public static final int BRASS = 0, ANDESITE = 1, DARK = 2, COPPER = 3, SAW = 4, ROPE = 5, GAUGE = 6, GLOW = 7,
			LEATHER = 8, BRASS_DARK = 9, EDGE = 10, RED = 11;

	public static final class Quad {
		public final float[] pos = new float[12];
		public final float[] uv = new float[8];
		public float nx, ny, nz;
		public int material;
	}

	/** 회전축 위치 {x, y, z}. */
	public static final float[] MAIN_SAW_AXLE = {0f, 13.9f, -4.3f};
	public static final float[] SIDE_SAW_AXLE = {2.35f, 11.1f, -4.6f};
	public static final float[] SPOOL_AXLE = {-3.1f, 4.9f, 0f};
	public static final float[] GAUGE_CENTER = {0f, 4.3f, -5.12f};
	public static final float[] HOOK_BASE = {-4.1f, 9.6f, 0f};

	public static final List<Quad> BODY = new ArrayList<>();
	public static final List<Quad> MAIN_SAW = new ArrayList<>();
	public static final List<Quad> SIDE_SAW = new ArrayList<>();
	public static final List<Quad> SPOOL = new ArrayList<>();
	public static final List<Quad> NEEDLE = new ArrayList<>();
	/** 원점 = 줄이 묶이는 자리, y+ = 갈고리 끝. */
	public static final List<Quad> HOOK = new ArrayList<>();

	static {
		buildBody(BODY);
		saw(MAIN_SAW, 3.7f, 3.0f, 18, 0.2f, 1.15f);
		saw(SIDE_SAW, 2.0f, 1.55f, 12, 0.16f, 0.6f);
		buildSpool(SPOOL);
		box(NEEDLE, -0.09f, -0.72f, -0.1f, 0.09f, 0.16f, 0f, RED);
		buildHook(HOOK);
	}

	private RipperMesh() {
	}

	private static void buildBody(List<Quad> o) {
		// 팔뚝을 감싸는 몸통: 안산암 테두리 + 황동 판
		float[][] p = {{0.6f, 2.55f}, {0.9f, 2.95f}, {1.9f, 3.05f}, {2.1f, 2.8f}, {4.4f, 2.8f}, {4.6f, 2.95f}, {5.2f, 2.95f},
				{5.4f, 2.8f}, {7.4f, 2.8f}, {7.6f, 3.1f}, {8.7f, 3.1f}, {9.0f, 2.65f}};
		int[] m = {ANDESITE, ANDESITE, DARK, BRASS, BRASS_DARK, BRASS_DARK, BRASS_DARK, BRASS, DARK, ANDESITE, ANDESITE};
		for (int i = 0; i + 1 < p.length; i++) {
			sleeve(o, p[i][0], p[i][1], p[i + 1][0], p[i + 1][1], m[i]);
		}
		ring(o, 0.6f, 2.55f, 2.28f, -1);
		ring(o, 9.0f, 2.65f, 2.28f, 1);
		// 대갈못
		for (int s = -1; s <= 1; s += 2) {
			for (float y : new float[] {1.4f, 8.15f}) {
				stud(o, s * 1.5f, y, 3.02f, 1);
				stud(o, s * 3.02f, y, s * 1.4f, s > 0 ? 2 : 3);
			}
		}
		// 손등 보호판
		box(o, -1.9f, 8.9f, -3.05f, 1.9f, 10.7f, -2.5f, BRASS);
		box(o, -1.5f, 10.7f, -2.95f, 1.5f, 11.3f, -2.55f, ANDESITE);
		// 윗면 동력부(감속기) 하우징
		wedge(o, -1.75f, 1.7f, -4.6f, 1.75f, 8.6f, -2.7f, 0.45f, BRASS);
		box(o, -1.3f, 2.7f, -5.0f, 1.3f, 5.9f, -4.5f, BRASS_DARK);
		for (int i = 0; i < 4; i++) {
			box(o, -1.05f, 6.35f + i * 0.52f, -4.82f, 1.05f, 6.62f + i * 0.52f, -4.5f, DARK);
		}
		// 게이지: 테두리와 판
		cylinder(o, 2, GAUGE_CENTER[0], GAUGE_CENTER[1], -5.16f, -4.9f, 1.12f, 14, BRASS, false, false);
		disc(o, 2, GAUGE_CENTER[0], GAUGE_CENTER[1], -5.02f, 1.02f, 14, GAUGE, -1);
		annulus(o, 2, GAUGE_CENTER[0], GAUGE_CENTER[1], -5.16f, 1.12f, 0.95f, 14, BRASS, -1);
		// 톱날을 받치는 레일 두 줄과 유압봉
		for (int s = -1; s <= 1; s += 2) {
			box(o, s * 0.95f - 0.28f, 8.3f, -4.75f, s * 0.95f + 0.28f, 14.5f, -3.85f, DARK);
			box(o, s * 0.95f - 0.34f, 8.3f, -4.9f, s * 0.95f + 0.34f, 9.4f, -3.7f, ANDESITE);
			cylinder(o, 0, MAIN_SAW_AXLE[1], MAIN_SAW_AXLE[2], s > 0 ? 0.6f : -1.4f, s > 0 ? 1.4f : -0.6f, 0.75f, 8, BRASS, true, true);
			// 옆 톱날 축
			cylinder(o, 0, SIDE_SAW_AXLE[1], SIDE_SAW_AXLE[2], s > 0 ? 0.9f : -2.9f, s > 0 ? 2.9f : -0.9f, 0.4f, 8, ANDESITE, true, true);
		}
		box(o, -0.7f, 9.6f, -4.0f, 0.7f, 10.1f, -3.6f, BRASS_DARK);
		// 큰 톱날 덮개: 뒤쪽 위를 감싸는 띠
		shroud(o);
		// 와이어 릴 받침과 사출구
		box(o, -3.25f, 3.0f, -1.7f, -2.7f, 6.9f, 1.7f, ANDESITE);
		cylinder(o, 1, HOOK_BASE[0], HOOK_BASE[2], 7.5f, 9.5f, 0.95f, 10, BRASS, true, true);
		cylinder(o, 1, HOOK_BASE[0], HOOK_BASE[2], 9.2f, 9.7f, 1.12f, 10, ANDESITE, true, true);
		box(o, -3.6f, 7.7f, -0.55f, -2.9f, 9.1f, 0.55f, DARK);
		// 증기 탱크(아랫면)와 배기관(윗면 뒤)
		cylinder(o, 1, 0f, 3.75f, 2.3f, 7.4f, 1.15f, 10, COPPER, true, true);
		cylinder(o, 1, 0f, 3.75f, 1.9f, 2.3f, 0.8f, 10, COPPER, true, true);
		cylinder(o, 1, 0f, 3.75f, 7.4f, 7.8f, 0.8f, 10, COPPER, true, true);
		cylinder(o, 1, 0f, 3.75f, 3.1f, 3.55f, 1.27f, 10, BRASS, true, true);
		cylinder(o, 1, 0f, 3.75f, 6.1f, 6.55f, 1.27f, 10, BRASS, true, true);
		for (int s = -1; s <= 1; s += 2) {
			cylinder(o, 1, s * 2.45f, -3.35f, 0.2f, 6.0f, 0.5f, 8, COPPER, true, true);
			cylinder(o, 1, s * 2.45f, -3.35f, -0.4f, 0.4f, 0.68f, 8, DARK, true, true);
			cylinder(o, 1, s * 2.45f, -3.35f, 5.7f, 6.3f, 0.62f, 8, BRASS, true, true);
		}
		// 안쪽 가죽 버클
		box(o, 2.72f, 2.4f, -1.2f, 3.05f, 4.1f, 1.2f, LEATHER);
		box(o, 2.72f, 5.7f, -1.2f, 3.05f, 7.2f, 1.2f, LEATHER);
		box(o, 2.95f, 2.8f, -0.45f, 3.2f, 3.7f, 0.45f, BRASS);
		box(o, 2.95f, 6.0f, -0.45f, 3.2f, 6.9f, 0.45f, BRASS);
	}

	private static void shroud(List<Quad> o) {
		int n = 9;
		double a0 = Math.toRadians(-205), a1 = Math.toRadians(-75);
		float cy = MAIN_SAW_AXLE[1], cz = MAIN_SAW_AXLE[2], ri = 3.95f, ro = 4.3f, w = 0.62f;
		for (int i = 0; i < n; i++) {
			double a = a0 + (a1 - a0) * i / n, b = a0 + (a1 - a0) * (i + 1) / n;
			float ay = (float) Math.cos(a), az = (float) Math.sin(a), by = (float) Math.cos(b), bz = (float) Math.sin(b);
			float[] in = {0, cy, cz};
			quad(o, BRASS, in, -w, cy + ay * ro, cz + az * ro, w, cy + ay * ro, cz + az * ro, w, cy + by * ro, cz + bz * ro, -w, cy + by * ro, cz + bz * ro);
			float[] out = {0, cy + ay * 9, cz + az * 9};
			quad(o, DARK, out, -w, cy + ay * ri, cz + az * ri, w, cy + ay * ri, cz + az * ri, w, cy + by * ri, cz + bz * ri, -w, cy + by * ri, cz + bz * ri);
			for (int s = -1; s <= 1; s += 2) {
				quad(o, BRASS_DARK, new float[] {0, cy + ay * 4, cz + az * 4}, s * w, cy + ay * ri, cz + az * ri, s * w, cy + ay * ro, cz + az * ro,
						s * w, cy + by * ro, cz + bz * ro, s * w, cy + by * ri, cz + bz * ri);
			}
		}
		// 덮개를 레일에 잇는 다리
		box(o, -0.62f, 9.3f, -5.6f, 0.62f, 10.2f, -4.4f, BRASS);
	}

	/** x 축을 중심으로 도는 톱날. 이빨은 한쪽으로 기울어 있다. */
	private static void saw(List<Quad> o, float outer, float root, int teeth, float half, float hub) {
		float[] c = {0, 0, 0};
		for (int i = 0; i < teeth; i++) {
			double a = Math.PI * 2 * i / teeth, b = Math.PI * 2 * (i + 1) / teeth, tip = a + (b - a) * 0.16;
			float[] pa = polar(root, a), pt = polar(outer, tip), pb = polar(root, b), ha = polar(hub, a), hb = polar(hub, b);
			for (int s = -1; s <= 1; s += 2) {
				float[] ref = {-s, 0, 0};
				quad(o, SAW, ref, s * half, ha[0], ha[1], s * half, pa[0], pa[1], s * half, pb[0], pb[1], s * half, hb[0], hb[1]);
				quad(o, EDGE, ref, s * half, pa[0], pa[1], s * half * 0.35f, pt[0], pt[1], s * half, pb[0], pb[1], s * half, pb[0], pb[1]);
			}
			quad(o, EDGE, c, -half, pa[0], pa[1], half, pa[0], pa[1], half * 0.35f, pt[0], pt[1], -half * 0.35f, pt[0], pt[1]);
			quad(o, EDGE, c, -half * 0.35f, pt[0], pt[1], half * 0.35f, pt[0], pt[1], half, pb[0], pb[1], -half, pb[0], pb[1]);
		}
		cylinder(o, 0, 0, 0, -half - 0.22f, half + 0.22f, hub, 10, BRASS, true, true);
		// 회전이 눈에 보이도록 허브 둘레에 구멍 대신 어두운 볼트를 박는다
		int bolts = 5;
		for (int i = 0; i < bolts; i++) {
			float[] q = polar((hub + root) * 0.52f, Math.PI * 2 * i / bolts);
			cylinder(o, 0, q[0], q[1], -half - 0.06f, half + 0.06f, outer * 0.1f, 6, DARK, true, true);
		}
	}

	private static void buildSpool(List<Quad> o) {
		// 원점 = 축, x- 방향으로 뻗는다
		cylinder(o, 0, 0, 0, -1.95f, 0f, 1.45f, 12, ROPE, false, false);
		for (int i = 0; i < 4; i++) {
			cylinder(o, 0, 0, 0, -1.7f + i * 0.4f, -1.45f + i * 0.4f, 1.6f, 12, ROPE, true, true);
		}
		gear(o, -0.35f, 0f, 2.45f, 2.0f, 10, BRASS_DARK);
		gear(o, -2.25f, -1.85f, 2.45f, 2.0f, 10, BRASS);
		cylinder(o, 0, 0, 0, -2.6f, -2.2f, 0.7f, 8, ANDESITE, true, true);
		cylinder(o, 0, 1.25f, 0, -2.4f, -2.2f, 0.28f, 6, DARK, true, true);
		cylinder(o, 0, -1.25f, 0, -2.4f, -2.2f, 0.28f, 6, DARK, true, true);
		cylinder(o, 0, 0, 1.25f, -2.4f, -2.2f, 0.28f, 6, DARK, true, true);
		cylinder(o, 0, 0, -1.25f, -2.4f, -2.2f, 0.28f, 6, DARK, true, true);
	}

	private static void gear(List<Quad> o, float x0, float x1, float outer, float root, int teeth, int mat) {
		int n = teeth * 2;
		float[] c = {(x0 + x1) / 2, 0, 0};
		for (int i = 0; i < n; i++) {
			float r = i % 2 == 0 ? outer : root;
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			float[] pa = polar(r, a), pb = polar(r, b), z = {0, 0};
			quad(o, mat, c, x0, pa[0], pa[1], x1, pa[0], pa[1], x1, pb[0], pb[1], x0, pb[0], pb[1]);
			quad(o, mat, new float[] {x1, 0, 0}, x0, z[0], z[1], x0, pa[0], pa[1], x0, pb[0], pb[1], x0, pb[0], pb[1]);
			quad(o, mat, new float[] {x0, 0, 0}, x1, z[0], z[1], x1, pa[0], pa[1], x1, pb[0], pb[1], x1, pb[0], pb[1]);
			float[] lo = polar(root, b), hi = polar(outer, b);
			quad(o, mat, new float[] {c[0], pa[0] * (r == outer ? 0.5f : 1.5f), pa[1] * (r == outer ? 0.5f : 1.5f)},
					x0, lo[0], lo[1], x1, lo[0], lo[1], x1, hi[0], hi[1], x0, hi[0], hi[1]);
		}
	}

	private static void buildHook(List<Quad> o) {
		cylinder(o, 1, 0, 0, -0.2f, 1.5f, 0.42f, 8, ANDESITE, true, true);
		cylinder(o, 1, 0, 0, 0.9f, 1.3f, 0.6f, 8, BRASS, true, true);
		// 창끝
		float[] c = {0, 1.5f, 0};
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 2 * i, b = Math.PI / 2 * (i + 1);
			float[] p = polar(0.5f, a), q = polar(0.5f, b);
			quad(o, EDGE, c, p[0], 1.5f, p[1], q[0], 1.5f, q[1], 0, 3.3f, 0, 0, 3.3f, 0);
		}
		// 뒤로 휜 갈고리 셋
		for (int i = 0; i < 3; i++) {
			double a = Math.PI * 2 * i / 3 + 0.5;
			prong(o, a, 0.4f, 1.4f, 1.25f, 1.75f, 0.17f);
			prong(o, a, 1.25f, 1.75f, 1.5f, 0.55f, 0.12f);
		}
	}

	private static void prong(List<Quad> o, double a, float r0, float y0, float r1, float y1, float w) {
		float c = (float) Math.cos(a), s = (float) Math.sin(a);
		float dr = r1 - r0, dy = y1 - y0, len = (float) Math.sqrt(dr * dr + dy * dy);
		float nr = -dy / len * w, ny = dr / len * w;
		float[][] pt = new float[8][];
		int k = 0;
		for (int e = 0; e < 2; e++) {
			float r = e == 0 ? r0 : r1, y = e == 0 ? y0 : y1;
			for (int[] g : new int[][] {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}}) {
				float rr = r + nr * g[0], yy = y + ny * g[0], t = w * g[1];
				pt[k++] = new float[] {rr * c - t * s, yy, rr * s + t * c};
			}
		}
		float[] mid = {(r0 + r1) / 2 * c, (y0 + y1) / 2, (r0 + r1) / 2 * s};
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			quad4(o, EDGE, mid, pt[i], pt[j], pt[4 + j], pt[4 + i]);
		}
		quad4(o, EDGE, mid, pt[4], pt[5], pt[6], pt[7]);
	}

	// ---- 기본 도형 -------------------------------------------------------

	private static float[] polar(float r, double a) {
		return new float[] {(float) (Math.cos(a) * r), (float) (Math.sin(a) * r)};
	}

	/** 모서리를 깎은 정사각형 단면. */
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

	/** side 1 = z+ 면, 2 = x+ 면, 3 = x- 면. */
	private static void stud(List<Quad> o, float p, float y, float q, int side) {
		float r = 0.24f;
		if (side == 1) {
			box(o, p - r, y - r, q - 0.1f, p + r, y + r, q + 0.16f, BRASS);
		} else if (side == 2) {
			box(o, p - 0.1f, y - r, q - r, p + 0.16f, y + r, q + r, BRASS);
		} else {
			box(o, p - 0.16f, y - r, q - r, p + 0.1f, y + r, q + r, BRASS);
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

	/** 윗면(z0)이 안쪽으로 들어간 상자. */
	private static void wedge(List<Quad> o, float x0, float y0, float z0, float x1, float y1, float z1, float in, int m) {
		float[] c = {(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2};
		quad(o, m, c, x0 + in, y0 + in, z0, x1 - in, y0 + in, z0, x1 - in, y1 - in, z0, x0 + in, y1 - in, z0);
		quad(o, m, c, x0 + in, y0 + in, z0, x0, y0, z1, x0, y1, z1, x0 + in, y1 - in, z0);
		quad(o, m, c, x1 - in, y0 + in, z0, x1, y0, z1, x1, y1, z1, x1 - in, y1 - in, z0);
		quad(o, m, c, x0 + in, y0 + in, z0, x1 - in, y0 + in, z0, x1, y0, z1, x0, y0, z1);
		quad(o, m, c, x0 + in, y1 - in, z0, x1 - in, y1 - in, z0, x1, y1, z1, x0, y1, z1);
	}

	/** axis 0: 중심 (y,z)=(p,q), 1: (x,z)=(p,q), 2: (x,y)=(p,q). */
	private static float[] at(int axis, float along, float a, float b) {
		return axis == 0 ? new float[] {along, a, b} : axis == 1 ? new float[] {a, along, b} : new float[] {a, b, along};
	}

	private static void cylinder(List<Quad> o, int axis, float p, float q, float lo, float hi, float r, int n, int m, boolean capLo, boolean capHi) {
		float[] c = at(axis, (lo + hi) / 2, p, q);
		for (int i = 0; i < n; i++) {
			float[] a = polar(r, Math.PI * 2 * i / n), b = polar(r, Math.PI * 2 * (i + 1) / n);
			quad4(o, m, c, at(axis, lo, p + a[0], q + a[1]), at(axis, lo, p + b[0], q + b[1]), at(axis, hi, p + b[0], q + b[1]), at(axis, hi, p + a[0], q + a[1]));
		}
		if (capLo) {
			disc(o, axis, p, q, lo, r, n, m, -1);
		}
		if (capHi) {
			disc(o, axis, p, q, hi, r, n, m, 1);
		}
	}

	private static void disc(List<Quad> o, int axis, float p, float q, float along, float r, int n, int m, int dir) {
		float[] ref = at(axis, along - dir, p, q);
		int start = o.size();
		for (int i = 0; i < n; i += 2) {
			float[] a = polar(r, Math.PI * 2 * i / n), b = polar(r, Math.PI * 2 * (i + 1) / n), c = polar(r, Math.PI * 2 * (i + 2) / n);
			quad4(o, m, ref, at(axis, along, p, q), at(axis, along, p + a[0], q + a[1]), at(axis, along, p + b[0], q + b[1]), at(axis, along, p + c[0], q + c[1]));
		}
		if (m == GAUGE) {
			// 눈금판 그림이 이어지도록 원 전체에 평면으로 입힌다
			for (int i = start; i < o.size(); i++) {
				Quad k = o.get(i);
				for (int v = 0; v < 4; v++) {
					k.uv[v * 2] = cellU(m, 0.5f + (k.pos[v * 3] - p) / (2 * r));
					k.uv[v * 2 + 1] = cellV(m, 0.5f - (k.pos[v * 3 + 1] - q) / (2 * r));
				}
			}
		}
	}

	private static void annulus(List<Quad> o, int axis, float p, float q, float along, float ro, float ri, int n, int m, int dir) {
		float[] ref = at(axis, along - dir * 50, p, q);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			float[] a0 = polar(ri, a), a1 = polar(ro, a), b0 = polar(ri, b), b1 = polar(ro, b);
			quad4(o, m, ref, at(axis, along, p + a0[0], q + a0[1]), at(axis, along, p + a1[0], q + a1[1]), at(axis, along, p + b1[0], q + b1[1]), at(axis, along, p + b0[0], q + b0[1]));
		}
	}

	private static float cellU(int m, float f) {
		return ((m % 4) + 0.03f + 0.94f * f) / 4f;
	}

	private static float cellV(int m, float f) {
		return ((m / 4) + 0.03f + 0.94f * f) / 4f;
	}

	private static void quad4(List<Quad> o, int m, float[] inside, float[] a, float[] b, float[] c, float[] d) {
		quad(o, m, inside, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
	}

	/** inside 의 반대쪽을 향하도록 법선을 잡는다. */
	private static void quad(List<Quad> o, int m, float[] inside, float... p) {
		Quad k = new Quad();
		k.material = m;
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
			// 정점 순서도 뒤집어 앞면이 바깥을 보게 한다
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
		float fu = Math.min(1f, Math.max(0.12f, w / 6f)), fv = Math.min(1f, Math.max(0.12f, h / 6f));
		float[] uv = {0, 0, fu, 0, fu, fv, 0, fv};
		for (int i = 0; i < 4; i++) {
			k.uv[i * 2] = cellU(m, uv[i * 2]);
			k.uv[i * 2 + 1] = cellV(m, uv[i * 2 + 1]);
		}
		o.add(k);
	}

	private static float dist(float[] p, int a, int b) {
		float x = p[a] - p[b], y = p[a + 1] - p[b + 1], z = p[a + 2] - p[b + 2];
		return (float) Math.sqrt(x * x + y * y + z * z);
	}
}
