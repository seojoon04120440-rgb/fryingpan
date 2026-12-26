import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import kr.hwando.client.render.HwandoMesh;
import kr.hwando.client.render.HwandoPose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 게임 밖에서 메시와 1인칭 자세를 그대로 그려 보는 도구 (빛 계산은 바닐라 엔티티 셰이더 식). */
public class Preview {
	static BufferedImage tex, main, skin;
	static final int SS = 2;

	static class Canvas {
		final int w, h; final float[] z; final float[] rgb;
		Canvas(int w, int h, int top, int bottom) {
			this.w = w * SS; this.h = h * SS; z = new float[this.w * this.h]; rgb = new float[this.w * this.h * 3];
			java.util.Arrays.fill(z, 1e9f);
			for (int y = 0; y < this.h; y++) for (int x = 0; x < this.w; x++) {
				float t = (float) y / this.h; int i = (y * this.w + x) * 3;
				for (int k = 0; k < 3; k++) { int s = 16 - 8 * k; rgb[i + k] = ((top >> s) & 255) * (1 - t) + ((bottom >> s) & 255) * t; }
			}
		}
		BufferedImage image() {
			BufferedImage o = new BufferedImage(w / SS, h / SS, BufferedImage.TYPE_INT_RGB);
			for (int y = 0; y < h / SS; y++) for (int x = 0; x < w / SS; x++) {
				float[] c = new float[3];
				for (int j = 0; j < SS; j++) for (int i = 0; i < SS; i++) for (int k = 0; k < 3; k++) c[k] += rgb[((y * SS + j) * w + x * SS + i) * 3 + k];
				int p = 0; for (int k = 0; k < 3; k++) p = p << 8 | Math.max(0, Math.min(255, (int) (c[k] / (SS * SS))));
				o.setRGB(x, y, p);
			}
			return o;
		}
	}

	static final Vector3f L0 = new Vector3f(0.2f, 1.0f, -0.7f).normalize(), L1 = new Vector3f(-0.2f, 1.0f, 0.7f).normalize();

	/** view: 모델 → 카메라(-Z 앞). fov 0 이면 직교(scale = 화면 높이의 블록 수). */
	static void draw(Canvas c, HwandoMesh m, Matrix4f view, float fov, float ortho) {
		Matrix3f nm = new Matrix3f(view).invert().transpose();
		float[] d = m.data(); int S = HwandoMesh.STRIDE;
		float f = fov > 0 ? (float) (1 / Math.tan(Math.toRadians(fov / 2))) : 0;
		float[][] v = new float[4][7];
		for (int q = 0; q < m.vertexCount(); q += 4) {
			boolean ok = true;
			for (int k = 0; k < 4; k++) {
				int i = (q + k) * S;
				Vector3f p = view.transformPosition(new Vector3f(d[i], d[i + 1], d[i + 2]));
				Vector3f n = nm.transform(new Vector3f(d[i + 5], d[i + 6], d[i + 7])).normalize();
				float depth = -p.z;
				if (fov > 0 && depth < 0.05f) { ok = false; break; }
				float s = fov > 0 ? f / depth * c.h / 2 : c.h / ortho;
				v[k][0] = c.w / 2f + p.x * s; v[k][1] = c.h / 2f - p.y * s; v[k][2] = fov > 0 ? 1 / depth : 1; v[k][3] = d[i + 3]; v[k][4] = d[i + 4];
				float light = Math.min(1, 0.4f + 0.6f * (Math.max(0, n.dot(L0)) + Math.max(0, n.dot(L1))));
				v[k][5] = light * HwandoMesh.sheen(n.x, n.y, n.z, d[i + 8]); v[k][6] = depth;
			}
			if (!ok) continue;
			tri(c, v[0], v[1], v[2]); tri(c, v[0], v[2], v[3]);
		}
	}

	static void tri(Canvas c, float[] a, float[] b, float[] e) {
		float area = (b[0] - a[0]) * (e[1] - a[1]) - (e[0] - a[0]) * (b[1] - a[1]);
		if (Math.abs(area) < 1e-6) return;
		int x0 = Math.max(0, (int) Math.min(a[0], Math.min(b[0], e[0]))), x1 = Math.min(c.w - 1, (int) Math.max(a[0], Math.max(b[0], e[0])) + 1);
		int y0 = Math.max(0, (int) Math.min(a[1], Math.min(b[1], e[1]))), y1 = Math.min(c.h - 1, (int) Math.max(a[1], Math.max(b[1], e[1])) + 1);
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
			float px = x + .5f, py = y + .5f;
			float w1 = ((px - a[0]) * (e[1] - a[1]) - (e[0] - a[0]) * (py - a[1])) / area;
			float w2 = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area;
			float w0 = 1 - w1 - w2;
			if (w0 < 0 || w1 < 0 || w2 < 0) continue;
			float iw = w0 * a[2] + w1 * b[2] + w2 * e[2];
			float dep = a[2] == 1 && b[2] == 1 ? w0 * a[6] + w1 * b[6] + w2 * e[6] : 1 / iw;
			int i = y * c.w + x;
			if (dep >= c.z[i]) continue;
			float u = (w0 * a[3] * a[2] + w1 * b[3] * b[2] + w2 * e[3] * e[2]) / iw, vv = (w0 * a[4] * a[2] + w1 * b[4] * b[2] + w2 * e[4] * e[2]) / iw;
			int t = tex.getRGB(Math.max(0, Math.min(tex.getWidth() - 1, (int) (u * tex.getWidth()))), Math.max(0, Math.min(tex.getHeight() - 1, (int) (vv * tex.getHeight()))));
			if ((t >>> 24) < 26) continue;
			float l = w0 * a[5] + w1 * b[5] + w2 * e[5];
			c.z[i] = dep; c.rgb[i * 3] = ((t >> 16) & 255) * l; c.rgb[i * 3 + 1] = ((t >> 8) & 255) * l; c.rgb[i * 3 + 2] = (t & 255) * l;
		}
	}

	static Matrix4f tassel(Matrix4f sword) {
		return new Matrix4f(sword).translate(HwandoMesh.curve(HwandoMesh.POMMEL_Y), HwandoMesh.POMMEL_Y, 0);
	}

	static BufferedImage first(HwandoPose.Input in, int w, int h) {
		Canvas c = new Canvas(w, h, 0x8FA6C4, 0x5E6B52);
		Matrix4f s = HwandoPose.sword(in, new Matrix4f());
		draw(c, HwandoMesh.SWORD, s, 70, 0);
		Matrix4f t = tassel(s);
		// 끈은 늘 아래로 늘어진다
		Vector3f o = t.transformPosition(new Vector3f());
		draw(c, HwandoMesh.TASSEL, new Matrix4f().translation(o).scale(HwandoPose.SCALE), 70, 0);
		tex = skin;
		draw(c, HwandoMesh.arm(false, false, false), HwandoPose.arm(s, new Matrix4f()), 70, 0);
		tex = main;
		if (HwandoPose.scabbardVisible(in)) draw(c, HwandoMesh.SCABBARD, HwandoPose.scabbard(in, new Matrix4f()), 70, 0);
		BufferedImage im = c.image();
		Graphics2D g = im.createGraphics(); g.setColor(Color.WHITE); g.fillRect(w / 2 - 4, h / 2, 9, 1); g.fillRect(w / 2, h / 2 - 4, 1, 9);
		return im;
	}

	/** 상자 하나짜리 몸 부위 (모델 좌표, 픽셀). */
	static HwandoMesh dummy;

	static void part(Canvas c, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float ortho, int rgb) {
		BufferedImage keep = tex;
		tex = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB); tex.setRGB(0, 0, 0xFF000000 | rgb);
		// 팔 메시(폭 4, 깊이 4, 높이 12) 를 늘려 상자로 쓴다
		Matrix4f b = new Matrix4f(m).translate((x0 + x1) / 2, y0, (z0 + z1) / 2).scale((x1 - x0) / 4, (y1 - y0) / 34f, (z1 - z0) / 4).translate(0, 2.2f, 0);
		draw(c, HwandoMesh.arm(false, false, false), b, 0, ortho);
		tex = keep;
	}

	static BufferedImage third(float yaw, boolean guard, boolean sheathed) {
		Canvas c = new Canvas(420, 520, 0x55606E, 0x2A2E33);
		float o = 42;
		Matrix4f m = new Matrix4f().rotateX(.18f).rotateY((float) Math.toRadians(yaw)).translate(0, 11, 0).scale(1, -1, -1).rotateY(0);
		part(c, m, -4, -8, -4, 4, 0, 4, o, 0xC69A7C); part(c, m, -4, 0, -2, 4, 12, 2, o, 0x3E4656);
		part(c, m, -4, 12, -2, 0, 24, 2, o, 0x2C2F38); part(c, m, 0, 12, -2, 4, 24, 2, o, 0x2C2F38); part(c, m, 4, 0, -2, 8, 12, 2, o, 0x4A5264);
		Matrix4f arm = new Matrix4f(m).translate(-5, 2, 0);
		if (guard) arm.rotateZYX(0, -0.5236f, -0.9425f); else if (!sheathed) arm.rotateX(-.314f);
		part(c, arm, -3, -2, -2, 1, 10, 2, o, 0x4A5264);
		Matrix4f px = new Matrix4f().scale(16);
		if (!sheathed) {
			Matrix4f hand = new Matrix4f(arm).rotateX((float) Math.toRadians(-90)).rotateY((float) Math.PI).translate(1, 2, -10).mul(px).mul(HwandoPose.inHand(guard, new Matrix4f()));
			draw(c, HwandoMesh.SWORD, hand, 0, o); draw(c, HwandoMesh.TASSEL, tassel(hand).rotateZ(1.15f), 0, o);
		}
		Matrix4f hip = new Matrix4f(m).mul(px).mul(HwandoPose.onHip(new Matrix4f()));
		draw(c, HwandoMesh.SCABBARD, hip, 0, o);
		if (sheathed) { draw(c, HwandoMesh.SWORD, hip, 0, o); draw(c, HwandoMesh.TASSEL, tassel(hip).rotateZ(1.15f), 0, o); }
		return c.image();
	}

	static void gauge(BufferedImage im, float fill, float ghost, boolean ex, float blink, int gui, float cx, float cy) {
		Graphics2D g = im.createGraphics();
		kr.hwando.client.hud.StaminaGauge.draw((x0, y0, x1, y1, x2, y2, rgb, al) -> {
			java.awt.geom.Path2D p = new java.awt.geom.Path2D.Float(); p.moveTo(x0 * gui, y0 * gui); p.lineTo(x1 * gui, y1 * gui); p.lineTo(x2 * gui, y2 * gui); p.closePath();
			g.setColor(new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Math.max(0, Math.min(255, (int) (al * 255))))); g.fill(p);
		}, cx / gui, cy / gui, fill, ghost, ex, blink, 1);
	}

	static BufferedImage sheet(List<BufferedImage> l, int cols) {
		int w = l.get(0).getWidth(), h = l.get(0).getHeight(), rows = (l.size() + cols - 1) / cols;
		BufferedImage o = new BufferedImage(w * cols, h * rows, BufferedImage.TYPE_INT_RGB); Graphics2D g = o.createGraphics();
		for (int i = 0; i < l.size(); i++) g.drawImage(l.get(i), i % cols * w, i / cols * h, null);
		return o;
	}

	static HwandoPose.Input in(float draw, float guard, int slash, float time) {
		HwandoPose.Input i = new HwandoPose.Input(); i.draw = draw; i.guard = guard; i.slash = slash; i.slashTime = time; return i;
	}

	public static void main(String[] a) throws Exception {
		tex = ImageIO.read(new File("src/main/resources/assets/hwando_art/textures/entity/hwando.png"));
		main = tex;
		skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int n = (x * 7 + y * 13) % 5 * 3;
			boolean cuff = y >= 27 || y < 20;
			skin.setRGB(x, y, 0xFF000000 | (cuff ? (198 - n) << 16 | (150 - n) << 8 | (122 - n) : (62 - n) << 16 | (66 - n) << 8 | (76 - n)));
		}
		File out = new File("preview"); out.mkdirs();
		System.out.println("quads sword " + HwandoMesh.SWORD.vertexCount() / 4 + " scabbard " + HwandoMesh.SCABBARD.vertexCount() / 4 + " tassel " + HwandoMesh.TASSEL.vertexCount() / 4);
		String mode = a.length > 0 ? a[0] : "all";
		if (mode.equals("all") || mode.equals("model")) {
			Canvas c = new Canvas(1500, 760, 0x3A3D44, 0x1B1C20);
			float[][] rows = {{0, 4.3f}, {180, 0.0f}};
			for (float[] r : rows) {
				Matrix4f m = new Matrix4f().translate(-4.9f, r[1], 0).rotateZ((float) Math.toRadians(-90)).rotateY((float) Math.toRadians(r[0]));
				draw(c, HwandoMesh.SWORD, m, 0, 15.5f);
				draw(c, HwandoMesh.TASSEL, tassel(m).rotateY((float) Math.toRadians(-r[0])).rotateZ((float) Math.toRadians(-60)), 0, 15.5f);
			}
			Matrix4f m = new Matrix4f().translate(-5.6f, -4.3f, 0).rotateZ((float) Math.toRadians(-90)).rotateY((float) Math.toRadians(20));
			draw(c, HwandoMesh.SCABBARD, m, 0, 15.5f);
			ImageIO.write(c.image(), "png", new File(out, "model.png"));
			// 가까이
			List<BufferedImage> l = new ArrayList<>();
			float[][] close = {{-0.5f, 25, 25, 8f}, {-3.5f, 10, 10, 8.5f}, {14.5f, 0, 0, 8f}, {0, 0, 78, 6.4f}};
			for (float[] k : close) {
				Canvas q = new Canvas(560, 420, 0x4A4E57, 0x1E2024);
				Matrix4f mm = new Matrix4f().rotateX((float) Math.toRadians(k[2])).rotateY((float) Math.toRadians(k[1])).rotateZ((float) Math.toRadians(-62)).translate(0, -k[0], 0);
				draw(q, HwandoMesh.SWORD, mm, 0, k[3]); l.add(q.image());
			}
			ImageIO.write(sheet(l, 2), "png", new File(out, "closeup.png"));
		}
		if (mode.equals("all") || mode.equals("third")) {
			List<BufferedImage> l = new ArrayList<>();
			for (int k = 0; k < 3; k++) for (float y : new float[]{30, -50, 150}) l.add(third(y, k == 1, k == 2));
			ImageIO.write(sheet(l, 3), "png", new File(out, "third_person.png"));
		}
		if (mode.equals("all") || mode.equals("first")) {
			List<BufferedImage> l = new ArrayList<>();
			HwandoPose.Input tired = in(1, 0, -1, 0); tired.tired = 1;
			HwandoPose.Input hit = in(1, 1, -1, 0); hit.recoil = 1;
			for (HwandoPose.Input i : new HwandoPose.Input[]{in(0, 0, -1, 0), in(1, 0, -1, 0), in(1, 1, -1, 0), tired}) l.add(first(i, 800, 450));
			float[][] st = {{1, 1, 0}, {.64f, .82f, 0}, {.38f, .5f, 0}, {.12f, .12f, 1}};
			for (int i = 0; i < 4; i++) gauge(l.get(i), st[i][0], st[i][1], st[i][2] > 0, .8f, 2, 400, 225 + 42);
			ImageIO.write(sheet(l, 2), "png", new File(out, "first_person.png"));
			l.clear();
			for (float t : new float[]{0, .25f, .5f, .62f, .75f, .87f}) l.add(first(in(t, 0, -1, 0), 480, 270));
			for (int s : new int[]{3, 0, 1, 2}) for (float t : new float[]{1.0f, 2.0f, 2.8f, 3.6f, 4.4f, 6.4f}) l.add(first(in(1, 0, s, t), 480, 270));
			ImageIO.write(sheet(l, 6), "png", new File(out, "motion.png"));
		}
	}
}
