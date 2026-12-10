package kr.relic.client.anim;

import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.Motion;
import kr.relic.client.cutscene.DrawCutsceneClient;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.random.Random;

/**
 * 공격 키를 누른 순간 (MinecraftClientMixin → doAttack 머리): 이 검을 들고 있으면
 * 단계에 맞는 공격 모션을 바로 재생하고, 서버에 알린다 (헛스윙 기록, 다른 사람 화면의 모션).
 *
 * <p>Lv.1: 내려찍기·마구 휘두르기·손등 후려치기 중 무작위, 헛치면 절반은 휘청.
 * Lv.2: 1타 → 2타 → 3타(검기) 순서. 1.5초 쉬면 처음부터.
 */
public final class AttackInput {
	private static final Random RANDOM = Random.create();
	private static final Motion[] CRUDE = {Motion.LV1_OVERHEAD, Motion.LV1_FLAIL, Motion.LV1_BACKHAND};
	private static Motion lastCrude = Motion.NONE;
	private static int combo;
	private static long lastSwingTick = -100;

	private AttackInput() {
	}

	public static void onAttack(MinecraftClient client, int attackCooldown) {
		ClientPlayerEntity player = client.player;
		if (player == null || attackCooldown > 0 || client.crosshairTarget == null || player.isSpectator()
				|| DrawCutsceneClient.isActive() || player.hasVehicle()) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(RelicItems.RELIC_BLADE)) {
			return;
		}
		HitResult.Type type = client.crosshairTarget.getType();
		if (type == HitResult.Type.BLOCK) {
			return; // 블록 캐기는 그대로
		}
		boolean miss = type == HitResult.Type.MISS;
		long now = client.world == null ? 0 : client.world.getTime();
		BladeStage stage = BladeProgress.get(stack).stage();
		Motion motion;
		if (stage == BladeStage.DORMANT) {
			if (miss && RANDOM.nextBoolean()) {
				motion = Motion.LV1_STUMBLE;
			} else {
				do {
					motion = CRUDE[RANDOM.nextInt(CRUDE.length)];
				} while (motion == lastCrude && RANDOM.nextInt(3) != 0);
				lastCrude = motion;
			}
		} else {
			combo = now - lastSwingTick <= 30 ? combo % 3 + 1 : 1;
			motion = switch (combo) {
				case 2 -> Motion.LV2_SLASH_2;
				case 3 -> Motion.LV2_SLASH_3;
				default -> Motion.LV2_SLASH_1;
			};
		}
		lastSwingTick = now;
		PlayerMotions.play(player, motion);
		if (ClientPlayNetworking.canSend(RelicNet.SwingPayload.ID)) {
			ClientPlayNetworking.send(new RelicNet.SwingPayload(motion.ordinal(), miss));
		}
	}
}
