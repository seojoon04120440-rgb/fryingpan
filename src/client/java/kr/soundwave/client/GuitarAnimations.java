package kr.soundwave.client;

import java.util.HashMap;
import java.util.Map;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import kr.soundwave.GuitarAnim;
import kr.soundwave.GuitarConfig;
import kr.soundwave.SoundwaveMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * playerAnimator 3인칭 모션: 기타를 든 동안 대기 자세(guitar_idle)가 바닥에 깔리고,
 * 연주 동작(스트로크·하모닉스·벤딩·솔로)과 팜 뮤트(guitar_chug)가 그 위에 겹친다.
 */
public final class GuitarAnimations {
	private static final Identifier IDLE = SoundwaveMod.id("guitar_idle");
	private static final Identifier ACTION = SoundwaveMod.id("guitar_action");
	private static final Identifier CHUG = SoundwaveMod.id("guitar_chug");
	/** 1인칭에서 쓰는 동작 길이 (밀리초) */
	static final int[] DURATION = {500, 800, 600, 800, 7000, 4000};

	record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	/** ACTION 층에 지금 걸린 것: GuitarAnim 번호, 팜 뮤트는 -2 */
	private static final Map<Integer, Integer> CURRENT = new HashMap<>();
	private static final int CHUGGING = -2;

	private GuitarAnimations() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1600, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1601, player -> new ModifierLayer<>());
		ClientTickEvents.END_CLIENT_TICK.register(GuitarAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			CURRENT.clear();
		});
	}

	static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR);
	}

	/** 우클릭을 누르고 있는 팜 뮤트 중인가 */
	static boolean chugging(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(SoundwaveMod.DISTORTION_GUITAR)
				&& player.getItemUseTime() >= GuitarConfig.TAP_TICKS;
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
	}

	private static KeyframeAnimationPlayer animation(Identifier id) {
		return PlayerAnimationRegistry.getAnimation(id) instanceof KeyframeAnimation animation
				? new KeyframeAnimationPlayer(animation) : null;
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> idle = layer(player, IDLE);
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (idle == null || action == null) {
				continue;
			}
			int id = player.getId();
			if (!holding(player)) {
				if (idle.isActive() || action.isActive()) {
					idle.setAnimation(null);
					action.setAnimation(null);
				}
				PLAYS.remove(id);
				CURRENT.remove(id);
				continue;
			}
			if (!idle.isActive()) {
				idle.setAnimation(animation(IDLE));
			}
			Integer current = CURRENT.get(id);
			boolean busy = action.isActive() && current != null && current != CHUGGING && current != GuitarAnim.INSPECT;
			if (chugging(player)) {
				if (!busy && (current == null || current != CHUGGING || !action.isActive())) {
					KeyframeAnimationPlayer chug = animation(CHUG);
					if (chug != null) {
						action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE), chug, true);
						CURRENT.put(id, CHUGGING);
						dropInspect(id);
					}
				}
			} else if (current != null && current == CHUGGING) {
				action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE), null, true);
				CURRENT.remove(id);
			} else if (!action.isActive()) {
				CURRENT.remove(id);
			}
		}
	}

	/** 서버가 알려 준 연주 동작 */
	static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < 0 || anim >= GuitarAnim.COUNT) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		if (!(client.world.getEntityById(entityId) instanceof AbstractClientPlayerEntity player) || !holding(player)) {
			return;
		}
		ModifierLayer<IAnimation> action = layer(player, ACTION);
		KeyframeAnimationPlayer next = animation(SoundwaveMod.id(GuitarAnim.NAMES[anim]));
		if (action != null && next != null) {
			action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), next, true);
			CURRENT.put(entityId, anim);
		}
	}

	/** 자세히 보기 중이면 지난 틱 수(0~80), 아니면 -1 */
	static float inspectTick(int entityId) {
		Play play = current(entityId);
		return play == null || play.anim() != GuitarAnim.INSPECT ? -1.0F : Math.min(1.0F, play.progress()) * 80.0F;
	}

	private static void dropInspect(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.anim() == GuitarAnim.INSPECT) {
			PLAYS.remove(entityId);
		}
	}

	/** 좌클릭·우클릭·솔로를 누르는 순간 서버 응답을 기다리지 않고 자세히 보기를 끊는다. */
	static void cancelInspect(AbstractClientPlayerEntity player) {
		int id = player.getId();
		Play play = PLAYS.get(id);
		if (play == null || play.anim() != GuitarAnim.INSPECT) {
			return;
		}
		PLAYS.remove(id);
		ModifierLayer<IAnimation> action = layer(player, ACTION);
		if (action != null && Integer.valueOf(GuitarAnim.INSPECT).equals(CURRENT.get(id))) {
			action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.INOUTSINE), null, true);
			CURRENT.remove(id);
		}
	}

	/** 지금 하는 연주 동작 (1인칭용). 끝났으면 null */
	static Play current(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}
}
