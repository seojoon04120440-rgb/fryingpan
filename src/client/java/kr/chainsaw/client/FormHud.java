package kr.chainsaw.client;

import kr.chainsaw.Contract;
import kr.chainsaw.CsmNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** 핫바 오른쪽의 피 게이지와 회전 베기 대기 시간 */
final class FormHud {
	private FormHud() {
	}

	static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		CsmNet.FormStatePayload state = FormClient.state;
		if (state == null || state.stage() != Contract.AWAKENED || client.options.hudHidden || CutsceneClient.isActive()
				|| client.player == null || client.player.isSpectator()) {
			return;
		}
		int width = 72;
		int x = context.getScaledWindowWidth() / 2 + 98;
		int y = context.getScaledWindowHeight() - 14;
		float ratio = Math.max(0.0F, Math.min(1.0F, state.blood() / (float) Contract.MAX_BLOOD));
		boolean on = state.transformed() != 0;
		context.fill(x - 1, y - 1, x + width + 1, y + 6, 0xAA000000);
		context.fill(x, y, x + Math.round(width * ratio), y + 5, on ? 0xFFE0242B : 0xFF8A1B1F);
		Text label = Text.translatable(on ? "hud.chainsawman.blood_on" : "hud.chainsawman.blood", state.blood());
		context.drawTextWithShadow(client.textRenderer, label, x, y - 10, on ? 0xFFFF5555 : 0xFFBBBBBB);
		if (on && state.spinCooldown() > 0) {
			Text spin = Text.translatable("hud.chainsawman.spin", (state.spinCooldown() + 19) / 20);
			context.drawTextWithShadow(client.textRenderer, spin, x, y - 20, 0xFFAAAAAA);
		}
	}
}
