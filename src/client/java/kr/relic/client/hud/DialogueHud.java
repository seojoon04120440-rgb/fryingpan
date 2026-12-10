package kr.relic.client.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import kr.relic.blade.BladeStage;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

/**
 * 검의 대사 자막 (핫바 위 가운데). 한 글자씩 써 내려가고(타자기), 글자마다 짧은 전자음이 섞인다.
 * Lv.1 은 글자가 깨졌다가 돌아오는 잡음(글리치)이 있고, 단계가 오를수록 말투 색이 바뀐다.
 * 시스템 메시지(진화 해금 등)는 화면 위쪽에 크게.
 */
public final class DialogueHud {
	private static final String NOISE = "#%&@$*!?/\\<>▓▒░";
	private static final Random RANDOM = Random.create();

	private record Line(int stage, String speaker, String text, int ticks, int style) {
		boolean glitch() {
			return (style & RelicNet.DialoguePayload.GLITCH) != 0;
		}

		boolean system() {
			return (style & RelicNet.DialoguePayload.SYSTEM) != 0;
		}
	}

	private static final Deque<Line> QUEUE = new ArrayDeque<>();
	private static Line current;
	private static int age;
	private static Line system;
	private static int systemAge;

	private DialogueHud() {
	}

	public static void receive(RelicNet.DialoguePayload payload) {
		String text = payload.text();
		if ((payload.style() & RelicNet.DialoguePayload.TRANSLATE) != 0) {
			String[] parts = text.split("\\|", 2);
			text = parts.length == 2 ? Text.translatable(parts[0], Text.translatable(parts[1])).getString()
					: Text.translatable(parts[0]).getString();
		}
		Line line = new Line(payload.stage(), payload.speaker(), text, payload.ticks(), payload.style());
		if (line.system()) {
			system = line;
			systemAge = 0;
			return;
		}
		// 밀린 대사가 많으면 오래된 것은 버린다
		while (QUEUE.size() >= 3) {
			QUEUE.pollFirst();
		}
		QUEUE.add(line);
	}

	public static void clear() {
		QUEUE.clear();
		current = null;
		system = null;
	}

	public static void tick(MinecraftClient client) {
		if (system != null && ++systemAge > system.ticks()) {
			system = null;
		}
		if (current == null) {
			current = QUEUE.pollFirst();
			age = 0;
			if (current != null) {
				blip(client, 1.0F, 0.55F);
			}
			return;
		}
		age++;
		int shown = shownChars(current, age);
		if (shown < current.text().length() && age % 3 == 0) {
			blip(client, 0.85F + RANDOM.nextFloat() * 0.5F, 0.16F);
		}
		// 다음 대사가 기다리면 조금 빨리 넘긴다
		int stay = QUEUE.isEmpty() ? current.ticks() : Math.min(current.ticks(), current.text().length() + 30);
		if (age > stay) {
			current = null;
		}
	}

	private static void blip(MinecraftClient client, float pitch, float volume) {
		client.getSoundManager().play(PositionedSoundInstance.master(RelicSounds.VOICE_BLIP, pitch, volume));
	}

	private static int shownChars(Line line, float age) {
		return MathHelper.clamp(Math.round(age * 1.25F), 0, line.text().length());
	}

	public static void render(DrawContext context, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.options.hudHidden && current == null && system == null) {
			return;
		}
		TextRenderer font = client.textRenderer;
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		if (system != null) {
			renderSystem(context, font, w, h, delta);
		}
		if (current == null) {
			return;
		}
		Line line = current;
		float t = age + delta;
		float fadeIn = MathHelper.clamp(t / 4.0F, 0.0F, 1.0F);
		float fadeOut = MathHelper.clamp((line.ticks() - t) / 8.0F, 0.0F, 1.0F);
		float alpha = Math.min(fadeIn, fadeOut);
		if (alpha <= 0.02F) {
			return;
		}
		BladeStage stage = BladeStage.byLevel(line.stage());
		String shown = line.text().substring(0, shownChars(line, t));
		if (line.glitch()) {
			shown = glitch(shown, t);
		}
		int boxW = Math.min(300, w - 40);
		List<OrderedText> wrapped = font.wrapLines(Text.literal(shown), boxW - 20);
		int lines = Math.max(1, font.wrapLines(Text.literal(line.text()), boxW - 20).size());
		int boxH = 16 + lines * 10;
		int x = (w - boxW) / 2;
		int y = h - 82 - boxH;
		int accent = colorOf(stage);
		context.fill(x, y, x + boxW, y + boxH, argb(0.62F * alpha, 0x08080A));
		context.fill(x, y, x + 2, y + boxH, argb(alpha, accent));
		// 화자: 이름을 붙여 줬으면 그 이름, 아니면 ??? (Lv.1 은 이름도 깜빡인다)
		String name = stage == BladeStage.DORMANT && RANDOM.nextInt(12) == 0 ? "?¿?" : line.speaker();
		context.drawTextWithShadow(font, Text.literal(name).formatted(Formatting.BOLD), x + 8, y - 9, argb(alpha, accent));
		int ty = y + 8;
		for (OrderedText row : wrapped) {
			context.drawTextWithShadow(font, row, x + 10, ty, argb(alpha, 0xF2F2F2));
			ty += 10;
		}
		// 커서
		if (shown.length() < line.text().length() || ((int) t / 6) % 2 == 0) {
			context.fill(x + boxW - 10, y + boxH - 7, x + boxW - 5, y + boxH - 5, argb(alpha, accent));
		}
	}

	private static void renderSystem(DrawContext context, TextRenderer font, int w, int h, float delta) {
		float t = systemAge + delta;
		float alpha = Math.min(MathHelper.clamp(t / 4.0F, 0, 1), MathHelper.clamp((system.ticks() - t) / 10.0F, 0, 1));
		if (alpha <= 0.02F) {
			return;
		}
		String text = system.glitch() && t < 14 ? glitch(system.text(), t * 3) : system.text();
		int accent = colorOf(BladeStage.byLevel(system.stage()));
		float scale = 1.6F;
		int tw = font.getWidth(text);
		context.getMatrices().push();
		context.getMatrices().translate(w / 2.0F, h * 0.22F, 0);
		context.getMatrices().scale(scale, scale, 1);
		context.fill(-tw / 2 - 8, -5, tw / 2 + 8, 13, argb(0.55F * alpha, 0x000000));
		context.fill(-tw / 2 - 8, 12, tw / 2 + 8, 13, argb(alpha, accent));
		context.drawText(font, text, -tw / 2 + 1, 0, argb(alpha * 0.6F, 0x00FFFF), false);
		context.drawTextWithShadow(font, text, -tw / 2, 0, argb(alpha, 0xFFFFFF));
		context.getMatrices().pop();
	}

	/** 몇 글자를 잡음 글자로 잠깐 바꿔 보여 준다 (공백은 그대로) */
	private static String glitch(String text, float t) {
		if (text.isEmpty()) {
			return text;
		}
		Random r = Random.create((long) (t / 2) * 31L + text.length());
		if (r.nextInt(4) != 0) {
			return text;
		}
		StringBuilder sb = new StringBuilder(text);
		int n = 1 + r.nextInt(2);
		for (int i = 0; i < n; i++) {
			int at = r.nextInt(sb.length());
			if (sb.charAt(at) != ' ') {
				sb.setCharAt(at, NOISE.charAt(r.nextInt(NOISE.length())));
			}
		}
		return sb.toString();
	}

	/** 말한 검의 색. Lv.4 는 분기 색을 쓰고 싶지만 대사 신호에는 단계만 있으므로 단계 색 */
	public static int colorOf(BladeStage stage) {
		return switch (stage) {
			case DORMANT -> 0xE0262B;
			case AWAKENED -> 0xFF5A3C;
			case OVERDRIVE -> 0x39E6FF;
			case ASCENDED -> 0xD77CFF;
			case ZENITH -> 0xFFC84A;
		};
	}

	static int argb(float alpha, int rgb) {
		int a = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
		return (a << 24) | (rgb & 0xFFFFFF);
	}
}
