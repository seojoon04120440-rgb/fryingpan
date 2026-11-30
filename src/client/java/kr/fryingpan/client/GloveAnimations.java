package kr.fryingpan.client;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import kr.fryingpan.FryingPanMod;
import kr.fryingpan.GloveAnim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * 3인칭 전신 모션 (playerAnimator).
 * 아래 층은 복싱 자세(대기·가드), 위 층은 주먹·위빙·난타 모션을 재생한다.
 */
public final class GloveAnimations {
	private static final Identifier STANCE = FryingPanMod.id("glove_stance");
	private static final Identifier ACTION = FryingPanMod.id("glove_action");
	/** GloveAnim 번호 순서 */
	private static final String[] NAMES = {"glove_jab", "glove_straight", "glove_hook", "glove_weave_left",
			"glove_weave_right", "glove_catch", "glove_throw", "glove_rush"};

	private static final Map<PlayerEntity, String> STANCES = new WeakHashMap<>();

	private GloveAnimations() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(STANCE, 900, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1000, player -> new ModifierLayer<>());
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
	}

	private static KeyframeAnimation find(String name) {
		return PlayerAnimationRegistry.getAnimation(FryingPanMod.id(name)) instanceof KeyframeAnimation animation
				? animation : null;
	}

	/** 복싱 자세나 주먹 모션이 몸을 움직이고 있는지 */
	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> stance = layer(client, STANCE);
		ModifierLayer<IAnimation> action = layer(client, ACTION);
		return (stance != null && stance.isActive()) || (action != null && action.isActive());
	}

	/** 매 틱: 들고 있는 상태에 맞춰 대기·가드 자세를 바꾼다. */
	static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			String wanted = stanceFor(player);
			String current = STANCES.getOrDefault(player, "");
			if (wanted.equals(current)) {
				continue;
			}
			ModifierLayer<IAnimation> layer = layer(player, STANCE);
			if (layer == null) {
				continue;
			}
			KeyframeAnimation animation = wanted.isEmpty() ? null : find(wanted);
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE),
					animation == null ? null : new KeyframeAnimationPlayer(animation), true);
			STANCES.put(player, wanted);
		}
	}

	private static String stanceFor(AbstractClientPlayerEntity player) {
		if (!player.isAlive() || player.isSpectator() || !player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)
				|| player.isInSwimmingPose() || player.isGliding() || player.isSleeping() || player.hasVehicle()
				|| player.isClimbing()) {
			return "";
		}
		return player.isUsingItem() ? "glove_guard" : "glove_idle";
	}

	static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) {
			return;
		}
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player)) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player, ACTION);
		if (layer == null) {
			return;
		}
		if (anim == GloveAnim.STOP) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(4, Ease.INOUTSINE), null);
			return;
		}
		String name = NAMES[anim];
		boolean moving = !player.isOnGround() || player.limbAnimator.getSpeed() > 0.2F;
		KeyframeAnimation animation = moving && anim != GloveAnim.RUSH ? find(name + "_move") : null;
		if (animation == null) {
			animation = find(name);
		}
		if (animation == null) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		if (anim != GloveAnim.WEAVE_LEFT && anim != GloveAnim.WEAVE_RIGHT) {
			inner.addModifier(aim(player), 0); // 주먹이 보는 방향(위아래)을 따라가게
		}
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), inner, true);
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM && part != PartKey.LEFT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -70.0F, 70.0F) * MathHelper.RADIANS_PER_DEGREE * 0.85F;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, 0.0F, 0.0F), new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}
		};
	}
}
