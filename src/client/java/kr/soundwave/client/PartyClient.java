package kr.soundwave.client;

import java.util.UUID;

import kr.soundwave.party.PartyActionPayload;
import kr.soundwave.party.PartySyncPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** 파티: [O] 파티 화면, 화면 왼쪽 위에 다른 파티원의 이름과 체력 */
public final class PartyClient {
	static KeyBinding partyKey;
	static PartySyncPayload state = PartySyncPayload.EMPTY;

	private PartyClient() {
	}

	static void register() {
		partyKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.soundwave.party", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_O, "category.soundwave.guitar"));
		ClientPlayNetworking.registerGlobalReceiver(PartySyncPayload.ID, (payload, context) -> {
			boolean changed = !payload.equals(state);
			state = payload;
			// 바뀐 것이 있을 때만 화면을 다시 짠다 (0.5초마다 버튼을 새로 만들지 않게).
			if (changed && context.client().currentScreen instanceof PartyScreen screen) {
				screen.refresh();
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state = PartySyncPayload.EMPTY);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (partyKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null) {
					send(PartyActionPayload.REQUEST, PartyActionPayload.NONE);
					client.setScreen(new PartyScreen());
				}
			}
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	static void send(int action, UUID target) {
		if (ClientPlayNetworking.canSend(PartyActionPayload.ID)) {
			ClientPlayNetworking.send(new PartyActionPayload(action, target));
		}
	}

	/** 왼쪽 위: 나를 뺀 파티원 이름과 체력 막대 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.getDebugHud().shouldShowDebugHud()
				|| state.members().size() < 2) {
			return;
		}
		int y = 4;
		for (PartySyncPayload.Member m : state.members()) {
			if (m.id().equals(client.player.getUuid())) {
				continue;
			}
			drawMember(context, client, m, 4, y, 70);
			y += 13;
		}
	}

	/** 이름 + 체력 막대 (화면과 HUD 가 함께 쓴다) */
	static void drawMember(DrawContext context, MinecraftClient client, PartySyncPayload.Member m, int x, int y,
			int barWidth) {
		String name = (m.leader() ? "★ " : "") + m.name();
		context.drawTextWithShadow(client.textRenderer, name, x, y, m.online() ? 0xFFFFFFFF : 0xFF808080);
		int by = y + 9;
		context.fill(x, by, x + barWidth, by + 3, 0xA0000000);
		float ratio = m.maxHealth() <= 0 ? 0 : Math.max(0.0F, Math.min(1.0F, m.health() / m.maxHealth()));
		int color = !m.online() ? 0xFF505050 : ratio > 0.5F ? 0xFF55E06A : ratio > 0.25F ? 0xFFE8C040 : 0xFFE84848;
		context.fill(x, by, x + Math.round(barWidth * ratio), by + 3, color);
	}
}
