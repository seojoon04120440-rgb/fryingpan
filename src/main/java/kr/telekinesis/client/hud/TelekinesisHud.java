package kr.telekinesis.client.hud;

import kr.telekinesis.client.ClientTkState;
import kr.telekinesis.power.TelekinesisBalance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * 핫바 오른쪽의 작은 염력 패널: 숙련도 레벨, XP 바, 과부하 게이지.
 * 브레이슬릿을 차고 있을 때만 보인다.
 */
public final class TelekinesisHud {
	private static final int W = 62;

	private TelekinesisHud() {
	}

	public static void render(DrawContext ctx, float tickDelta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden || ClientTkState.core == null) return;
		if (mc.player.isSpectator()) return;

		TextRenderer tr = mc.textRenderer;
		int sw = ctx.getScaledWindowWidth();
		int sh = ctx.getScaledWindowHeight();
		int x = sw / 2 + 98;
		int y = sh - 23;

		int level = ClientTkState.level();
		boolean flash = ClientTkState.levelUpFlash > 0 && (ClientTkState.levelUpFlash / 4) % 2 == 0;
		int titleColor = flash ? 0xFFFFFFFF : 0xFFC9A7FF;

		// 배경
		ctx.fill(x - 2, y - 2, x + W + 2, y + 20, 0x88150A26);
		ctx.fill(x - 2, y - 2, x + W + 2, y - 1, 0xAA9B5DE5);

		ctx.drawTextWithShadow(tr, Text.translatable("hud.telekinesis.level", level), x, y, titleColor);

		// XP 바
		float prog = TelekinesisBalance.progress(ClientTkState.xp);
		int by = y + 10;
		ctx.fill(x, by, x + W, by + 3, 0xFF2A1840);
		ctx.fill(x, by, x + Math.round(W * prog), by + 3, level >= TelekinesisBalance.MAX_LEVEL ? 0xFFF0D8FF : 0xFFA56BFF);

		// 과부하 게이지
		int sy = y + 15;
		if (ClientTkState.overloadTicks > 0) {
			boolean blink = (mc.player.age / 3) % 2 == 0;
			ctx.fill(x, sy, x + W, sy + 3, blink ? 0xFFB01E3C : 0xFF5A0F1F);
			String secs = String.format("%.1f", ClientTkState.overloadTicks / 20f);
			ctx.drawTextWithShadow(tr, Text.translatable("hud.telekinesis.overload", secs), x + W + 5, y + 5, 0xFFFF5577);
		} else if (ClientTkState.maxStrain > 0 && ClientTkState.displayStrain > 0.5f) {
			float s = MathHelper.clamp(ClientTkState.displayStrain / ClientTkState.maxStrain, 0f, 1f);
			int col = lerpColor(0xFF7FE3FF, 0xFFFF4466, s);
			ctx.fill(x, sy, x + W, sy + 3, 0xFF1E1430);
			ctx.fill(x, sy, x + Math.round(W * s), sy + 3, col);
		}
	}

	private static int lerpColor(int a, int b, float t) {
		int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		int r = (int) MathHelper.lerp(t, ar, br);
		int g = (int) MathHelper.lerp(t, ag, bg);
		int bl = (int) MathHelper.lerp(t, ab, bb);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}
}
