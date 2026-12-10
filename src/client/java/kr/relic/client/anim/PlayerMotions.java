package kr.relic.client.anim;

import org.jetbrains.annotations.Nullable;

import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import kr.relic.RelicMod;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.Motion;
import kr.relic.client.cutscene.DrawCutsceneClient;
import kr.relic.registry.RelicItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/**
 * playerAnimator 전신 모션 재생.
 *
 * <p>층 두 개: ACTION(공격·패링·발도·진화, 우선순위 높음)과 POSE(반복 자세: Lv.2 패링 자세, Lv.1 어깨에 걸치기).
 * 모션 파일은 assets/relicblade/player_animations/*.json (emotecraft 형식, tools/gen_player_anims.py 로 생성).
 * 블록벤치의 Player Animator 플러그인이나 Emotecraft 로 만든 json 을 같은 이름으로 덮어써도 된다.
 *
 * <p>1인칭: 공격 모션은 THIRD_PERSON_MODEL (1인칭에서도 3인칭 팔과 검이 같은 궤적으로 보임).
 */
public final class PlayerMotions {
	public static final Identifier ACTION_LAYER = RelicMod.id("action");
	public static final Identifier POSE_LAYER = RelicMod.id("pose");

	private PlayerMotions() {
	}

	public static void register() {
		// 숫자가 클수록 위에 덮인다 (다른 모드 모션 1000 근처와 겹치지 않게)
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION_LAYER, 1600, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(POSE_LAYER, 1590, player -> new ModifierLayer<>());
	}

	@SuppressWarnings("unchecked")
	@Nullable
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		IAnimation animation = PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
		return animation instanceof ModifierLayer<?> layer ? (ModifierLayer<IAnimation>) layer : null;
	}

	/** 모션 재생 (반복 모션은 POSE 층, 나머지는 ACTION 층) */
	public static void play(AbstractClientPlayerEntity player, Motion motion) {
		if (motion == Motion.NONE) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player, motion.loop ? POSE_LAYER : ACTION_LAYER);
		KeyframeAnimation data = animation(motion);
		if (layer == null || data == null) {
			return;
		}
		KeyframeAnimationPlayer anim = new KeyframeAnimationPlayer(data)
				.setFirstPersonMode(motion.firstPerson ? FirstPersonMode.THIRD_PERSON_MODEL : FirstPersonMode.NONE)
				.setFirstPersonConfiguration(new FirstPersonConfiguration(true, false, true, false));
		int fade = motion == Motion.DRAW || motion == Motion.EVOLVE ? 4 : motion.loop ? 4 : 1;
		layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fade, Ease.OUTQUAD), anim);
	}

	/** 반복 자세 멈춤 */
	public static void stopPose(AbstractClientPlayerEntity player) {
		ModifierLayer<IAnimation> layer = layer(player, POSE_LAYER);
		if (layer != null && layer.getAnimation() != null) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(4, Ease.INOUTSINE), null);
		}
	}

	public static void stopAction(AbstractClientPlayerEntity player) {
		ModifierLayer<IAnimation> layer = layer(player, ACTION_LAYER);
		if (layer != null && layer.getAnimation() != null) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE), null);
		}
	}

	@Nullable
	private static KeyframeAnimation animation(Motion motion) {
		return PlayerAnimationRegistry.getAnimation(RelicMod.id(motion.file)) instanceof KeyframeAnimation k ? k : null;
	}

	/** 지금 POSE 층에 켜 둔 반복 자세 (플레이어마다) */
	private static final java.util.Map<Integer, Motion> POSES = new java.util.HashMap<>();

	/**
	 * 매 틱: 화면 안 모든 플레이어의 반복 자세를 맞춘다.
	 * Lv.2 이상을 들고 우클릭 중이면 패링 자세, Lv.1 을 들고 가만히 있으면 어깨에 걸치기.
	 * (다른 사람의 '아이템 사용 중' 상태는 서버가 이미 동기화해 주므로 따로 신호가 필요 없다)
	 */
	public static void tick(MinecraftClient client) {
		if (client.world == null) {
			POSES.clear();
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			Motion want = wantedPose(player);
			Motion have = POSES.getOrDefault(player.getId(), Motion.NONE);
			if (want == have) {
				continue;
			}
			if (want == Motion.NONE) {
				stopPose(player);
			} else {
				play(player, want);
			}
			POSES.put(player.getId(), want);
		}
		if (POSES.size() > 64) {
			POSES.keySet().removeIf(id -> client.world.getEntityById(id) == null);
		}
	}

	private static Motion wantedPose(AbstractClientPlayerEntity player) {
		ItemStack main = player.getMainHandStack();
		if (!main.isOf(RelicItems.RELIC_BLADE) || player.isSpectator()) {
			return Motion.NONE;
		}
		if (player == MinecraftClient.getInstance().player && DrawCutsceneClient.isActive()) {
			return Motion.NONE;
		}
		BladeStage stage = BladeProgress.get(main).stage();
		if (player.isUsingItem() && player.getActiveItem() == main && stage.has(BladeStage.Ability.PARRY)) {
			return Motion.LV2_GUARD;
		}
		boolean still = player.limbAnimator.getSpeed() < 0.08F && player.isOnGround();
		if (stage == BladeStage.DORMANT && still && !player.isSneaking() && !player.isSwimming() && !player.isUsingItem()) {
			return Motion.LV1_CARRY;
		}
		return Motion.NONE;
	}
}
