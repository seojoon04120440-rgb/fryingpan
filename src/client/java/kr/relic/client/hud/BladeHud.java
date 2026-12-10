package kr.relic.client.hud;

import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeStage;
import kr.relic.blade.EvolutionPath;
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

	/** 기술 하나의 재사용 막대 (준비되면 꽉 차고 이름이 밝아진다) */
	private static int cooldownBar(DrawContext context, TextRenderer font, int x, int y, int w, Text name, float left, int color) {
		boolean ready = left <= 0.0F;
		context.getMatrices().push();
		context.getMatrices().translate(x + w + 4, y - 1, 0);
		context.getMatrices().scale(0.6F, 0.6F, 1);
		context.drawTextWithShadow(font, name, 0, 0, ready ? 0xFFFFFFFF : 0xFF707070);
		context.getMatrices().pop();
		context.fill(x, y, x + w, y + 3, 0xAA000000);
		context.fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * (1.0F - left)), y + 2, ready ? color : 0xFF606060);
		return y + 5;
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
		int y = h - 21 - (stage.has(BladeStage.Ability.ULTIMATE_TWO) ? 17 : stage.has(BladeStage.Ability.ULTIMATE) ? 12
				: stage.has(BladeStage.Ability.DASH_SLASH) ? 6 : 0);
		int barW = 62;
		int accent = DialogueHud.colorOf(stage);

		shownGauge = MathHelper.lerp(0.15F, shownGauge, data.gauge());
		String title = data.name().isEmpty() ? "???" : data.name();
		context.drawTextWithShadow(font, Text.literal(title + " Lv." + stage.level), x, y, 0xFF000000 | accent);
		// 유대 단계: 작은 하트 다섯 칸
		int tier = data.bondTier();
		for (int i = 0; i < 5; i++) {
			int hx = x + barW + 4 + i * 5;
			context.fill(hx, y + 2, hx + 4, y + 6, i <= tier && tier > 0 ? 0xFFFFB040 : 0x66FFFFFF);
		}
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
		// Lv.3+: 대시 / Lv.4: 궁극기 재사용 대기, 흡수 충전
		int sy = by + 6;
		if (stage.has(BladeStage.Ability.DASH_SLASH)) {
			sy = cooldownBar(context, font, x, sy, barW, Text.translatable("hud.relicblade.dash"), SkillClient.dashLeft(delta),
					0xFF000000 | accent);
		}
		if (stage.has(BladeStage.Ability.ULTIMATE)) {
			EvolutionPath path = data.pathOrLeaning();
			sy = cooldownBar(context, font, x, sy, barW, Text.translatable("hud.relicblade.ult." + path.key),
					SkillClient.ultLeft(delta), 0xFF000000 | path.color);
			if (stage.has(BladeStage.Ability.ULTIMATE_TWO)) {
				sy = cooldownBar(context, font, x, sy, barW, Text.translatable("hud.relicblade.ult2." + path.key),
						SkillClient.ult2Left(delta), 0xFF000000 | 0xFFC84A);
			}
			if (path == EvolutionPath.ABSORB) {
				float k = data.charge() / (float) BladeConfig.MAX_CHARGE;
				context.fill(x, sy, x + barW, sy + 3, 0xAA000000);
				context.fill(x + 1, sy + 1, x + 1 + Math.round((barW - 2) * k), sy + 2, 0xFF000000 | path.color);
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
