package kr.fryingpan.client;

import kr.fryingpan.AttachActionPayload;
import kr.fryingpan.Attachments;
import kr.fryingpan.KitchenWeapons;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 부착물 화면: 손에 든 무기를 크게 보여 주고, 부착물 5종 중 하나를 끼우거나 뺀다. */
public final class AttachScreen extends Screen {
	private final ButtonWidget[] buttons = new ButtonWidget[Attachments.IDS.size()];

	public AttachScreen() {
		super(Text.translatable("screen.fryingpan.attach"));
	}

	@Override
	protected void init() {
		int left = width / 2 + 10;
		int top = height / 2 - 66;
		for (int i = 0; i < buttons.length; i++) {
			int slot = i;
			buttons[i] = addDrawableChild(ButtonWidget.builder(Text.empty(), button ->
					ClientPlayNetworking.send(new AttachActionPayload(slot))).dimensions(left + 22, top + i * 26, 146, 22).build());
		}
	}

	private ItemStack weapon() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		int x = width / 2 - 190;
		int y = height / 2 - 90;
		context.fill(x, y, x + 380, y + 180, 0xCC10131A);
		context.drawBorder(x, y, 380, 180, 0xFFC8A255);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		ItemStack weapon = weapon();
		if (client.player == null || !KitchenWeapons.isWeapon(weapon)) {
			close();
			return;
		}
		String current = Attachments.of(weapon);
		for (int i = 0; i < buttons.length; i++) {
			String id = Attachments.IDS.get(i);
			int have = client.player.getInventory().count(Attachments.itemOf(id));
			boolean on = id.equals(current);
			Text name = Text.translatable(Attachments.itemOf(id).getTranslationKey());
			buttons[i].setMessage(on ? Text.literal("▶ ").append(name).formatted(Formatting.GOLD)
					: Text.empty().append(name).append(Text.literal("  x" + have).formatted(Formatting.GRAY)));
			buttons[i].active = on || have > 0;
		}
		super.render(context, mouseX, mouseY, delta);
		int left = width / 2 + 10;
		int top = height / 2 - 66;
		for (int i = 0; i < buttons.length; i++) {
			context.drawItem(new ItemStack(Attachments.itemOf(Attachments.IDS.get(i))), left + 2, top + i * 26 + 3);
		}
		context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 82, 0xFFE9C46A);
		// 왼쪽: 무기를 크게
		var matrices = context.getMatrices();
		matrices.push();
		matrices.translate(width / 2 - 120, height / 2 - 48, 0);
		matrices.scale(5.0F, 5.0F, 1.0F);
		context.drawItem(weapon, 0, 0);
		matrices.pop();
		context.drawCenteredTextWithShadow(textRenderer, weapon.getName(), width / 2 - 100, height / 2 + 50, 0xFFFFFFFF);
		Text status = current == null ? Text.translatable("screen.fryingpan.attach_none").formatted(Formatting.GRAY)
				: Text.translatable("screen.fryingpan.attach_on", Text.translatable(Attachments.itemOf(current).getTranslationKey()))
						.formatted(Formatting.GOLD);
		context.drawCenteredTextWithShadow(textRenderer, status, width / 2 - 100, height / 2 + 64, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.fryingpan.attach_help").formatted(Formatting.GRAY),
				width / 2, height / 2 + 76, 0xFFAAAAAA);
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
