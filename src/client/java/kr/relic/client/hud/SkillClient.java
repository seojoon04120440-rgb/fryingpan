package kr.relic.client.hud;

import org.lwjgl.glfw.GLFW;

import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.client.cutscene.DrawCutsceneClient;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;

/**
 * 궁극기 키(기본 X, 설정 → 조작 → ??? 에서 바꿀 수 있음, 웅크리고 누르면 Lv.5 두 번째 궁극기)와 재사용 대기 표시용 상태.
 * 대시 참격은 키가 아니라 웅크리고 우클릭이다.
 */
public final class SkillClient {
	public static KeyBinding ULT_KEY;
	private static long dashUntil;
	private static long ultUntil;
	private static long ult2Until;
	private static int ult2Total = 1;
	private static int dashTotal = 1;
	private static int ultTotal = 1;

	private SkillClient() {
	}

	public static void register() {
		ULT_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.relicblade.ultimate", InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_X, "category.relicblade"));
	}

	public static void receive(RelicNet.SkillStatePayload payload) {
		long now = time();
		dashUntil = now + payload.dashCooldown();
		ultUntil = now + payload.ultCooldown();
		if (payload.dashCooldown() > 0) {
			dashTotal = payload.dashCooldown();
		}
		if (payload.ultCooldown() > 0) {
			ultTotal = payload.ultCooldown();
		}
		ult2Until = now + payload.ult2Cooldown();
		if (payload.ult2Cooldown() > 0) {
			ult2Total = payload.ult2Cooldown();
		}
	}

	public static void tick(MinecraftClient client) {
		while (ULT_KEY.wasPressed()) {
			if (client.player == null || DrawCutsceneClient.isActive()) {
				continue;
			}
			ItemStack stack = client.player.getMainHandStack();
			if (stack.isOf(RelicItems.RELIC_BLADE) && BladeProgress.get(stack).stage().has(BladeStage.Ability.ULTIMATE)
					&& ClientPlayNetworking.canSend(RelicNet.UltimatePayload.ID)) {
				// 웅크리고 누르면 Lv.5 두 번째 궁극기
				ClientPlayNetworking.send(new RelicNet.UltimatePayload(client.player.isSneaking()));
			}
		}
	}

	private static long time() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.world == null ? 0 : client.world.getTime();
	}

	/** 남은 비율 (0 = 준비됨, 1 = 막 썼음) */
	public static float dashLeft(float delta) {
		return left(dashUntil, dashTotal, delta);
	}

	public static float ultLeft(float delta) {
		return left(ultUntil, ultTotal, delta);
	}

	public static float ult2Left(float delta) {
		return left(ult2Until, ult2Total, delta);
	}

	public static int ultSecondsLeft() {
		return (int) Math.max(0, (ultUntil - time() + 19) / 20);
	}

	private static float left(long until, int total, float delta) {
		float remain = until - (time() + delta);
		return remain <= 0 ? 0.0F : Math.min(1.0F, remain / Math.max(1, total));
	}
}
