package kr.relic.client.hud;

import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.registry.RelicItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * 검을 들고 있을 때 핫바 오른쪽의 작은 동기화 게이지: 단계, XP 막대, 100% 면 '진화 가능' 깜빡임.
 * F1(화면 숨기기)이면 숨는다.
 */
public final class BladeHud {
	private static float shownGauge;

	private BladeHud() {
	}

	public static void render(DrawContext context, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden) {
			return;
		}
		ItemStack stack = client.player.getMainHandStack();
		if (!stack.isOf(RelicItems.RELIC_BLADE)) {
			shownGauge = 0;
			return;
		}
		BladeData data = BladeProgress.get(stack);
		BladeStage stage = data.stage();
		TextRenderer font = client.textRenderer;
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		int x = w / 2 + 98;
		int y = h - 21;
		int barW = 62;
		int accent = DialogueHud.colorOf(stage);

		shownGauge = MathHelper.lerp(0.15F, shownGauge, data.gauge());
		context.drawTextWithShadow(font, Text.literal("??? Lv." + stage.level), x, y, 0xFF000000 | accent);
		int by = y + 10;
		context.fill(x, by, x + barW, by + 4, 0xAA000000);
		if (stage.xpToNext > 0) {
			context.fill(x + 1, by + 1, x + 1 + Math.round((barW - 2) * shownGauge), by + 3, 0xFF000000 | accent);
			// 눈금 4칸
			for (int i = 1; i < 4; i++) {
				int tx = x + barW * i / 4;
				context.fill(tx, by + 1, tx + 1, by + 3, 0x66000000);
			}
		}
		if (data.evolutionReady()) {
			long time = client.world == null ? 0 : client.world.getTime();
			if ((time / 6) % 2 == 0) {
				Text hint = Text.translatable("hud.relicblade.ready");
				context.drawTextWithShadow(font, hint, x, y - 10, 0xFFFF4040);
			}
		} else if (stage.xpToNext > 0 && data.xp() >= stage.xpToNext) {
			context.drawTextWithShadow(font, Text.translatable("hud.relicblade.locked"), x, y - 10, 0xFF808080);
		}
	}
}
