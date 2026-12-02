package kr.fryingpan.client;

import java.util.List;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenTabLayout;
import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

/** 전용 크리에이티브 탭을 구역별로 배치하고, 비워 둔 줄에 배너를 그린다. */
public final class KitchenTabClient {
	private static final int COLUMNS = KitchenTabLayout.COLUMNS;
	private static final int VISIBLE_ROWS = 5;
	private static final int BANNER_WIDTH = 162;
	private static final int BANNER_HEIGHT = 18;
	/** 창작 모드 화면의 크기 */
	private static final int SCREEN_WIDTH = 195;
	private static final int SCREEN_HEIGHT = 136;
	/** 칸보다는 위, 마우스에 든 아이템과 설명 창보다는 아래 */
	private static final float DEPTH = 150.0F;

	private KitchenTabClient() {
	}

	static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof CreativeInventoryScreen creative) {
				ScreenEvents.beforeRender(screen).register((current, context, mouseX, mouseY, delta) -> arrange(creative));
				ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> draw(creative, context));
			}
		});
	}

	private static boolean selected(CreativeInventoryScreen screen) {
		return ((FabricCreativeInventoryScreen) screen).getSelectedItemGroup()
				== Registries.ITEM_GROUP.get(FryingPanMod.KITCHEN_GROUP.getValue());
	}

	/** 바닐라가 목록을 새로 채우면(첫 칸에 아이템이 있으면) 구역 배치로 바꾼다. */
	private static void arrange(CreativeInventoryScreen screen) {
		if (!selected(screen)) {
			return;
		}
		List<ItemStack> list = screen.getScreenHandler().itemList;
		if (list.isEmpty() || list.get(0).isEmpty()) {
			return;
		}
		List<ItemStack> arranged = KitchenTabLayout.arrange(List.copyOf(list));
		list.clear();
		list.addAll(arranged);
		screen.getScreenHandler().scrollItems(0.0F);
	}

	private static void draw(CreativeInventoryScreen screen, DrawContext context) {
		if (!selected(screen)) {
			return;
		}
		List<ItemStack> list = screen.getScreenHandler().itemList;
		List<Slot> slots = screen.getScreenHandler().slots;
		int first = firstRow(list, slots);
		if (first < 0) {
			return;
		}
		int left = (screen.width - SCREEN_WIDTH) / 2;
		int top = (screen.height - SCREEN_HEIGHT) / 2;
		for (int row = 0; row < VISIBLE_ROWS; row++) {
			int start = (first + row) * COLUMNS;
			// 배너 줄은 비어 있고, 바로 다음 줄에 그 구역의 첫 아이템이 있다.
			if (start + COLUMNS >= list.size() || !list.get(start).isEmpty() || list.get(start + COLUMNS).isEmpty()) {
				continue;
			}
			KitchenTabLayout.Section section = KitchenTabLayout.sectionOf(list.get(start + COLUMNS).getItem());
			Slot slot = slots.get(row * COLUMNS);
			int x = left + slot.x - 1;
			int y = top + slot.y - 1;
			context.getMatrices().push();
			context.getMatrices().translate(0.0F, 0.0F, DEPTH);
			context.drawTexture(RenderLayer::getGuiTextured,
					FryingPanMod.id("textures/gui/tab_banner/" + section.id() + ".png"), x, y, 0.0F, 0.0F,
					BANNER_WIDTH, BANNER_HEIGHT, BANNER_WIDTH, BANNER_HEIGHT);
			context.getMatrices().translate(0.0F, 0.0F, 1.0F);
			context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer,
					Text.translatable(section.translationKey()), x + BANNER_WIDTH / 2, y + 5,
					section == KitchenTabLayout.Section.LEGENDARY ? 0xFFFFD36A : 0xFFFFF4D6);
			context.getMatrices().pop();
		}
	}

	/** 화면 맨 윗줄이 목록의 몇 번째 줄인지. 알 수 없으면 -1 */
	private static int firstRow(List<ItemStack> list, List<Slot> slots) {
		for (int row = 0; row < VISIBLE_ROWS; row++) {
			ItemStack shown = slots.get(row * COLUMNS).getStack();
			if (shown.isEmpty()) {
				continue;
			}
			for (int index = 0; index < list.size(); index += COLUMNS) {
				if (list.get(index) == shown) {
					return index / COLUMNS - row;
				}
			}
		}
		return -1;
	}
}
