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
import kr.soundwave.Instruments;
import kr.soundwave.SoundwaveMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * playerAnimator 3인칭 모션: 악기를 든 동안 대기 자세(guitar_idle / bass_idle)가 바닥에 깔리고,
 * 연주 동작과 우클릭 홀드 반복 동작(guitar_chug / bass_pulse)이 그 위에 겹친다.
 */
public final class GuitarAnimations {
	private static final Identifier IDLE = SoundwaveMod.id("guitar_idle");
	private static final Identifier ACTION = SoundwaveMod.id("guitar_action");
	private static final Identifier CHUG = SoundwaveMod.id("guitar_chug");
	private static final Identifier BASS_IDLE = SoundwaveMod.id("bass_idle");
	private static final Identifier BASS_PULSE = SoundwaveMod.id("bass_pulse");
	private static final Identifier DRUM_CARRY = SoundwaveMod.id("drum_carry");
	private static final Identifier DRUM_SEAT = SoundwaveMod.id("drum_seat");
	private static final Identifier DRUM_ROLL = SoundwaveMod.id("drum_roll");
	private static final Identifier SYNTH_CARRY = SoundwaveMod.id("synth_carry");
	private static final Identifier SYNTH_STAND = SoundwaveMod.id("synth_stand");
	private static final Identifier SYNTH_GLISS = SoundwaveMod.id("synth_gliss");
	private static final Identifier VIOLIN_IDLE = SoundwaveMod.id("violin_idle");
	private static final Identifier VIOLIN_LEGATO = SoundwaveMod.id("violin_legato");
	private static final Identifier ALTO_IDLE = SoundwaveMod.id("alto_idle");
	private static final Identifier ALTO_CHARGE = SoundwaveMod.id("alto_charge");
	private static final Identifier DJ_CARRY = SoundwaveMod.id("dj_carry");
	private static final Identifier DJ_DECK = SoundwaveMod.id("dj_deck");
	private static final Identifier DJ_BUILDUP = SoundwaveMod.id("dj_buildup");
	private static final Identifier VOCAL_CARRY = SoundwaveMod.id("vocal_carry");
	private static final Identifier VOCAL_STAND = SoundwaveMod.id("vocal_stand");
	private static final Identifier VOCAL_HIGH = SoundwaveMod.id("vocal_high");
	/** 1인칭에서 쓰는 동작 길이 (밀리초), GuitarAnim 번호 순서 */
	static final int[] DURATION = {500, 800, 600, 800, 7000, 4000, 500, 800, 600, 900, 7000, 4000,
			500, 300, 300, 300, 700, 900, 7500, 4000,
			300, 400, 400, 400, 400, 600, 800, 7500, 4000,
			300, 300, 300, 300, 400, 800, 7500, 4200,
			300, 300, 300, 300, 600, 900, 7500, 4000,
			300, 300, 300, 300, 300, 650, 900, 7500, 4000,
			400, 400, 400, 400, 400, 700, 900, 7500, 4000};

	record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	/** ACTION 층에 지금 걸린 것: GuitarAnim 번호, 팜 뮤트는 -2 */
	private static final Map<Integer, Integer> CURRENT = new HashMap<>();
	/** IDLE 층에 지금 걸린 대기 자세 */
	private static final Map<Integer, Identifier> IDLE_NOW = new HashMap<>();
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
			IDLE_NOW.clear();
		});
	}

	static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& Instruments.isInstrument(player.getMainHandStack());
	}

	static boolean bass(PlayerEntity player) {
		return player.getMainHandStack().isOf(SoundwaveMod.HEAVY_BASS);
	}

	/** 우클릭을 누르고 있는 중인가 (기타 팜 뮤트, 베이스 슬랩 연타) */
	static boolean chugging(PlayerEntity player) {
		return player.isUsingItem() && Instruments.isInstrument(player.getActiveItem())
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
				IDLE_NOW.remove(id);
				continue;
			}
			boolean bass = bass(player);
			boolean drum = player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT);
			boolean synth = player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH);
			boolean violin = player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN);
			boolean alto = player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE);
			boolean dj = player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER);
			boolean vocal = player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC);
			Identifier want = vocal ? (player.getVehicle() instanceof kr.soundwave.VocalStandEntity ? VOCAL_STAND : VOCAL_CARRY)
					: dj ? (player.getVehicle() instanceof kr.soundwave.DjStandEntity ? DJ_DECK : DJ_CARRY)
					: alto ? ALTO_IDLE : violin ? VIOLIN_IDLE : synth ? (player.getVehicle() instanceof kr.soundwave.SynthStandEntity ? SYNTH_STAND : SYNTH_CARRY)
					: drum ? (player.getVehicle() instanceof kr.soundwave.DrumSeatEntity ? DRUM_SEAT : DRUM_CARRY)
					: bass ? BASS_IDLE : IDLE;
			if (!idle.isActive() || !want.equals(IDLE_NOW.get(id))) {
				idle.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE), animation(want), true);
				IDLE_NOW.put(id, want);
			}
			Integer current = CURRENT.get(id);
			boolean busy = action.isActive() && current != null && current != CHUGGING && !GuitarAnim.inspect(current);
			if (chugging(player)) {
				if (!busy && (current == null || current != CHUGGING || !action.isActive())) {
					KeyframeAnimationPlayer chug = animation(vocal ? VOCAL_HIGH : dj ? DJ_BUILDUP : alto ? ALTO_CHARGE : violin ? VIOLIN_LEGATO : synth ? SYNTH_GLISS : drum ? DRUM_ROLL : bass ? BASS_PULSE : CHUG);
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
		return play == null || !GuitarAnim.inspect(play.anim()) ? -1.0F : Math.min(1.0F, play.progress()) * 80.0F;
	}

	/** anim 자세히 보기 중이면 시작부터 지난 틱 수 (실제 시간), 아니면 -1 */
	static float inspectTicks(int entityId, int anim) {
		Play play = PLAYS.get(entityId);
		if (play == null || play.anim() != anim) {
			return -1.0F;
		}
		float ticks = (Util.getMeasuringTimeMs() - play.start()) / 50.0F;
		return ticks > DURATION[anim] / 50.0F ? -1.0F : ticks;
	}

	private static void dropInspect(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && GuitarAnim.inspect(play.anim())) {
			PLAYS.remove(entityId);
		}
	}

	/** 좌클릭·우클릭·솔로를 누르는 순간 서버 응답을 기다리지 않고 자세히 보기를 끊는다. */
	static void cancelInspect(AbstractClientPlayerEntity player) {
		int id = player.getId();
		Play play = PLAYS.get(id);
		if (play == null || !GuitarAnim.inspect(play.anim())) {
			return;
		}
		PLAYS.remove(id);
		ModifierLayer<IAnimation> action = layer(player, ACTION);
		Integer current = CURRENT.get(id);
		if (action != null && current != null && GuitarAnim.inspect(current)) {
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
