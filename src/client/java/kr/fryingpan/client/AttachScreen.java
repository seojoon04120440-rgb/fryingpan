package kr.fryingpan.client;

import java.util.ArrayList;
import java.util.List;

import kr.fryingpan.AttachActionPayload;
import kr.fryingpan.Attachments;
import kr.fryingpan.KitchenWeapons;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * 부착물 화면: 손에 든 무기를 크게 보여 주고, 조준경·날끝·손잡이·양념 네 칸에 부착물을 끼우거나 뺀다.
 * 칸마다 한 줄이며, 그 무기에 맞는 부착물(일반 + 그 무기 전용)만 나온다.
 */
public final class AttachScreen extends Screen {
	private record Entry(Attachments.Def def, int index, ButtonWidget button) {
	}

	private final List<Entry> entries = new ArrayList<>();

	public AttachScreen() {
		super(Text.translatable("screen.fryingpan.attach"));
	}

	private ItemStack weapon() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
	}

	private int rowTop(int slot) {
		return height / 2 - 74 + slot * 34;
	}

	@Override
	protected void init() {
		entries.clear();
		ItemStack weapon = weapon();
		int left = width / 2 + 4;
		int[] column = new int[Attachments.SLOTS];
		for (int i = 0; i < Attachments.ALL.size(); i++) {
			Attachments.Def def = Attachments.ALL.get(i);
			if (!Attachments.fits(def, weapon)) {
				continue;
			}
			int index = i;
			int x = left + 62 + column[def.slot()]++ * 24;
			ButtonWidget button = addDrawableChild(ButtonWidget.builder(Text.empty(), b ->
					ClientPlayNetworking.send(new AttachActionPayload(index))).dimensions(x, rowTop(def.slot()) + 6, 22, 22).build());
			entries.add(new Entry(def, i, button));
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		int x = width / 2 - 190;
		int y = height / 2 - 90;
		context.fill(x, y, x + 380, y + 192, 0xCC10131A);
		context.drawBorder(x, y, 380, 192, 0xFFC8A255);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		ItemStack weapon = weapon();
		if (client.player == null || !KitchenWeapons.isWeapon(weapon)) {
			close();
			return;
		}
		String[] equipped = Attachments.all(weapon);
		for (Entry entry : entries) {
			Attachments.Def def = entry.def();
			boolean on = def.id().equals(equipped[def.slot()]);
			int have = client.player.getInventory().count(def.item());
			entry.button().active = on || have > 0;
			Text name = Text.translatable(def.item().getTranslationKey());
			List<Text> lines = new ArrayList<>();
			lines.add(on ? name.copy().formatted(Formatting.GOLD) : name.copy().formatted(Formatting.WHITE));
			lines.add(Text.translatable("tooltip.fryingpan.charm_" + def.id()).formatted(Formatting.GRAY));
			if (def.weapon() != null) {
				lines.add(Text.translatable("screen.fryingpan.attach_only").formatted(Formatting.LIGHT_PURPLE));
			}
			lines.add(on ? Text.translatable("screen.fryingpan.attach_click_remove").formatted(Formatting.YELLOW)
					: Text.literal("x" + have).formatted(have > 0 ? Formatting.GREEN : Formatting.DARK_GRAY));
			Text joined = Text.empty();
			for (int i = 0; i < lines.size(); i++) {
				joined = Text.empty().append(joined).append(i == 0 ? Text.empty() : Text.literal("\n")).append(lines.get(i));
			}
			entry.button().setTooltip(Tooltip.of(joined));
		}
		super.render(context, mouseX, mouseY, delta);
		int left = width / 2 + 4;
		for (int slot = 0; slot < Attachments.SLOTS; slot++) { // 칸 이름과 끼운 것 표시
			int top = rowTop(slot);
			context.drawTextWithShadow(textRenderer, Text.translatable("screen.fryingpan.attach_slot_" + slot).formatted(Formatting.GOLD),
					left + 2, top + 2, 0xFFE9C46A);
			context.drawTextWithShadow(textRenderer, equipped[slot] == null ? Text.translatable("screen.fryingpan.attach_empty").formatted(Formatting.DARK_GRAY)
					: Text.translatable(Attachments.def(equipped[slot]).item().getTranslationKey()).formatted(Formatting.WHITE),
					left + 2, top + 16, 0xFFFFFFFF);
		}
		for (Entry entry : entries) {
			context.drawItem(new ItemStack(entry.def().item()), entry.button().getX() + 3, entry.button().getY() + 3);
		}
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 84, 0xFFE9C46A);
		// 왼쪽: 무기를 크게
		var matrices = context.getMatrices();
		matrices.push();
		matrices.translate(width / 2 - 150, height / 2 - 52, 0);
		matrices.scale(6.0F, 6.0F, 1.0F);
		context.drawItem(weapon, 0, 0);
		matrices.pop();
		context.drawCenteredTextWithShadow(textRenderer, weapon.getName(), width / 2 - 100, height / 2 + 56, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.fryingpan.attach_help").formatted(Formatting.GRAY),
				width / 2, height / 2 + 78, 0xFFAAAAAA);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (AttachClient.KEY.matchesKey(keyCode, scanCode)) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
