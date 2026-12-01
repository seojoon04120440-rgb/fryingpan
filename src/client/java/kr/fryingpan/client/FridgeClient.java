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
import kr.fryingpan.FridgeAnim;
import kr.fryingpan.FridgeAnimPayload;
import kr.fryingpan.FridgeConfig;
import kr.fryingpan.FridgeSwingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 냉장고의 클라이언트 쪽: 좌클릭 입력, 모션 */
public final class FridgeClient {
	private static final Identifier IDLE = FryingPanMod.id("fridge_idle");
	private static final Identifier ACTION = FryingPanMod.id("fridge_action");
	/** FridgeAnim 번호 순서 */
	private static final String[] NAMES = {"fridge_swing", "fridge_breath", "fridge_snap"};
	/** FridgeAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {800, 900, 1700};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;

	private FridgeClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1029, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1030, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(FridgeAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(FridgeClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
		});
		ClientPreAttackCallback.EVENT.register(FridgeClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 문짝 강타 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.REFRIGERATOR) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= FridgeConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(FridgeSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(FridgeSwingPayload.INSTANCE);
		}
		return true;
	}

	/** 매 틱: 들고 있는 동안의 자세 */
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
			if (!holding(player)) {
				if (idle.isActive() || action.isActive()) {
					idle.setAnimation(null);
					action.setAnimation(null);
					PLAYS.remove(player.getId());
				}
				continue;
			}
			if (!idle.isActive()) {
				idle.setAnimation(animation(player, IDLE));
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
	}

	/** 팔이 보는 방향을 따라가는 모션. 없으면 null */
	private static ModifierLayer<IAnimation> animation(AbstractClientPlayerEntity player, Identifier id) {
		if (!(PlayerAnimationRegistry.getAnimation(id) instanceof KeyframeAnimation animation)) {
			return null;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		inner.addModifier(aim(player), 0);
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		return inner;
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM && part != PartKey.LEFT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * MathHelper.RADIANS_PER_DEGREE;
			float yaw = MathHelper.clamp(MathHelper.wrapDegrees(player.headYaw - player.bodyYaw), -60.0F, 60.0F)
					* MathHelper.RADIANS_PER_DEGREE;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, yaw, 0.0F), new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}

			@Override
			protected float getFadeOut(float delta) {
				return 1.0F;
			}
		};
	}

	private static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getOffHandStack().isEmpty() // 두 손으로 든다.
				&& player.getMainHandStack().isOf(FryingPanMod.REFRIGERATOR);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < FridgeAnim.SWING || anim > FridgeAnim.SNAP) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !holding(player)) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player, ACTION);
		ModifierLayer<IAnimation> next = animation(player, FryingPanMod.id(NAMES[anim]));
		if (layer != null && next != null) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), next, true);
		}
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> idle = layer(client, IDLE);
		return idle != null && idle.isActive();
	}

	private static Play get(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}

	/** 지금 1인칭 전용 자세를 그려야 하는지 */
	public static boolean isActive(AbstractClientPlayerEntity player) {
		return get(player.getId()) != null;
	}

	/** from 에서 to 사이를 0 → 1 로 부드럽게 */
	private static float ramp(float t, float from, float to) {
		float s = MathHelper.clamp((t - from) / (to - from), 0.0F, 1.0F);
		return s * s * (3.0F - 2.0F * s);
	}

	public static void applyFirstPerson(AbstractClientPlayerEntity player, float tickDelta, int side,
			MatrixStack matrices) {
		float x = 0.0F;
		float y = 0.0F;
		float z = 0.0F;
		float pitch = 0.0F;
		float yaw = 0.0F;
		float roll = 0.0F;
		Play play = get(player.getId());
		float t = play == null ? 0.0F : MathHelper.clamp(play.progress(), 0.0F, 1.0F);
		if (play != null && play.anim() == FridgeAnim.SWING) { // 오른쪽으로 감았다가 문짝으로 후려친다.
			float wind = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.18F, 0.34F));
			float smash = ramp(t, 0.18F, 0.34F) * (1.0F - ramp(t, 0.58F, 1.0F));
			x = 0.14F * wind - 0.55F * smash;
			y = 0.06F * wind - 0.02F * smash;
			z = 0.1F * wind - 0.3F * smash;
			yaw = -34.0F * wind + 40.0F * smash;
			roll = -14.0F * wind + 18.0F * smash;
		} else if (play != null && play.anim() == FridgeAnim.BREATH) { // 문을 앞으로 돌려 겨누고 떨린다.
			float hold = ramp(t, 0.0F, 0.12F) * (1.0F - ramp(t, 0.82F, 1.0F));
			float shake = MathHelper.sin(t * 70.0F) * 0.012F * hold;
			x = -0.26F * hold + shake;
			y = 0.08F * hold + shake * 0.6F;
			z = -0.1F * hold;
			yaw = -22.0F * hold;
		} else if (play != null && play.anim() == FridgeAnim.SNAP) { // 치켜들었다가 앞으로 내밀며 연다.
			float raise = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.23F, 0.3F));
			float thrust = ramp(t, 0.23F, 0.3F) * (1.0F - ramp(t, 0.82F, 1.0F));
			float shake = MathHelper.sin(t * 150.0F) * 0.016F * thrust;
			x = -0.2F * raise - 0.42F * thrust + shake;
			y = 0.3F * raise + 0.1F * thrust + shake;
			z = 0.05F * raise - 0.2F * thrust;
			pitch = 24.0F * raise - 6.0F * thrust;
			yaw = -34.0F * thrust;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
