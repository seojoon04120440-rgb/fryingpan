package kr.soundwave.client;

import kr.soundwave.SoundwaveMod;
import kr.soundwave.TabSections;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** 크리에이티브 탭의 구역 배너 그리기 (TabSections 가 넣은 보이지 않는 표시용 칸 위에) */
public final class TabBanners {
	private static final int PANEL = 0xFFC6C6C6;
	private static ItemStack[] icons;

	private TabBanners() {
	}

	/** 크리에이티브 화면에서 표시용 칸은 집거나 누를 수 없다 (SlotMixin). */
	public static boolean hidden(ItemStack stack) {
		return stack.isOf(SoundwaveMod.TAB_SECTION)
				&& MinecraftClient.getInstance().currentScreen instanceof CreativeInventoryScreen;
	}

	private static ItemStack icon(int section) {
		if (icons == null) {
			icons = new ItemStack[] {new ItemStack(SoundwaveMod.DISTORTION_GUITAR), new ItemStack(SoundwaveMod.HEAVY_BASS),
					new ItemStack(SoundwaveMod.FULL_DRUM_KIT), new ItemStack(SoundwaveMod.STAGE_SYNTH),
					new ItemStack(SoundwaveMod.CONCERT_VIOLIN), new ItemStack(SoundwaveMod.ALTO_SAXOPHONE),
					new ItemStack(SoundwaveMod.DJ_CONTROLLER), new ItemStack(SoundwaveMod.VOCAL_MIC)};
		}
		return icons[Math.max(0, Math.min(icons.length - 1, section))];
	}

	public static void draw(DrawContext context, ScreenHandler handler, int x, int y, TextRenderer text) {
		for (Slot slot : handler.slots) {
			ItemStack stack = slot.getStack();
			if (!stack.isOf(SoundwaveMod.TAB_SECTION)) {
				continue;
			}
			int section = TabSections.section(stack);
			int sx = x + slot.x - 1;
			int sy = y + slot.y - 1;
			switch (TabSections.kind(stack)) {
				case TabSections.HEAD -> {
					if (section < 0 || section >= TabSections.SECTIONS.length) {
						continue;
					}
					String name = TabSections.SECTIONS[section];
					Identifier texture = SoundwaveMod.id("textures/gui/section/" + name + ".png");
					context.drawTexture(RenderLayer::getGuiTextured, texture, sx, sy, 0.0F, 0.0F, 162, 18, 162, 18);
					context.drawItem(icon(section), sx + 1, sy + 1);
					context.drawText(text, Text.translatable("itemGroup.soundwave.section." + name), sx + 21, sy + 5,
							0xFFFFFFFF, true);
				}
				case TabSections.BLANK -> context.fill(sx, sy, sx + 18, sy + 18, PANEL); // 빈 슬롯 테두리를 지운다
				default -> {
				}
			}
		}
	}
}
