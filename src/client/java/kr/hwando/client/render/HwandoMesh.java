package kr.hwando.client.render;

import java.util.Arrays;

import org.joml.Vector3f;

/**
 * 환도와 칼집의 곡면 메시. 마인크래프트 클래스를 쓰지 않으므로 tools/Preview.java 에서도 그대로 그려 볼 수 있다.
 *
 * <p>좌표(픽셀, 1/16 블록): +Y 칼끝, -Y 자루, +X 날, -X 칼등, Z 두께. 원점은 코등이 중심.
 */
public final class HwandoMesh {
	/** 정점 하나: x y z u v nx ny nz shine */
	public static final int STRIDE = 9;

	/** 코등이에서 칼끝까지. */
	public static final float BLADE_LENGTH = 17.2F;
	/** 손이 쥐는 곳의 높이. */
	public static final float GRIP_Y = -2.9F;
	/** 끈이 달리는 자루 끝. */
	public static final float POMMEL_Y = -6.75F;

	/** 칼날 + 동호인 + 코등이 + 자루. */
	public static final HwandoMesh SWORD = sword();
	/** 옻칠 칼집. 칼을 꽂았을 때와 같은 좌표계. */
	public static final HwandoMesh SCABBARD = scabbard();
	/** 자루 끝 붉은 끈. 원점은 끈이 달리는 구멍, 아래(-Y)로 늘어진다. */
	public static final HwandoMesh TASSEL = tassel();

	private static final float TEX = 256.0F;

	/** 1인칭 팔. 순서: 넓은 팔, 얇은 팔. 원점은 주먹 가운데, +Y 가 어깨 쪽이고 스킨 텍스처(64x64)를 쓴다. */
	private static final HwandoMesh[][] ARMS = {{arm(false, false), arm(false, true)}, {arm(true, false), arm(true, true)}};

	private float[] data = new float[STRIDE * 4096];
	private int size;

	private HwandoMesh() {
	}

	public float[] data() {
		return this.data;
	}

	public int vertexCount() {
		return this.size / STRIDE;
	}

	// ------------------------------------------------------------------ 곡률과 단면

	/** 칼 중심선이 칼등 쪽으로 휘는 정도. 자루는 반대로 살짝 숙는다. */
	public static float curve(float y) {
		return y >= 0.0F ? -0.0058F * y * y : 0.0085F * y * y;
	}

	private static float bladeWidth(float y) {
		return 1.72F - 0.021F * y;
	}

	private static float bladeThickness(float y) {
		return 0.50F - 0.0095F * y;
	}

	/** 칼등에서 본 날의 너비 비율. 칼끝에서 둥글게 줄어든다. */
	private static float tipScale(float y) {
		float start = BLADE_LENGTH - 3.1F;
		if (y <= start) {
			return 1.0F;
		}
		float s = Math.min(1.0F, (y - start) / 3.1F);
		return (float) Math.pow(Math.max(0.0, 1.0 - Math.pow(s, 1.9)), 0.92);
	}

	// ------------------------------------------------------------------ 칼

	private static HwandoMesh sword() {
		HwandoMesh m = new HwandoMesh();
		blade(m);
		collar(m);
		guard(m);
		grip(m);
		pommel(m);
		return m.trim();
	}

	private static void blade(HwandoMesh m) {
		int straight = 26;
		int tip = 14;
		int rows = straight + tip + 1;
		float[] ys = new float[rows];
		float start = BLADE_LENGTH - 3.1F;
		for (int i = 0; i <= straight; i++) {
			ys[i] = 0.2F + (start - 0.2F) * i / straight;
		}
		for (int i = 1; i <= tip; i++) {
			// 칼끝으로 갈수록 촘촘하게
			float s = (float) i / tip;
			ys[straight + i] = start + 3.1F * (1.0F - (1.0F - s) * (1.0F - s) * 0.55F - (1.0F - s) * 0.45F);
		}

		// 단면: 칼등에서 날까지의 비율, 두께(반) 비율. 가운데 홈(혈조)이 있는 육각 단면.
		float[] across = {0.00F, 0.075F, 0.155F, 0.195F, 0.335F, 0.375F, 0.60F, 0.945F, 1.00F};
		float[] thick = {0.52F, 0.93F, 0.98F, 0.56F, 0.56F, 1.00F, 1.00F, 0.17F, 0.00F};
		int cols = across.length;

		Vector3f[][] pos = new Vector3f[cols][rows];
		for (int side = -1; side <= 1; side += 2) {
			for (int r = 0; r < rows; r++) {
				float y = ys[r];
				float w = bladeWidth(y);
				float ts = tipScale(y);
				float spine = curve(y) - w * 0.5F;
				float half = bladeThickness(y) * 0.5F * (0.30F + 0.70F * (float) Math.sqrt(ts));
				// 홈은 코등이 위에서 시작해 칼 길이의 2/3에서 얕아지며 끝난다.
				float groove = smooth((y - 1.9F) / 0.7F) * (1.0F - smooth((y - 10.6F) / 1.5F));
				for (int c = 0; c < cols; c++) {
					float th = thick[c];
					if (c == 3 || c == 4) {
						th = 1.0F + (th - 1.0F) * groove;
					}
					pos[c][r] = new Vector3f(spine + across[c] * w * ts, y, side * half * th);
				}
			}
			for (int c = 0; c + 1 < cols; c++) {
				Vector3f[][] strip = {pos[c], pos[c + 1]};
				float u0 = 1.0F + across[c] * 46.0F;
				float u1 = 1.0F + across[c + 1] * 46.0F;
				float shine = c == 3 ? 0.55F : c == cols - 2 ? 0.45F : 1.0F;
				m.grid(strip, false, u0, u1, 254.0F, 1.0F, shine, new Vector3f(0, 0, side), true, null);
			}
		}
		// 칼등
		Vector3f[][] back = new Vector3f[2][rows];
		for (int r = 0; r < rows; r++) {
			float y = ys[r];
			float half = bladeThickness(y) * 0.5F * (0.30F + 0.70F * (float) Math.sqrt(tipScale(y))) * thick[0];
			float x = curve(y) - bladeWidth(y) * 0.5F;
			back[0][r] = new Vector3f(x, y, -half);
			back[1][r] = new Vector3f(x, y, half);
		}
		m.grid(back, false, 49.0F, 55.0F, 254.0F, 1.0F, 0.9F, new Vector3f(-1, 0, 0), true, null);
	}

	/** 칼날 밑동을 감싸는 동호인. */
	private static void collar(HwandoMesh m) {
		float w = bladeWidth(0.6F) * 0.5F;
		float t = bladeThickness(0.6F) * 0.5F;
		float[][] profile = {
				{0.22F, 0.17F}, {1.12F, 0.13F}, {1.26F, 0.03F}, {1.26F, -0.02F}
		};
		m.tube(profile, 20, 3.6F, y -> w, y -> t, 200, 250, 70, 86, 0.8F, true);
	}

	/** 네 갈래로 살짝 부푼 무쇠 코등이. 콩팥 모양 투각 넷은 진짜로 뚫려 있다. */
	private static void guard(HwandoMesh m) {
		int seg = 64;
		float[] rad = {0.30F, 0.48F, 0.70F, 0.80F, 0.845F, 0.955F, 1.00F};
		float[] top = {0.235F, 0.20F, 0.19F, 0.19F, 0.30F, 0.30F, 0.19F};
		int rings = rad.length;
		for (int side = -1; side <= 1; side += 2) {
			Vector3f[][] p = new Vector3f[rings][seg + 1];
			for (int r = 0; r < rings; r++) {
				for (int s = 0; s <= seg; s++) {
					p[r][s] = guardPoint(rad[r], (float) s / seg, side * top[r]);
				}
			}
			for (int r = 0; r + 1 < rings; r++) {
				final int ring = r;
				Vector3f[][] band = {p[r], p[r + 1]};
				m.gridPlanar(band, 160.0F, 32.0F, 13.6F, 0.85F, new Vector3f(0, side, 0),
						s -> ring == 1 && isSlot(s, seg));
			}
		}
		// 바깥 테두리
		Vector3f[][] rim = new Vector3f[3][seg + 1];
		for (int s = 0; s <= seg; s++) {
			float f = (float) s / seg;
			rim[0][s] = guardPoint(1.0F, f, -0.19F);
			rim[1][s] = guardPoint(1.022F, f, 0.0F);
			rim[2][s] = guardPoint(1.0F, f, 0.19F);
		}
		m.grid(rim, true, 65.0F, 79.0F, 129.0F, 191.0F, 0.9F, null, false, null);
		// 투각 안쪽 벽
		for (int k = 0; k < 4; k++) {
			int from = -1;
			int to = -1;
			for (int s = k * seg / 4; s < (k + 1) * seg / 4; s++) {
				if (isSlot(s, seg)) {
					from = from < 0 ? s : from;
					to = s + 1;
				}
			}
			for (int inner = 0; inner < 2; inner++) {
				Vector3f[][] wall = new Vector3f[2][to - from + 1];
				for (int s = from; s <= to; s++) {
					float f = (float) s / seg;
					float r = inner == 0 ? rad[1] : rad[2];
					float h = inner == 0 ? top[1] : top[2];
					wall[0][s - from] = guardPoint(r, f, -h);
					wall[1][s - from] = guardPoint(r, f, h);
				}
				double mid = Math.PI * (from + to) / seg;
				float dir = inner == 0 ? 1.0F : -1.0F;
				m.grid(wall, true, 65.0F, 70.0F, 129.0F, 150.0F, 0.3F,
						new Vector3f((float) Math.cos(mid) * dir, 0, (float) Math.sin(mid) * dir), true, null);
			}
			for (int end = 0; end < 2; end++) {
				float f = (float) (end == 0 ? from : to) / seg;
				Vector3f[][] wall = {
						{guardPoint(rad[1], f, -top[1]), guardPoint(rad[2], f, -top[2])},
						{guardPoint(rad[1], f, top[1]), guardPoint(rad[2], f, top[2])}
				};
				double a = Math.PI * 2.0 * f;
				float dir = end == 0 ? 1.0F : -1.0F;
				m.grid(wall, true, 65.0F, 70.0F, 129.0F, 136.0F, 0.3F,
						new Vector3f((float) -Math.sin(a) * dir, 0, (float) Math.cos(a) * dir), true, null);
			}
		}
	}

	private static boolean isSlot(int s, int seg) {
		int quarter = seg / 4;
		int local = Math.floorMod(s, quarter);
		return local >= 4 && local < quarter - 4;
	}

	private static Vector3f guardPoint(float fraction, float turn, float y) {
		double a = Math.PI * 2.0 * turn;
		// 네 방향으로 완만하게 부푼 윤곽
		double lobe = 1.0 + 0.075 * Math.pow(Math.abs(Math.cos(2.0 * a)), 0.8) - 0.03;
		// 안쪽은 원에 가깝게
		double k = 1.0 + (lobe - 1.0) * fraction * fraction;
		return new Vector3f((float) (Math.cos(a) * 2.30 * k * fraction), y, (float) (Math.sin(a) * 1.92 * k * fraction));
	}

	/** 가죽끈을 비스듬히 감은 자루. 감긴 결이 실제로 튀어나와 있다. */
	private static void grip(HwandoMesh m) {
		// 위쪽 덧쇠
		float[][] ferrule = {{-0.19F, 0.10F}, {-0.30F, 0.16F}, {-0.78F, 0.13F}, {-0.90F, 0.05F}, {-0.90F, -0.04F}};
		m.tube(ferrule, 24, 2.4F, HwandoMesh::gripX, HwandoMesh::gripZ, 194, 254, 2, 20, 0.85F, true);

		int around = 20;
		int along = 66;
		float y0 = -0.84F;
		float y1 = -6.08F;
		Vector3f[][] p = new Vector3f[along + 1][around + 1];
		for (int r = 0; r <= along; r++) {
			float y = y0 + (y1 - y0) * r / along;
			for (int s = 0; s <= around; s++) {
				float f = (float) s / around;
				double turn = (y0 - y) / 0.66 + f;
				double wrap = turn - Math.floor(turn);
				double e = 2.0 * wrap - 1.0;
				float bump = (float) (0.10 * (1.0 - e * e * e * e * e * e));
				p[r][s] = oval(y, f, gripX(y) + bump, gripZ(y) + bump, 2.3F);
			}
		}
		m.grid(p, false, 1.0F, 127.0F, 65.0F, 127.0F, 0.12F, null, false, null);

		// 목정: 자루를 꿰뚫는 못 머리 두 개
		for (int side = -1; side <= 1; side += 2) {
			for (float y : new float[]{-1.95F, -4.95F}) {
				stud(m, new Vector3f(curve(y), y, side * (gripZ(y) + 0.08F)), side, 0.27F);
			}
		}
	}

	private static float gripX(float y) {
		float t = -y / 6.2F;
		return 0.80F - 0.13F * (float) Math.sin(Math.PI * t) + 0.05F * t;
	}

	private static float gripZ(float y) {
		float t = -y / 6.2F;
		return 0.60F - 0.07F * (float) Math.sin(Math.PI * t) + 0.03F * t;
	}

	private static void stud(HwandoMesh m, Vector3f c, int side, float radius) {
		int seg = 10;
		float[] rr = {1.0F, 0.82F, 0.45F, 0.0F};
		float[] hh = {0.0F, 0.08F, 0.14F, 0.16F};
		Vector3f[][] p = new Vector3f[rr.length][seg + 1];
		for (int r = 0; r < rr.length; r++) {
			for (int s = 0; s <= seg; s++) {
				double a = Math.PI * 2.0 * s / seg;
				p[r][s] = new Vector3f(c.x + (float) Math.cos(a) * radius * rr[r], c.y + (float) Math.sin(a) * radius * rr[r],
						c.z + side * hh[r]);
			}
		}
		m.grid(p, true, 92.0F, 106.0F, 200.0F, 240.0F, 1.0F, new Vector3f(0, 0, side), false, null);
	}

	private static void pommel(HwandoMesh m) {
		float[][] profile = {
				{-5.98F, 0.02F}, {-5.98F, 0.17F}, {-6.10F, 0.22F}, {-6.28F, 0.22F}, {-6.36F, 0.14F},
				{-7.02F, 0.20F}, {-7.20F, 0.12F}, {-7.32F, -0.06F}, {-7.36F, -0.30F}, {-7.36F, -0.62F}
		};
		m.tube(profile, 24, 2.5F, HwandoMesh::gripX, HwandoMesh::gripZ, 194, 254, 20, 62, 0.85F, true);
		for (int side = -1; side <= 1; side += 2) {
			stud(m, new Vector3f(curve(POMMEL_Y), POMMEL_Y, side * (gripZ(POMMEL_Y) + 0.10F)), side, 0.24F);
		}
	}

	// ------------------------------------------------------------------ 칼집

	private static float sheathX(float y) {
		return 1.18F - 0.013F * y;
	}

	private static float sheathZ(float y) {
		return 0.64F - 0.007F * y;
	}

	private static HwandoMesh scabbard() {
		HwandoMesh m = new HwandoMesh();
		// 옻칠한 몸통
		int rows = 34;
		int around = 28;
		Vector3f[][] body = new Vector3f[rows + 1][around + 1];
		for (int r = 0; r <= rows; r++) {
			float y = 1.2F + 15.9F * r / rows;
			for (int s = 0; s <= around; s++) {
				body[r][s] = oval(y, (float) s / around, sheathX(y), sheathZ(y), 2.5F);
			}
		}
		m.grid(body, false, 254.0F, 129.0F, 129.0F, 255.0F, 0.62F, null, false, null);

		// 칼집 입구 (안쪽 벽까지)
		float[][] throat = {
				{1.62F, 0.0F}, {1.60F, 0.12F}, {1.48F, 0.17F}, {0.62F, 0.17F}, {0.54F, 0.23F}, {0.36F, 0.23F}, {0.32F, 0.12F},
				{0.32F, -0.14F}, {1.6F, -0.16F}
		};
		m.tube(throat, 28, 2.5F, HwandoMesh::sheathX, HwandoMesh::sheathZ, 194, 254, 2, 40, 0.85F, true);

		// 띠돈을 다는 가락지 둘
		for (float y : new float[]{4.1F, 8.7F}) {
			float[][] band = {{y - 0.42F, 0.0F}, {y - 0.40F, 0.12F}, {y - 0.26F, 0.16F}, {y - 0.18F, 0.10F}, {y + 0.18F, 0.10F},
					{y + 0.26F, 0.16F}, {y + 0.40F, 0.12F}, {y + 0.42F, 0.0F}};
			m.tube(band, 28, 2.5F, HwandoMesh::sheathX, HwandoMesh::sheathZ, 194, 254, 66, 86, 0.85F, true);
			ring(m, new Vector3f(curve(y) - sheathX(y) - 0.42F, y, 0.0F), 0.36F, 0.105F);
		}

		// 두 가락지 사이에 감은 붉은 끈
		for (int k = 0; k < 5; k++) {
			float y = 4.86F + 0.34F * k;
			float[][] cord = {{y - 0.17F, 0.0F}, {y - 0.11F, 0.10F}, {y, 0.14F}, {y + 0.11F, 0.10F}, {y + 0.17F, 0.0F}};
			m.tube(cord, 24, 2.5F, HwandoMesh::sheathX, HwandoMesh::sheathZ, 130, 190, 82, 94, 0.05F, false);
		}

		// 칼집 끝 쇠붙이
		float[][] chape = {
				{15.2F, 0.0F}, {15.22F, 0.13F}, {15.40F, 0.17F}, {15.62F, 0.17F}, {15.72F, 0.10F}, {17.0F, 0.11F},
				{17.5F, 0.02F}, {17.82F, -0.16F}, {18.02F, -0.38F}, {18.12F, -0.52F}
		};
		m.tube(chape, 28, 2.5F, HwandoMesh::sheathX, HwandoMesh::sheathZ, 194, 254, 2, 62, 0.85F, true);
		// 끝을 막는 뚜껑
		int seg = 28;
		Vector3f[][] cap = new Vector3f[2][seg + 1];
		for (int s = 0; s <= seg; s++) {
			float f = (float) s / seg;
			cap[0][s] = oval(18.12F, f, sheathX(18.12F) - 0.52F, sheathZ(18.12F) - 0.45F, 2.5F);
			cap[1][s] = new Vector3f(curve(18.15F), 18.15F, 0.0F);
		}
		m.grid(cap, true, 50.0F, 60.0F, 194.0F, 254.0F, 0.85F, new Vector3f(0, 1, 0), false, null);
		return m.trim();
	}

	private static void ring(HwandoMesh m, Vector3f c, float radius, float tube) {
		int a = 16;
		int b = 8;
		Vector3f[][] p = new Vector3f[a + 1][b + 1];
		Vector3f[] centers = new Vector3f[a + 1];
		for (int i = 0; i <= a; i++) {
			double t = Math.PI * 2.0 * i / a;
			Vector3f center = new Vector3f(c.x + (float) Math.cos(t) * radius, c.y + (float) Math.sin(t) * radius, c.z);
			centers[i] = center;
			for (int j = 0; j <= b; j++) {
				double q = Math.PI * 2.0 * j / b;
				float out = (float) Math.cos(q) * tube;
				p[i][j] = new Vector3f(center.x + (float) Math.cos(t) * out, center.y + (float) Math.sin(t) * out,
						center.z + (float) Math.sin(q) * tube);
			}
		}
		m.grid(p, false, 70.0F, 84.0F, 200.0F, 250.0F, 0.95F, null, false, centers);
	}

	// ------------------------------------------------------------------ 끈

	private static HwandoMesh tassel() {
		HwandoMesh m = new HwandoMesh();
		// 고리 두 가닥 → 매듭 → 술
		cord(m, new float[][]{{0, 0.1F, 0.62F}, {0.05F, -0.35F, 0.60F}, {0.08F, -0.95F, 0.24F}, {0.05F, -1.35F, 0.02F}}, 0.13F);
		cord(m, new float[][]{{0, 0.1F, -0.62F}, {0.05F, -0.35F, -0.60F}, {0.08F, -0.95F, -0.24F}, {0.05F, -1.35F, -0.02F}}, 0.13F);
		bead(m, 0.05F, -1.62F, 0.36F, 0.34F, 84, 94);
		cord(m, new float[][]{{0.05F, -1.8F, 0}, {0.02F, -2.4F, 0.03F}, {-0.04F, -3.0F, -0.02F}, {0.0F, -3.5F, 0}}, 0.15F);
		bead(m, 0.0F, -3.72F, 0.32F, 0.30F, 84, 94);
		// 술
		int rows = 7;
		int around = 14;
		Vector3f[][] p = new Vector3f[rows + 1][around + 1];
		for (int r = 0; r <= rows; r++) {
			float t = (float) r / rows;
			float y = -3.92F - 2.5F * t;
			for (int s = 0; s <= around; s++) {
				double a = Math.PI * 2.0 * s / around;
				float ragged = (s % 2 == 0 ? 0.05F : -0.03F) * t;
				float rad = 0.22F + 0.20F * smooth(t * 1.6F) + ragged;
				float yy = r == rows ? y + (s % 3 == 0 ? 0.22F : 0.0F) : y;
				p[r][s] = new Vector3f((float) Math.cos(a) * rad, yy, (float) Math.sin(a) * rad);
			}
		}
		m.grid(p, false, 96.0F, 127.0F, 129.0F, 191.0F, 0.0F, null, false, null);
		return m.trim();
	}

	public static HwandoMesh arm(boolean slim, boolean leftSkin, boolean sleeve) {
		return ARMS[slim ? 1 : 0][leftSkin ? 1 : 0].part(sleeve);
	}

	private HwandoMesh sleeve;

	private HwandoMesh part(boolean outer) {
		return outer ? this.sleeve : this;
	}

	private static HwandoMesh arm(boolean slim, boolean leftSkin) {
		int w = slim ? 3 : 4;
		HwandoMesh skin = new HwandoMesh();
		skin.box(w, leftSkin ? 32 : 40, leftSkin ? 48 : 16, 0.0F);
		skin.sleeve = new HwandoMesh();
		skin.sleeve.box(w, leftSkin ? 48 : 40, leftSkin ? 48 : 32, 0.25F);
		skin.sleeve.trim();
		return skin.trim();
	}

	/** 스킨 팔 상자. 손 쪽 바닥은 y = -2.2, 어깨는 y = 9.8. */
	private void box(int w, int tu, int tv, float grow) {
		float x = w * 0.5F + grow;
		float z = 2.0F + grow;
		float lo = -2.2F - grow;
		float hi = 9.8F + grow;
		float[][] side = {
				// x0, z0, x1, z1, u0, 폭, 법선
				{-x, -z, -x, z, tu, 4, -1, 0}, {-x, z, x, z, tu + 4, w, 0, 1}, {x, z, x, -z, tu + 4 + w, 4, 1, 0},
				{x, -z, -x, -z, tu + 8 + w, w, 0, -1}
		};
		float k = TEX / 64.0F;
		for (float[] f : side) {
			Vector3f n = new Vector3f(f[6], 0.0F, f[7]);
			// 아래 여섯 칸은 스킨 그대로, 그 위는 화면 밖 어깨까지 소매 끝줄을 늘인다.
			for (int i = 0; i < 12; i++) {
				float y0 = i < 6 ? lo + (hi - lo) * i / 6.0F : hi + 22.0F * (i - 6) / 6.0F;
				float y1 = i < 6 ? lo + (hi - lo) * (i + 1) / 6.0F : hi + 22.0F * (i - 5) / 6.0F;
				float v0 = i < 6 ? tv + 16 - 2 * i : tv + 4.9F;
				float v1 = i < 6 ? tv + 14 - 2 * i : tv + 4.1F;
				this.vertex(new Vector3f(f[0], y1, f[1]), f[4] * k, v1 * k, n, 0.0F);
				this.vertex(new Vector3f(f[2], y1, f[3]), (f[4] + f[5]) * k, v1 * k, n, 0.0F);
				this.vertex(new Vector3f(f[2], y0, f[3]), (f[4] + f[5]) * k, v0 * k, n, 0.0F);
				this.vertex(new Vector3f(f[0], y0, f[1]), f[4] * k, v0 * k, n, 0.0F);
			}
		}
		Vector3f down = new Vector3f(0.0F, -1.0F, 0.0F);
		float u = tu + 4 + w;
		this.vertex(new Vector3f(-x, lo, z), u * k, tv * k, down, 0.0F);
		this.vertex(new Vector3f(x, lo, z), (u + w) * k, tv * k, down, 0.0F);
		this.vertex(new Vector3f(x, lo, -z), (u + w) * k, (tv + 4) * k, down, 0.0F);
		this.vertex(new Vector3f(-x, lo, -z), u * k, (tv + 4) * k, down, 0.0F);
	}

	private static void bead(HwandoMesh m, float x, float y, float rad, float height, int v0, int v1) {
		int rows = 6;
		int around = 12;
		Vector3f[][] p = new Vector3f[rows + 1][around + 1];
		for (int r = 0; r <= rows; r++) {
			double t = Math.PI * r / rows;
			for (int s = 0; s <= around; s++) {
				double a = Math.PI * 2.0 * s / around;
				float k = (float) Math.sin(t) * rad * (1.0F + 0.10F * (float) Math.sin(a * 3 + r));
				p[r][s] = new Vector3f(x + (float) Math.cos(a) * k, y + (float) Math.cos(t) * height, (float) Math.sin(a) * k);
			}
		}
		m.grid(p, false, v0, v1, 130.0F, 170.0F, 0.0F, null, false, null);
	}

	/** 조절점을 지나는 가는 끈. */
	private static void cord(HwandoMesh m, float[][] points, float radius) {
		int steps = 10;
		int around = 7;
		Vector3f[] c = new Vector3f[steps + 1];
		for (int i = 0; i <= steps; i++) {
			c[i] = catmull(points, (float) i / steps);
		}
		Vector3f[][] p = new Vector3f[steps + 1][around + 1];
		for (int i = 0; i <= steps; i++) {
			Vector3f dir = new Vector3f(c[Math.min(steps, i + 1)]).sub(c[Math.max(0, i - 1)]).normalize();
			Vector3f a = new Vector3f(1, 0, 0).sub(new Vector3f(dir).mul(dir.x)).normalize();
			Vector3f b = new Vector3f(dir).cross(a).normalize();
			for (int s = 0; s <= around; s++) {
				double q = Math.PI * 2.0 * s / around;
				p[i][s] = new Vector3f(c[i]).add(new Vector3f(a).mul((float) Math.cos(q) * radius))
						.add(new Vector3f(b).mul((float) Math.sin(q) * radius));
			}
		}
		m.grid(p, false, 82.0F, 94.0F, 130.0F, 150.0F, 0.0F, null, false, c);
	}

	private static Vector3f catmull(float[][] pts, float t) {
		int n = pts.length - 1;
		float f = t * n;
		int i = Math.min(n - 1, (int) f);
		float u = f - i;
		float[] a = pts[Math.max(0, i - 1)];
		float[] b = pts[i];
		float[] c = pts[i + 1];
		float[] d = pts[Math.min(n, i + 2)];
		float[] out = new float[3];
		for (int k = 0; k < 3; k++) {
			out[k] = 0.5F * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u
					+ (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u);
		}
		return new Vector3f(out[0], out[1], out[2]);
	}

	// ------------------------------------------------------------------ 메시 만들기

	private interface Radius {
		float at(float y);
	}

	private interface Skip {
		boolean test(int segment);
	}

	/** 중심선을 따라가는 타원에 가까운 단면의 점. power 가 클수록 네모에 가깝다. */
	private static Vector3f oval(float y, float turn, float rx, float rz, float power) {
		double a = Math.PI * 2.0 * turn;
		double c = Math.cos(a);
		double s = Math.sin(a);
		double k = 2.0 / power;
		float x = (float) (Math.signum(c) * Math.pow(Math.abs(c), k)) * rx;
		float z = (float) (Math.signum(s) * Math.pow(Math.abs(s), k)) * rz;
		return new Vector3f(curve(y) + x, y, z);
	}

	/** profile 의 {y, 튀어나온 정도} 를 따라 돌린 쇠붙이. hard 면 단마다 모서리가 선다. */
	private void tube(float[][] profile, int around, float power, Radius rx, Radius rz, float u0, float u1, float v0, float v1,
			float shine, boolean hard) {
		int n = profile.length;
		Vector3f[][] p = new Vector3f[n][around + 1];
		float[] len = new float[n];
		for (int r = 0; r < n; r++) {
			float y = profile[r][0];
			float out = profile[r][1];
			for (int s = 0; s <= around; s++) {
				p[r][s] = oval(y, (float) s / around, Math.max(0.001F, rx.at(y) + out), Math.max(0.001F, rz.at(y) + out), power);
			}
			if (r > 0) {
				len[r] = len[r - 1] + (float) Math.hypot(profile[r][0] - profile[r - 1][0], out - profile[r - 1][1]);
			}
		}
		if (!hard) {
			this.grid(p, false, v0, v1, u0, u1, shine, null, false, null);
			return;
		}
		for (int r = 0; r + 1 < n; r++) {
			float a = v0 + (v1 - v0) * len[r] / len[n - 1];
			float b = v0 + (v1 - v0) * len[r + 1] / len[n - 1];
			// 바깥을 향하는 방향: 옆으로 난 단은 중심에서 멀어지는 쪽, 평평한 단은 진행 방향으로 정한다.
			float dy = profile[r + 1][0] - profile[r][0];
			float dr = profile[r + 1][1] - profile[r][1];
			Vector3f[] rowA = p[r];
			Vector3f[] rowB = p[r + 1];
			float dir = profile[n - 1][0] >= profile[0][0] ? 1.0F : -1.0F;
			this.ringBand(rowA, rowB, dy * dir, dr, dir, a, b, u0, u1, shine);
		}
	}

	private void ringBand(Vector3f[] a, Vector3f[] b, float dy, float dr, float dir, float v0, float v1, float u0, float u1, float shine) {
		int n = a.length;
		Vector3f[] normals = new Vector3f[n];
		for (int s = 0; s < n; s++) {
			Vector3f prev = a[s == 0 ? n - 2 : s - 1];
			Vector3f next = a[s == n - 1 ? 1 : s + 1];
			// 둘레 접선을 90도 돌린 것이 바깥 방향
			Vector3f out = new Vector3f(next.z - prev.z, 0, -(next.x - prev.x)).normalize();
			normals[s] = new Vector3f(out.x * dy, -dr * dir, out.z * dy);
			if (normals[s].lengthSquared() < 1.0E-8F) {
				normals[s].set(out);
			}
			normals[s].normalize();
		}
		for (int s = 0; s + 1 < n; s++) {
			float ua = u0 + (u1 - u0) * s / (n - 1);
			float ub = u0 + (u1 - u0) * (s + 1) / (n - 1);
			this.vertex(a[s], ua, v0, normals[s], shine);
			this.vertex(a[s + 1], ub, v0, normals[s + 1], shine);
			this.vertex(b[s + 1], ub, v1, normals[s + 1], shine);
			this.vertex(b[s], ua, v1, normals[s], shine);
		}
	}

	/**
	 * 점 격자를 부드러운 법선으로 잇는다.
	 *
	 * @param bladeUv true 면 첫 축이 u(p0→p1), 둘째 축이 v(q0→q1). false 면 첫 축이 v, 둘째 축이 u
	 * @param facing 법선이 향해야 하는 쪽. null 이면 줄마다의 중심에서 바깥쪽
	 * @param centers 줄마다의 중심. null 이면 평균으로 구한다
	 */
	private void grid(Vector3f[][] p, boolean planarFacing, float p0, float p1, float q0, float q1, float shine, Vector3f facing,
			boolean bladeUv, Vector3f[] centers) {
		int rows = p.length;
		int cols = p[0].length;
		boolean wrap = p[0][0].distance(p[0][cols - 1]) < 1.0E-4F && cols > 3;
		Vector3f[][] n = new Vector3f[rows][cols];
		for (int r = 0; r < rows; r++) {
			Vector3f center = new Vector3f();
			if (facing == null) {
				if (centers != null) {
					center.set(centers[r]);
				} else {
					for (int c = 0; c < cols - 1; c++) {
						center.add(p[r][c]);
					}
					center.div(cols - 1);
				}
			}
			for (int c = 0; c < cols; c++) {
				Vector3f dr = new Vector3f(p[Math.min(rows - 1, r + 1)][c]).sub(p[Math.max(0, r - 1)][c]);
				int prev = c > 0 ? c - 1 : wrap ? cols - 2 : 0;
				int next = c < cols - 1 ? c + 1 : wrap ? 1 : cols - 1;
				Vector3f dc = new Vector3f(p[r][next]).sub(p[r][prev]);
				if (dc.lengthSquared() < 1.0E-9F) {
					int inner = r == 0 ? 1 : r - 1;
					dc = new Vector3f(p[inner][next]).sub(p[inner][prev]);
				}
				Vector3f normal = dr.cross(dc);
				if (normal.lengthSquared() < 1.0E-12F) {
					normal = facing != null ? new Vector3f(facing) : new Vector3f(p[r][c]).sub(center).add(0, 1.0E-4F, 0);
				}
				normal.normalize();
				Vector3f want = facing != null ? facing : new Vector3f(p[r][c]).sub(center);
				if (normal.dot(want) < 0.0F) {
					normal.negate();
				}
				n[r][c] = normal;
			}
		}
		for (int r = 0; r + 1 < rows; r++) {
			for (int c = 0; c + 1 < cols; c++) {
				float a0 = p0 + (p1 - p0) * r / (rows - 1);
				float a1 = p0 + (p1 - p0) * (r + 1) / (rows - 1);
				float b0;
				float b1;
				if (bladeUv && !planarFacing && cols > 8) {
					// 칼날: 실제 높이에 맞춰야 무늬가 늘어나지 않는다.
					float y0 = p[0][0].y;
					float y1 = p[0][cols - 1].y;
					b0 = q0 + (q1 - q0) * (p[r][c].y - y0) / (y1 - y0);
					b1 = q0 + (q1 - q0) * (p[r][c + 1].y - y0) / (y1 - y0);
				} else {
					b0 = q0 + (q1 - q0) * c / (cols - 1);
					b1 = q0 + (q1 - q0) * (c + 1) / (cols - 1);
				}
				if (bladeUv && !planarFacing) {
					this.vertex(p[r][c], a0, b0, n[r][c], shine);
					this.vertex(p[r][c + 1], a0, b1, n[r][c + 1], shine);
					this.vertex(p[r + 1][c + 1], a1, b1, n[r + 1][c + 1], shine);
					this.vertex(p[r + 1][c], a1, b0, n[r + 1][c], shine);
				} else {
					this.vertex(p[r][c], b0, a0, n[r][c], shine);
					this.vertex(p[r][c + 1], b1, a0, n[r][c + 1], shine);
					this.vertex(p[r + 1][c + 1], b1, a1, n[r + 1][c + 1], shine);
					this.vertex(p[r + 1][c], b0, a1, n[r + 1][c], shine);
				}
			}
		}
	}

	/** 위에서 내려다본 그림을 입히는 고리 하나(코등이 앞뒤 면). */
	private void gridPlanar(Vector3f[][] band, float cu, float cv, float scale, float shine, Vector3f facing, Skip skip) {
		int n = band[0].length;
		Vector3f[] normals = new Vector3f[n];
		for (int s = 0; s < n; s++) {
			Vector3f prev = band[0][s == 0 ? n - 2 : s - 1];
			Vector3f next = band[0][s == n - 1 ? 1 : s + 1];
			normals[s] = new Vector3f(band[1][s]).sub(band[0][s]).cross(new Vector3f(next).sub(prev)).normalize();
			if (normals[s].dot(facing) < 0.0F) {
				normals[s].negate();
			}
		}
		for (int s = 0; s + 1 < n; s++) {
			if (skip.test(s)) {
				continue;
			}
			this.planar(band[0][s], cu, cv, scale, normals[s], shine);
			this.planar(band[0][s + 1], cu, cv, scale, normals[s + 1], shine);
			this.planar(band[1][s + 1], cu, cv, scale, normals[s + 1], shine);
			this.planar(band[1][s], cu, cv, scale, normals[s], shine);
		}
	}

	private void planar(Vector3f p, float cu, float cv, float scale, Vector3f n, float shine) {
		this.vertex(p, cu + p.x * scale * 0.92F, cv + p.z * scale, n, shine);
	}

	private void vertex(Vector3f p, float u, float v, Vector3f n, float shine) {
		if (this.size + STRIDE > this.data.length) {
			this.data = Arrays.copyOf(this.data, this.data.length * 2);
		}
		float[] d = this.data;
		int i = this.size;
		d[i] = p.x;
		d[i + 1] = p.y;
		d[i + 2] = p.z;
		d[i + 3] = u / TEX;
		d[i + 4] = v / TEX;
		d[i + 5] = n.x;
		d[i + 6] = n.y;
		d[i + 7] = n.z;
		d[i + 8] = shine;
		this.size += STRIDE;
	}

	private HwandoMesh trim() {
		this.data = Arrays.copyOf(this.data, this.size);
		return this;
	}

	private static float smooth(float t) {
		float x = Math.max(0.0F, Math.min(1.0F, t));
		return x * x * (3.0F - 2.0F * x);
	}

	// ------------------------------------------------------------------ 반사광

	/**
	 * 쇠와 옻칠의 번들거림. 바닐라 셰이더에는 반사광이 없으므로 화면 기준 법선으로 주변을 비춘 것처럼 밝기를 정한다.
	 * 칼을 돌리면 빛이 면을 따라 흐른다.
	 */
	public static float sheen(float nx, float ny, float nz, float shine) {
		if (shine <= 0.01F) {
			return 1.0F;
		}
		// 시선(0,0,1)에 대한 반사 방향
		float ry = 2.0F * nz * ny;
		float rx = 2.0F * nz * nx;
		float rz = 2.0F * nz * nz - 1.0F;
		float sky = smooth(ry * 0.5F + 0.5F);
		// 위쪽 창처럼 좁고 밝은 띠 하나와 옆의 약한 띠 하나
		float key = 1.0F - Math.min(1.0F, Math.abs(ry * 0.80F + rx * -0.45F + rz * 0.10F - 0.62F) / 0.34F);
		float rim = 1.0F - Math.min(1.0F, Math.abs(rx - 0.70F) / 0.26F);
		float value = 0.46F + 0.24F * sky + 0.44F * key * key + 0.16F * rim * rim;
		return 1.0F + (Math.min(1.0F, value) - 1.0F) * Math.min(1.0F, shine);
	}
}
