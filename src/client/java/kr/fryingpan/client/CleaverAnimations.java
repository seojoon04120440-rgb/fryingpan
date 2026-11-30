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
import kr.fryingpan.CleaverAnim;
import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * 3인칭 전신 모션 (playerAnimator).
 * 아래 층은 발도 차징 자세, 위 층은 베기·일섬·난무 모션을 재생한다.
 */
public final class CleaverAnimations {
	private static final Identifier STANCE = FryingPanMod.id("cleaver_stance");
	private static final Identifier ACTION = FryingPanMod.id("cleaver_action");
	/** CleaverAnim 번호 순서 */
	private static final String[] NAMES = {"cleaver_slash", "cleaver_rise", "cleaver_chop", "cleaver_dash",
			"cleaver_storm"};

	private static final Map<PlayerEntity, Boolean> CHARGING = new WeakHashMap<>();

	private CleaverAnimations() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(STANCE, 901, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1001, player -> new ModifierLayer<>());
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
	}

	private static KeyframeAnimation find(String name) {
		return PlayerAnimationRegistry.getAnimation(FryingPanMod.id(name)) instanceof KeyframeAnimation animation
				? animation : null;
	}

	/** 중식도 모션이 몸을 움직이고 있는지 */
	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> stance = layer(client, STANCE);
		ModifierLayer<IAnimation> action = layer(client, ACTION);
		return (stance != null && stance.isActive()) || (action != null && action.isActive());
	}

	/** 매 틱: 우클릭을 누르는 동안 발도 자세를 잡는다. */
	static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			boolean wanted = player.isAlive() && player.isUsingItem()
					&& player.getActiveItem().isOf(FryingPanMod.CHINESE_CLEAVER);
			if (wanted == CHARGING.getOrDefault(player, false)) {
				continue;
			}
			ModifierLayer<IAnimation> layer = layer(player, STANCE);
			if (layer == null) {
				continue;
			}
			KeyframeAnimation animation = wanted ? find("cleaver_charge") : null;
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(5, Ease.INOUTSINE),
					animation == null ? null : new KeyframeAnimationPlayer(animation), true);
			CHARGING.put(player, wanted);
		}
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
		String name = NAMES[anim];
		boolean moving = !player.isOnGround() || player.limbAnimator.getSpeed() > 0.2F;
		KeyframeAnimation animation = moving && anim != CleaverAnim.STORM ? find(name + "_move") : null;
		if (animation == null) {
			animation = find(name);
		}
		if (animation == null) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		inner.addModifier(aim(player), 0); // 칼이 보는 방향(위아래)을 따라가게
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), inner, true);
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * MathHelper.RADIANS_PER_DEGREE * 0.7F;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, 0.0F, 0.0F), new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}
		};
	}
}
