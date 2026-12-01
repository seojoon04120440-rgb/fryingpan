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
import kr.fryingpan.ToastAnim;
import kr.fryingpan.ToastAnimPayload;
import kr.fryingpan.ToastConfig;
import kr.fryingpan.ToastShotPayload;
import kr.fryingpan.ToastSkills;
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

/** 토스터기 유탄발사기의 클라이언트 쪽: 발사 입력, 겨누는 자세와 반동, 1인칭 움직임 */
public final class ToasterClient {
	private static final Identifier AIM = FryingPanMod.id("toaster_aim");
	private static final Identifier CHARGE = FryingPanMod.id("toaster_charge");
	private static final Identifier ACTION = FryingPanMod.id("toaster_action");
	/** ToastAnim 번호 순서 */
	private static final String[] NAMES = {"toaster_shot", "toaster_burst", "toaster_rain"};
	/** ToastAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {430, 700, 1700};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastShot = -1000;

	private ToasterClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(AIM, 908, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(CHARGE, 1009, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1010, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(ToastAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(ToasterClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastShot = -1000;
		});
		ClientPreAttackCallback.EVENT.register(ToasterClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 토스트 발사 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.TOASTER_LAUNCHER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if (!player.isUsingItem()
				&& (player.age < lastShot || player.age - lastShot >= ToastSkills.shotInterval(stack))
				&& ClientPlayNetworking.canSend(ToastShotPayload.ID)) {
			lastShot = player.age;
			ClientPlayNetworking.send(ToastShotPayload.INSTANCE);
		}
		return true;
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
			float pitch = MathHelper.clamp(player.getPitch(), -70.0F, 70.0F) * MathHelper.RADIANS_PER_DEGREE;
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

	/** 두 손으로 받쳐 들 수 있는지 (왼손에 다른 아이템이 있으면 자세를 잡지 않는다) */
	private static boolean aiming(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getMainHandStack().isOf(FryingPanMod.TOASTER_LAUNCHER) && player.getOffHandStack().isEmpty();
	}

	/** 매 틱: 들고 있는 동안 겨누는 자세, 우클릭을 누르는 동안 레버를 누르는 자세 */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> base = layer(player, AIM);
			ModifierLayer<IAnimation> charge = layer(player, CHARGE);
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (base == null || charge == null || action == null) {
				continue;
			}
			if (!aiming(player)) {
				if (base.isActive() || charge.isActive() || action.isActive()) {
					base.setAnimation(null);
					charge.setAnimation(null);
					action.setAnimation(null);
				}
				continue;
			}
			if (!base.isActive()) {
				base.setAnimation(animation(player, AIM));
			}
			boolean charging = charging(player);
			if (charging != charge.isActive()) {
				if (charging) {
					charge.setAnimation(animation(player, CHARGE));
				} else {
					charge.setAnimation(null);
				}
			}
		}
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < ToastAnim.SHOT || anim > ToastAnim.RAIN) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !aiming(player)) {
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
		ModifierLayer<IAnimation> layer = layer(client, AIM);
		return layer != null && layer.isActive();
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
		return charging(player) || get(player.getId()) != null;
	}

	private static boolean charging(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.TOASTER_LAUNCHER);
	}

	public static void applyFirstPerson(AbstractClientPlayerEntity player, float tickDelta, int side,
			MatrixStack matrices) {
		float x = 0.0F;
		float y = 0.0F;
		float z = 0.0F;
		float pitch = 0.0F;
		float roll = 0.0F;
		Play play = get(player.getId());
		float t = play == null ? 0.0F : MathHelper.clamp(play.progress(), 0.0F, 1.0F);
		if (charging(player)) { // 레버를 누르며 몸 쪽으로 당기고, 다 모으면 떨림
			float time = player.getItemUseTime() + tickDelta;
			float pull = MathHelper.clamp(time / ToastConfig.CHARGE_TICKS, 0.0F, 1.0F);
			x = -0.14F * pull;
			y = -0.07F * pull;
			z = 0.10F * pull;
			pitch = -7.0F * pull;
			roll = 7.0F * pull;
			if (time >= ToastConfig.CHARGE_TICKS) {
				x += MathHelper.sin(time * 3.1F) * 0.008F;
				y += MathHelper.cos(time * 3.9F) * 0.007F;
			}
		} else if (play != null && play.anim() == ToastAnim.RAIN) {
			// 하늘을 향해 치켜들고 12번 들썩인다.
			float up = Math.min(1.0F, t / 0.18F) * Math.min(1.0F, (1.0F - t) / 0.25F);
			float beat = t > 0.18F && t < 0.58F ? Math.abs(MathHelper.sin((t - 0.18F) / 0.40F * 12.0F * MathHelper.PI)) : 0.0F;
			x = -0.28F * up;
			y = 0.14F * up - 0.07F * beat;
			z = 0.05F * up + 0.09F * beat;
			pitch = 30.0F * up + 9.0F * beat;
		} else if (play != null) { // 반동
			float power = play.anim() == ToastAnim.BURST ? 2.1F : 1.0F;
			float kick = t < 0.18F ? t / 0.18F : (1.0F - t) * (1.0F - t) / 0.6724F;
			y = 0.05F * power * kick;
			z = 0.14F * power * kick;
			pitch = 15.0F * power * kick;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
