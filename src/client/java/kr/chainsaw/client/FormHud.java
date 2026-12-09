package kr.chainsaw.client;

import kr.chainsaw.Contract;
import kr.chainsaw.CsmNet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** 핫바 오른쪽: 피 게이지와 스킬 재사용 시간 */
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
		boolean on = state.transformed();
		context.fill(x - 1, y - 1, x + width + 1, y + 6, 0xAA000000);
		context.fill(x, y, x + Math.round(width * ratio), y + 5, on ? 0xFFE0242B : 0xFF8A1B1F);
		Text label = Text.translatable(on ? "hud.chainsawman.blood_on" : "hud.chainsawman.blood", state.blood());
		context.drawTextWithShadow(client.textRenderer, label, x, y - 10, on ? 0xFFFF5555 : 0xFFBBBBBB);
		if (!on) {
			return;
		}
		// 위로 쌓기: 폭주 남은 시간, 그리고 재사용 중인 스킬
		int line = y - 20;
		if (state.cooldown(4) > 0) {
			context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.chainsawman.rampage_left",
					seconds(state.cooldown(4))), x, line, 0xFFFF4040);
			line -= 10;
		}
		String[] keys = {"hud.chainsawman.cd_spin", "hud.chainsawman.cd_dash", "hud.chainsawman.cd_chain", "hud.chainsawman.cd_rampage"};
		for (int i = 0; i < keys.length; i++) {
			if (state.cooldown(i) > 0) {
				context.drawTextWithShadow(client.textRenderer, Text.translatable(keys[i], seconds(state.cooldown(i))), x, line,
						0xFFAAAAAA);
				line -= 10;
			}
		}
	}

	private static int seconds(int ticks) {
		return (ticks + 19) / 20;
	}
}
