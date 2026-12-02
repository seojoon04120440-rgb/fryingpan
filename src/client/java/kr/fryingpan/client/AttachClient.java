package kr.fryingpan.client;

import kr.fryingpan.KitchenWeapons;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import kr.fryingpan.Attachments;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/** 부착물 화면 열기 키 (기본 U)와 툴팁 */
public final class AttachClient {
	public static KeyBinding KEY;

	private AttachClient() {
	}

	public static void register() {
		KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fryingpan.attach", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_U, "category.fryingpan.attach"));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (KEY.wasPressed()) {
				if (client.player != null && client.currentScreen == null && !client.player.isSpectator()
						&& KitchenWeapons.isWeapon(client.player.getMainHandStack())) {
					client.setScreen(new AttachScreen());
				} else if (client.player != null && client.currentScreen == null) {
					client.player.sendMessage(Text.translatable("message.fryingpan.attach_need_weapon"), true);
				}
			}
		});
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (!KitchenWeapons.isWeapon(stack)) {
				return;
			}
			for (String id : Attachments.all(stack)) {
				if (id != null) {
					lines.add(Text.translatable("tooltip.fryingpan.attached",
							Text.translatable(Attachments.def(id).item().getTranslationKey())).formatted(Formatting.GOLD));
				}
			}
		});
	}
}
