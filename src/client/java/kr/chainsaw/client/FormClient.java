package kr.chainsaw.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import kr.chainsaw.CsmNet;
import kr.chainsaw.Form;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;

/** 클라이언트 쪽 변신 상태: 누가 변신했는지, 내 피 게이지, 키 입력, 동작 표시 */
public final class FormClient {
	public static final Set<UUID> TRANSFORMED = new HashSet<>();
	@Nullable
	public static CsmNet.FormStatePayload state;
	@Nullable
	static FormRenderer renderer;

	/** 혀를 내미는 시간 (틱): 마지막 공격·포효 뒤 이만큼 */
	public static final int TONGUE_TICKS = 60;
	/** 우클릭을 이만큼(틱) 누르고 있으면 갈기, 그보다 짧으면 돌진 */
	public static final int HOLD_TICKS = 5;

	private static final Map<Integer, Boolean> SWINGING = new HashMap<>();
	private static final Map<Integer, Integer> SWING_COUNT = new HashMap<>();
	/** 엔티티 번호 -> 마지막으로 싸운(휘두름·포효·스킬) 때의 나이 */
	private static final Map<Integer, Integer> LAST_ACTION = new HashMap<>();
	/** 엔티티 번호 -> 폭주가 끝나는 나이 */
	private static final Map<Integer, Integer> RAMPAGE_UNTIL = new HashMap<>();
	private static final Set<Integer> GRINDING = new HashSet<>();

	private static boolean wasUsing;
	private static boolean wasAttacking;
	private static int attackHeld;
	private static int useHeld = -1;
	private static boolean sentGrind;

	private FormClient() {
	}

	public static boolean isTransformed(Entity entity) {
		return entity instanceof AbstractClientPlayerEntity && TRANSFORMED.contains(entity.getUuid());
	}

	/** 이 엔티티를 변신한 모습으로 그려야 하면 그 렌더러. 1인칭의 내 몸(손)은 원래대로 둔다. */
	@Nullable
	public static EntityRenderer<?, ?> rendererFor(Entity entity) {
		if (renderer == null || !isTransformed(entity)) {
			return null;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (entity == client.player && client.options.getPerspective().isFirstPerson()) {
			return null;
		}
		return renderer;
	}

	/** 싸우는 동작을 했다고 기록 (혀가 나오고 체인이 빨리 돈다) */
	public static void markAction(Entity entity) {
		LAST_ACTION.put(entity.getId(), entity.age);
	}

	public static boolean tongueOut(Entity entity) {
		return recentlyFought(entity) || isGrinding(entity) || isRampaging(entity);
	}

	private static boolean recentlyFought(Entity entity) {
		Integer last = LAST_ACTION.get(entity.getId());
		return last != null && entity.age - last >= 0 && entity.age - last < TONGUE_TICKS;
	}

	/** 체인을 빨리 돌릴 때: 싸우는 중, 갈기, 폭주 */
	public static boolean chainFast(Entity entity) {
		return tongueOut(entity);
	}

	public static boolean isGrinding(Entity entity) {
		return GRINDING.contains(entity.getId());
	}

	public static boolean isRampaging(Entity entity) {
		Integer until = RAMPAGE_UNTIL.get(entity.getId());
		return until != null && entity.age < until;
	}

	/** 서버가 보낸 동작 번호를 받는다. */
	static void onAnim(AbstractClientPlayerEntity player, int anim) {
		switch (anim) {
			case Form.GRIND_ON -> {
				GRINDING.add(player.getId());
				markAction(player);
			}
			case Form.GRIND_OFF -> GRINDING.remove(player.getId());
			default -> {
				if (anim >= 0 && anim < Form.ANIMS.length) {
					FormAnimatable.INSTANCE.triggerAnim(player, "action", Form.ANIMS[anim]);
				}
				if (anim == Form.RAMPAGE) {
					RAMPAGE_UNTIL.put(player.getId(), player.age + Form.RAMPAGE_TICKS);
				}
				if (anim != Form.TRANSFORM) {
					markAction(player);
				}
			}
		}
	}

	private static void send(int skill) {
		if (ClientPlayNetworking.canSend(CsmNet.SkillPayload.ID)) {
			ClientPlayNetworking.send(new CsmNet.SkillPayload(skill));
		}
	}

	static void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}
		while (ChainsawClient.CORD_KEY.wasPressed()) {
			if (!CutsceneClient.isActive() && ClientPlayNetworking.canSend(CsmNet.TransformPayload.ID)) {
				ClientPlayNetworking.send(CsmNet.TransformPayload.INSTANCE);
			}
		}
		boolean me = isTransformed(client.player) && !CutsceneClient.isActive();
		skillKey(ChainsawClient.SPIN_KEY, me, Form.SKILL_SPIN);
		skillKey(ChainsawClient.CHAIN_KEY, me, Form.SKILL_CHAIN);
		skillKey(ChainsawClient.RAMPAGE_KEY, me, Form.SKILL_RAMPAGE);

		// 좌클릭을 꾹 누르면 보고 있는 적을 계속 톱질한다 (첫 번째는 바닐라가 친다)
		boolean attacking = client.options.attackKey.isPressed();
		if (me && attacking && client.currentScreen == null && client.interactionManager != null
				&& client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit) {
			attackHeld = wasAttacking ? attackHeld + 1 : 0;
			int interval = isRampaging(client.player) ? Form.RAMPAGE_HIT_INTERVAL : Form.HIT_INTERVAL;
			if (attackHeld >= interval) {
				attackHeld = 0;
				client.interactionManager.attackEntity(client.player, hit.getEntity());
				client.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
			}
		} else {
			attackHeld = 0;
		}
		wasAttacking = attacking;

		// 빈손 우클릭 (블록을 보고 있을 때는 문·상자 쓰기를 위해 빼둔다): 짧게 = 돌진, 꾹 = 갈기
		boolean using = client.options.useKey.isPressed();
		boolean free = me && client.currentScreen == null && client.player.getMainHandStack().isEmpty();
		if (using && !wasUsing && free
				&& (client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.BLOCK)) {
			useHeld = 0;
			sentGrind = false;
		}
		if (useHeld >= 0) {
			if (!me) {
				if (sentGrind) {
					send(Form.SKILL_GRIND_STOP);
				}
				useHeld = -1;
			} else if (using) {
				useHeld++;
				if (!sentGrind && useHeld >= HOLD_TICKS) {
					send(Form.SKILL_GRIND_START);
					sentGrind = true;
				}
			} else {
				send(sentGrind ? Form.SKILL_GRIND_STOP : Form.SKILL_DASH);
				useHeld = -1;
			}
		}
		wasUsing = using;

		// 변신한 플레이어가 팔을 휘두르기 시작하면 좌우 번갈아 베는 동작
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			if (!isTransformed(player)) {
				continue;
			}
			boolean swinging = player.handSwinging;
			boolean before = SWINGING.getOrDefault(player.getId(), false);
			if (swinging && (!before || player.handSwingTicks == 0)) {
				int count = SWING_COUNT.merge(player.getId(), 1, Integer::sum);
				markAction(player);
				FormAnimatable.INSTANCE.triggerAnim(player, "action", count % 2 == 0 ? "attack_left" : "attack_right");
			}
			SWINGING.put(player.getId(), swinging);
		}
	}

	private static void skillKey(KeyBinding key, boolean me, int skill) {
		while (key.wasPressed()) {
			if (me) {
				send(skill);
			}
		}
	}

	static void clear() {
		TRANSFORMED.clear();
		GRINDING.clear();
		RAMPAGE_UNTIL.clear();
		LAST_ACTION.clear();
		state = null;
		useHeld = -1;
	}
}
