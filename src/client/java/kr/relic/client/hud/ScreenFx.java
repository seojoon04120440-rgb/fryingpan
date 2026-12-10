package kr.relic.client.hud;

import java.util.ArrayList;
import java.util.List;

import kr.relic.net.RelicNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * 화면 효과 (서버가 ScreenFxPayload 로 켠다): 섬광, 가장자리 물들임, 시간 정지(흑백 막 + 차가운 가장자리), 맥박.
 * 색의 알파가 세기. 접근성 '화면 효과'(Distortion Effects)가 0 이면 섬광은 약하게만 보인다.
 */
public final class ScreenFx {
	private record Effect(int kind, int color, int ticks, long start) {
	}

	private static final List<Effect> EFFECTS = new ArrayList<>();

	private ScreenFx() {
	}

	public static void receive(RelicNet.ScreenFxPayload payload) {
		EFFECTS.add(new Effect(payload.kind(), payload.color(), Math.max(1, payload.ticks()), time()));
	}

	private static long time() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.world == null ? 0 : client.world.getTime();
	}

	public static void clear() {
		EFFECTS.clear();
	}

	public static void render(DrawContext context, float delta) {
		if (EFFECTS.isEmpty()) {
			return;
		}
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		double distortion = MinecraftClient.getInstance().options.getDistortionEffectScale().getValue();
		float now = time() + delta;
		EFFECTS.removeIf(e -> now - e.start() > e.ticks() + 1);
		for (Effect e : EFFECTS) {
			float t = MathHelper.clamp((now - e.start()) / e.ticks(), 0.0F, 1.0F);
			float baseAlpha = ((e.color() >>> 24) & 0xFF) / 255.0F;
			int rgb = e.color() & 0xFFFFFF;
			switch (e.kind()) {
				case RelicNet.ScreenFxPayload.FLASH -> {
					float a = baseAlpha * (1.0F - t) * (1.0F - t) * (float) Math.max(0.35, distortion);
					context.fill(0, 0, w, h, argb(a, rgb));
				}
				case RelicNet.ScreenFxPayload.VIGNETTE -> vignette(context, w, h, baseAlpha * edge(t), rgb);
				case RelicNet.ScreenFxPayload.TIMESTOP -> {
					float a = edge(t);
					context.fill(0, 0, w, h, argb(0.28F * a, 0x8C96A0));
					vignette(context, w, h, baseAlpha * a, rgb);
					// 시계 초침 같은 가는 선이 화면 가운데를 돈다
					float ang = (now - e.start()) * 0.12F;
					int cx = w / 2;
					int cy = h / 2;
					int r = Math.min(w, h) / 3;
					for (int i = 0; i < 40; i++) {
						float k = i / 40.0F;
						int x = cx + Math.round(MathHelper.sin(ang) * r * k);
						int y = cy - Math.round(MathHelper.cos(ang) * r * k);
						context.fill(x, y, x + 1, y + 1, argb(0.35F * a, 0xFFFFFF));
					}
				}
				case RelicNet.ScreenFxPayload.PULSE -> {
					float beat = 0.55F + 0.45F * MathHelper.sin((now - e.start()) * 0.35F);
					vignette(context, w, h, baseAlpha * edge(t) * beat, rgb);
				}
				default -> {
				}
			}
		}
	}

	/** 처음과 끝에 부드럽게 */
	private static float edge(float t) {
		return Math.min(1.0F, Math.min(t * 8.0F, (1.0F - t) * 5.0F));
	}

	private static void vignette(DrawContext context, int w, int h, float alpha, int rgb) {
		if (alpha <= 0.01F) {
			return;
		}
		int band = Math.max(24, h / 4);
		context.fillGradient(0, 0, w, band, argb(alpha, rgb), argb(0, rgb));
		context.fillGradient(0, h - band, w, h, argb(0, rgb), argb(alpha, rgb));
		// 좌우 (세로 그라데이션만 있으니 띠를 여러 장 겹쳐 흉내 낸다)
		int side = Math.max(16, w / 6);
		for (int i = 0; i < 8; i++) {
			float k = 1.0F - i / 8.0F;
			int x0 = side * i / 8;
			int x1 = side * (i + 1) / 8;
			context.fill(x0, 0, x1, h, argb(alpha * k * 0.8F, rgb));
			context.fill(w - x1, 0, w - x0, h, argb(alpha * k * 0.8F, rgb));
		}
	}

	static int argb(float alpha, int rgb) {
		int a = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}
}
