package kr.relic.client.cutscene;

import kr.relic.blade.BladeConfig;
import kr.relic.cutscene.DrawScript;
import kr.relic.net.RelicNet;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

/**
 * 컷신 화면 효과: 위아래 검은 띠(영화 화면), 뽑는 순간의 붉은 노이즈·주사선·글리치 블록,
 * 부팅 글자("SYSTEM REBOOT"), 진화 순간의 섬광. 이 화면이 떠 있는 동안 조작이 막힌다.
 */
final class CutsceneScreen extends Screen {
	private final Random noise = Random.create();

	CutsceneScreen() {
		super(Text.translatable("cutscene.relicblade.title"));
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// 게임 화면을 흐리게 하지 않는다
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		float t = DrawCutsceneClient.tick() + delta;
		int len = DrawCutsceneClient.length();
		boolean evolve = DrawCutsceneClient.kind() == RelicNet.CutscenePayload.EVOLVE;
		int w = this.width;
		int h = this.height;

		// 영화 화면 띠
		float barIn = MathHelper.clamp(t / 10.0F, 0.0F, 1.0F);
		float barOut = MathHelper.clamp((len - t) / 10.0F, 0.0F, 1.0F);
		int bar = Math.round(h * 0.11F * Math.min(barIn, barOut));
		context.fill(0, 0, w, bar, 0xFF000000);
		context.fill(0, h - bar, w, h, 0xFF000000);

		int burst = evolve ? BladeConfig.EVOLVE_SWAP : DrawScript.YANK;
		float since = t - burst;
		// 버티는 동안 가장자리가 붉게 맥박
		if (since < 0) {
			float pulse = evolve ? MathHelper.clamp(t / burst, 0, 1) : MathHelper.clamp((t - DrawScript.STRUGGLE) / 20.0F, 0, 1);
			float a = pulse * (0.12F + 0.08F * MathHelper.sin(t * 0.9F));
			context.fillGradient(0, bar, w, bar + h / 4, argb(a, 0x6A0000), argb(0, 0x6A0000));
			context.fillGradient(0, h - bar - h / 4, w, h - bar, argb(0, 0x6A0000), argb(a, 0x6A0000));
		}
		// 뽑는/바뀌는 순간: 섬광 → 붉은 노이즈 → 글리치
		if (since >= 0 && since < 3) {
			context.fill(0, 0, w, h, argb(0.85F * (1.0F - since / 3.0F), evolve ? 0xFFFFFF : 0xFFE0E0));
		}
		if (since >= 0 && since < 22) {
			float k = 1.0F - since / 22.0F;
			context.fill(0, 0, w, h, argb(0.22F * k, 0x900000));
			// 주사선
			for (int y = bar; y < h - bar; y += 3) {
				context.fill(0, y, w, y + 1, argb(0.10F * k, 0x000000));
			}
			// 글리치 블록 (틱마다 바뀜)
			noise.setSeed((long) (t * 3));
			int blocks = Math.round(14 * k);
			for (int i = 0; i < blocks; i++) {
				int bw = 20 + noise.nextInt(Math.max(1, w / 3));
				int bh = 2 + noise.nextInt(9);
				int bx = noise.nextInt(Math.max(1, w - bw));
				int by = bar + noise.nextInt(Math.max(1, h - 2 * bar - bh));
				int color = noise.nextInt(3) == 0 ? 0x00FFFF : 0xFF1E1E;
				context.fill(bx, by, bx + bw, by + bh, argb(0.35F * k, color));
			}
		}
		// 부팅 글자
		if (since >= 2 && since < (evolve ? 24 : DrawScript.LOWER - DrawScript.YANK)) {
			Text title = evolve ? Text.translatable("cutscene.relicblade.protocol").formatted(Formatting.RED, Formatting.BOLD)
					: Text.translatable("cutscene.relicblade.reboot").formatted(Formatting.RED, Formatting.BOLD);
			drawGlitchText(context, title, w / 2, h / 2 - 34, 2.2F, t);
			if (!evolve) {
				int pct = Math.min(100, Math.round((since - 2) * 4.7F));
				Text sub = Text.translatable("cutscene.relicblade.core", pct).formatted(Formatting.GRAY);
				drawGlitchText(context, sub, w / 2, h / 2 - 12, 1.0F, t);
			}
		}
	}

	/** 글자를 빨강·청록으로 살짝 어긋나게 겹쳐 그린다 (색수차) */
	private void drawGlitchText(DrawContext context, Text text, int cx, int cy, float scale, float t) {
		int tw = this.textRenderer.getWidth(text);
		float jitter = (noise.nextFloat() - 0.5F) * 2.0F;
		context.getMatrices().push();
		context.getMatrices().translate(cx, cy, 0);
		context.getMatrices().scale(scale, scale, 1);
		String plain = text.getString();
		context.drawText(this.textRenderer, plain, -tw / 2 - 1 + Math.round(jitter), 0, 0xAA00FFFF, false);
		context.drawText(this.textRenderer, plain, -tw / 2 + 1, Math.round(jitter * 0.5F), 0xAAFF0000, false);
		context.drawTextWithShadow(this.textRenderer, text, -tw / 2, 0, 0xFFFFFFFF);
		context.getMatrices().pop();
	}

	private static int argb(float alpha, int rgb) {
		int a = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}
}
