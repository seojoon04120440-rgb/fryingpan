package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.SkillCooldownPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.item.Item;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;

/** 주방 무기를 들면 핫바 오른쪽에 F 특수공격의 남은 시간을 보여 준다. */
final class SkillHud {
	/** 다 찼을 때 잠깐 밝게 보여 주는 시간(틱) */
	private static final int FLASH_TICKS = 20;

	/** 이보다 짧은 재사용 대기시간은 소리로 알리지 않는다. */
	private static final int CHIME_TICKS = 100;

	private record Cooldown(long end, int total) {
	}

	private static final Map<Item, Cooldown> COOLDOWNS = new HashMap<>();
	/** 게임이 멈춰 있지 않은 동안 흐르는 틱 */
	private static long now;

	private SkillHud() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SkillCooldownPayload.ID, (payload, context) -> {
			if (payload.item() < 0) {
				COOLDOWNS.clear();
			} else {
				COOLDOWNS.put(Item.byRawId(payload.item()),
						new Cooldown(now + payload.remaining(), Math.max(1, payload.total())));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> COOLDOWNS.clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.isPaused()) {
				now++;
				chime(client);
			}
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> render(context));
	}

	/** 들고 있는 무기의 긴 특수공격이 다시 차는 순간 작게 알려 준다. */
	private static void chime(MinecraftClient client) {
		if (client.player == null || client.player.isSpectator()) {
			return;
		}
		Cooldown cooldown = COOLDOWNS.get(client.player.getMainHandStack().getItem());
		if (cooldown != null && cooldown.end() == now && cooldown.total() >= CHIME_TICKS) {
			client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
					1.5F, 0.2F));
		}
	}

	private static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !KitchenWeapons.isWeapon(client.player.getMainHandStack())) {
			return;
		}
		Cooldown cooldown = COOLDOWNS.get(client.player.getMainHandStack().getItem());
		long left = cooldown == null ? 0L : cooldown.end() - now;
		Text key = client.options.swapHandsKey.getBoundKeyLocalizedText();
		Text label = left > 0L ? Text.translatable("hud.fryingpan.skill_wait", key, (left + 19L) / 20L)
				: Text.translatable("hud.fryingpan.skill_ready", key);
		boolean flash = cooldown != null && left <= 0L && left > -FLASH_TICKS;
		int color = left > 0L ? 0xFFB0B0B0 : flash && now / 3L % 2L == 0L ? 0xFFFFFFFF : 0xFF6CFF7A;
		float filled = left <= 0L ? 1.0F : MathHelper.clamp(1.0F - left / (float) cooldown.total(), 0.0F, 1.0F);

		// 핫바 오른쪽. 왼손잡이의 보조 손 칸이나 핫바식 공격 표시기가 있으면 그만큼 비켜 그린다.
		boolean rightHanded = client.player.getMainArm() == Arm.RIGHT;
		boolean occupied = rightHanded
				? client.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR
				: !client.player.getOffHandStack().isEmpty();
		int width = Math.max(36, client.textRenderer.getWidth(label) + 8);
		int x = context.getScaledWindowWidth() / 2 + 97 + (occupied ? 24 : 0);
		int y = context.getScaledWindowHeight() - 19;
		context.fill(x, y, x + width, y + 17, 0x90000000);
		context.drawCenteredTextWithShadow(client.textRenderer, label, x + width / 2, y + 3, color);
		context.fill(x + 2, y + 13, x + 2 + (int) ((width - 4) * filled), y + 15,
				left > 0L ? 0xFFFF8A33 : 0xFF3FD95A);
	}
}
