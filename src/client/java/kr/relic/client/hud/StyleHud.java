package kr.relic.client.hud;

import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/**
 * 스타일 랭크 (화면 오른쪽 가운데): 큰 랭크 글자, 다음 랭크까지 막대, 연속 타수. 랭크가 오르면 글자가 튀어 오른다.
 * D 로 떨어진 채 3초가 지나면 사라진다.
 */
public final class StyleHud {
	private static final String[] RANKS = {"D", "C", "B", "A", "S", "SS", "SSS"};
	private static final String[] WORDS = {"Dull", "Cool", "Bravo", "Awesome", "Stylish", "Savage", "SSSensational"};
	private static final int[] COLORS = {0x8A8A8A, 0x6FB6FF, 0x7CFF9A, 0xFFD24A, 0xFF7A2E, 0xFF3A5A, 0xFF4AF0};
	private static int rank;
	private static float progress;
	private static float shown;
	private static int combo;
	private static long changedAt = -1000;
	private static long lastSeen = -1000;

	private StyleHud() {
	}

	public static void receive(RelicNet.StylePayload payload) {
		long now = time();
		if (payload.rank() != rank) {
			changedAt = now;
		}
		rank = payload.rank();
		progress = payload.progress();
		combo = payload.combo();
		if (rank > 0 || progress > 0.01F) {
			lastSeen = now;
		}
	}

	private static long time() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.world == null ? 0 : client.world.getTime();
	}

	public static void render(DrawContext context, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || !client.player.getMainHandStack().isOf(RelicItems.RELIC_BLADE)) {
			return;
		}
		float now = time() + delta;
		float fade = MathHelper.clamp(1.0F - (now - lastSeen - 60) / 20.0F, 0.0F, 1.0F);
		if (fade <= 0.01F) {
			return;
		}
		shown = MathHelper.lerp(0.25F, shown, progress);
		TextRenderer font = client.textRenderer;
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		int x = w - 70;
		int y = h / 2 - 30;
		int color = COLORS[rank];
		float pop = MathHelper.clamp(1.0F - (now - changedAt) / 6.0F, 0.0F, 1.0F);
		float scale = 2.6F + pop * 1.2F + (rank >= 4 ? 0.08F * MathHelper.sin(now * 0.6F) : 0.0F);
		String letter = RANKS[rank];
		context.getMatrices().push();
		context.getMatrices().translate(x + 22, y + 12, 0);
		context.getMatrices().scale(scale, scale, 1);
		int tw = font.getWidth(letter);
		// 그림자처럼 어긋난 색 겹침
		context.drawText(font, letter, -tw / 2 + 1, -4 + 1, ScreenFx.argb(0.55F * fade, 0x000000), false);
		context.drawText(font, letter, -tw / 2, -4, ScreenFx.argb(fade, color), false);
		context.getMatrices().pop();
		context.drawTextWithShadow(font, Text.literal(WORDS[rank]).formatted(Formatting.ITALIC), x, y + 26,
				ScreenFx.argb(0.85F * fade, color));
		context.fill(x, y + 37, x + 56, y + 40, ScreenFx.argb(0.6F * fade, 0x000000));
		context.fill(x + 1, y + 38, x + 1 + Math.round(54 * shown), y + 39, ScreenFx.argb(fade, color));
		if (combo > 1) {
			context.drawTextWithShadow(font, Text.literal(combo + " HIT"), x, y + 43, ScreenFx.argb(0.8F * fade, 0xFFFFFF));
		}
	}
}
