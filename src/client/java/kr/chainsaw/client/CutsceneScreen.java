package kr.chainsaw.client;

import java.util.List;

import kr.chainsaw.AwakeningScript;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** 컷신 화면: 위아래 검은 띠, 포치타의 대사, 심장 박동에 맞춘 붉은 맥박, 시동 순간의 큰 글자와 섬광 */
final class CutsceneScreen extends Screen {
	/** 대사: 시작, 끝, 번역 키 */
	private record Line(int from, int to, String key, boolean pochita) {
	}

	private static final Line[] LINES = {
			new Line(4, 46, "cutscene.chainsawman.narration", false),
			new Line(50, 125, "cutscene.chainsawman.line1", true),
			new Line(130, 205, "cutscene.chainsawman.line2", true),
			new Line(210, 290, "cutscene.chainsawman.line3", true),
			new Line(295, AwakeningScript.CORD - 2, "cutscene.chainsawman.line4", true),
			new Line(AwakeningScript.CORD, AwakeningScript.REV, "cutscene.chainsawman.cord", false)};

	CutsceneScreen() {
		super(Text.translatable("cutscene.chainsawman.title"));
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
		// 뒤 화면(게임)을 흐리게 하지 않는다.
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		float t = CutsceneClient.tick() + delta;
		int w = this.width;
		int h = this.height;

		// 처음은 암전 (쓰러진 직후)
		if (t < 46.0F) {
			float a = t < 14.0F ? 1.0F : 1.0F - (t - 14.0F) / 32.0F;
			context.fill(0, 0, w, h, argb(a, 0x000000));
		}
		// 심장 박동에 맞춘 붉은 맥박, 시동 이후 더 붉게
		float pulse = AwakeningScript.pulse(t);
		float red = pulse * 0.28F + (t >= AwakeningScript.REV && t < AwakeningScript.BURST ? 0.18F : 0.0F);
		if (red > 0.0F) {
			context.fillGradient(0, 0, w, h / 3, argb(red, 0x8A0000), argb(0.0F, 0x8A0000));
			context.fillGradient(0, h * 2 / 3, w, h, argb(0.0F, 0x8A0000), argb(red, 0x8A0000));
			context.fill(0, 0, w, h, argb(red * 0.35F, 0x5A0000));
		}
		// 뚜껑이 터지는 섬광
		if (t >= AwakeningScript.BURST && t < AwakeningScript.BURST + 14.0F) {
			float a = 1.0F - (t - AwakeningScript.BURST) / 14.0F;
			context.fill(0, 0, w, h, argb(a * 0.85F, 0xFFF4E8));
		}

		// 위아래 검은 띠 (영화 화면)
		int bar = Math.round(h * 0.12F * MathHelper.clamp(t / 20.0F, 0.0F, 1.0F));
		if (t > AwakeningScript.LENGTH - 16) {
			bar = Math.round(bar * MathHelper.clamp((AwakeningScript.LENGTH - t) / 16.0F, 0.0F, 1.0F));
		}
		context.fill(0, 0, w, bar, 0xFF000000);
		context.fill(0, h - bar, w, h, 0xFF000000);

		for (Line line : LINES) {
			if (t >= line.from() && t < line.to()) {
				drawLine(context, line, t);
			}
		}

		// 전기톱 시동: 크게 흔들리는 글자
		if (t >= AwakeningScript.REV && t < AwakeningScript.BURST + 20) {
			Text vroom = Text.translatable("cutscene.chainsawman.vroom").formatted(Formatting.RED, Formatting.BOLD);
			float scale = t < AwakeningScript.BURST ? 2.4F + 0.15F * MathHelper.sin(t * 2.0F) : 3.2F;
			float jitter = t < AwakeningScript.BURST ? 3.0F : 1.0F;
			context.getMatrices().push();
			context.getMatrices().translate(w / 2.0F + jitter * MathHelper.sin(t * 5.1F), h / 2.0F - 20.0F
					+ jitter * MathHelper.sin(t * 6.3F + 2.0F), 0.0F);
			context.getMatrices().scale(scale, scale, 1.0F);
			int tw = this.textRenderer.getWidth(vroom);
			context.drawTextWithShadow(this.textRenderer, vroom, -tw / 2, -4, 0xFFFFFFFF);
			context.getMatrices().pop();
		}
	}

	/** 아래쪽 대사 상자: 한 글자씩 써 내려간다. */
	private void drawLine(DrawContext context, Line line, float t) {
		String full = Text.translatable(line.key()).getString();
		int shown = MathHelper.clamp(Math.round((t - line.from()) * 1.4F), 0, full.length());
		Text body = Text.literal(full.substring(0, shown)).formatted(line.pochita() ? Formatting.WHITE : Formatting.GRAY,
				line.pochita() ? Formatting.RESET : Formatting.ITALIC);
		int boxWidth = Math.min(320, this.width - 40);
		int x = (this.width - boxWidth) / 2;
		int bottom = this.height - Math.round(this.height * 0.12F) - 8;
		List<OrderedText> lines = this.textRenderer.wrapLines(body, boxWidth - 16);
		int boxHeight = 10 + lines.size() * 11 + (line.pochita() ? 12 : 0);
		int top = bottom - boxHeight;
		float fade = MathHelper.clamp(Math.min(t - line.from(), line.to() - t) / 5.0F, 0.0F, 1.0F);
		context.fill(x, top, x + boxWidth, bottom, argb(0.6F * fade, 0x000000));
		int y = top + 6;
		if (line.pochita()) {
			context.drawTextWithShadow(this.textRenderer,
					Text.translatable("cutscene.chainsawman.pochita").formatted(Formatting.GOLD, Formatting.BOLD), x + 8, y,
					0xFFFFFFFF);
			y += 12;
		}
		for (OrderedText text : lines) {
			context.drawTextWithShadow(this.textRenderer, text, x + 8, y, 0xFFFFFFFF);
			y += 11;
		}
	}

	private static int argb(float alpha, int rgb) {
		int a = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}
}
