package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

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
import kr.fryingpan.KitchenMotion;
import kr.fryingpan.KitchenMotionPayload;
import kr.fryingpan.ModelFlag;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * 프라이팬·밀대·토치·핸드믹서·집게의 3인칭 모션.
 * 좌클릭은 휘두르기를, 누르고 있는 자세는 아이템 사용 상태를 보고 재생하고, 특수 동작만 서버가 알려 준다.
 */
public final class KitchenMotionClient {
	private static final Identifier LAYER = FryingPanMod.id("kitchen_motion");
	/** {@link KitchenMotion} 번호 순서의 동작 길이(틱) */
	private static final int[] SKILL_TICKS = {40, 14, 16, 12, 16, 9};

	private static final class State {
		boolean swinging;
		int swingTicks;
		/** 특수 동작이 끝날 때까지 휘두르기나 자세가 끼어들지 않는다. */
		int lockedUntil;
		/** 지금 반복 중인 자세. 없으면 null */
		String held;
		Item weapon;
	}

	private static final Map<Integer, State> STATES = new HashMap<>();

	private KitchenMotionClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1018, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(KitchenMotionPayload.ID, (payload, context) -> {
			if (payload.motion() >= 0 && payload.motion() < KitchenMotion.SKILLS.size()) {
				skill(payload.entityId(), KitchenMotion.SKILLS.get(payload.motion()), SKILL_TICKS[payload.motion()]);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(KitchenMotionClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> STATES.clear());
	}

	public static boolean handles(ItemStack stack) {
		return stack.isOf(FryingPanMod.FRYING_PAN) || stack.isOf(FryingPanMod.ROLLING_PIN)
				|| stack.isOf(FryingPanMod.CULINARY_TORCH) || stack.isOf(FryingPanMod.HAND_MIXER)
				|| stack.isOf(FryingPanMod.KITCHEN_TONGS);
	}

	/** 서버가 알려 준 동작. ticks 동안은 다른 모션이 끼어들지 않는다. */
	static void skill(int entityId, String name, int ticks) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) {
			return;
		}
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !handles(player.getMainHandStack())) {
			return;
		}
		State state = state(player);
		state.lockedUntil = player.age + ticks;
		state.held = null;
		state.weapon = player.getMainHandStack().getItem();
		play(player, name, false);
	}

	private static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getId(), id -> new State());
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(LAYER);
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> layer = layer(player);
			if (layer == null) {
				continue;
			}
			ItemStack stack = player.getMainHandStack();
			if (!player.isAlive() || player.isSpectator() || player.isSleeping() || !handles(stack)) {
				if (layer.isActive()) {
					layer.setAnimation(null);
				}
				STATES.remove(player.getId());
				continue;
			}
			State state = state(player);
			if (state.weapon != stack.getItem()) { // 바꿔 들었으면 이전 무기의 동작은 버린다.
				layer.setAnimation(null);
				state.weapon = stack.getItem();
				state.held = null;
				state.lockedUntil = 0;
			}
			boolean swung = player.handSwinging && player.preferredHand == Hand.MAIN_HAND
					&& (!state.swinging || player.handSwingTicks < state.swingTicks);
			state.swinging = player.handSwinging;
			state.swingTicks = player.handSwingTicks;
			if (player.age < state.lockedUntil) {
				continue;
			}
			boolean using = player.isUsingItem() && player.getActiveHand() == Hand.MAIN_HAND;
			String pose = using ? useName(stack) : null;
			boolean oneShot = state.held == null && layer.isActive();
			if (pose == null && !oneShot && ModelFlag.isSet(stack)) {
				// 터보로 도는 믹서, 다물고 있는 집게
				pose = stack.isOf(FryingPanMod.HAND_MIXER) ? "mixer_vortex"
						: stack.isOf(FryingPanMod.KITCHEN_TONGS) ? "tongs_hold" : null;
			}
			String swing = swung ? swingName(stack) : null;
			if (swing != null && !using) {
				state.held = null;
				play(player, swing, false);
			} else if (pose != null) {
				if (!pose.equals(state.held) || !layer.isActive()) {
					state.held = pose;
					play(player, pose, true);
				}
			} else if (state.held != null) {
				state.held = null;
				layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE), null, true);
			}
		}
	}

	private static String useName(ItemStack stack) {
		if (stack.isOf(FryingPanMod.FRYING_PAN)) {
			return "pan_guard";
		}
		if (stack.isOf(FryingPanMod.CULINARY_TORCH)) {
			return "torch_flame";
		}
		return stack.isOf(FryingPanMod.HAND_MIXER) ? "mixer_vortex" : null;
	}

	private static String swingName(ItemStack stack) {
		if (stack.isOf(FryingPanMod.FRYING_PAN)) {
			return "pan_slam";
		}
		if (stack.isOf(FryingPanMod.ROLLING_PIN)) {
			return "pin_roll";
		}
		if (stack.isOf(FryingPanMod.CULINARY_TORCH)) {
			return "torch_poke";
		}
		return stack.isOf(FryingPanMod.HAND_MIXER) ? "mixer_whisk" : "tongs_jab";
	}

	private static void play(AbstractClientPlayerEntity player, String name, boolean follow) {
		ModifierLayer<IAnimation> layer = layer(player);
		if (layer == null || !(PlayerAnimationRegistry.getAnimation(FryingPanMod.id(name))
				instanceof KeyframeAnimation animation)) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		// 분사·흡입·붙잡기 자세와 좌클릭은 두 팔이 보는 위아래 방향을 따라간다.
		if (follow || name.endsWith("_poke") || name.endsWith("_whisk") || name.endsWith("_jab")) {
			inner.addModifier(aim(player), 0);
		}
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), inner, true);
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM && part != PartKey.LEFT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * MathHelper.RADIANS_PER_DEGREE * 0.8F;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, 0.0F, 0.0F),
					new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}
		};
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> layer = layer(client);
		return layer != null && layer.isActive();
	}
}
