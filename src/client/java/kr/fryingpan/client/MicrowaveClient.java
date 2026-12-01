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
import kr.fryingpan.MicrowaveAnim;
import kr.fryingpan.MicrowaveAnimPayload;
import kr.fryingpan.MicrowaveShotPayload;
import kr.fryingpan.MicrowaveSkills;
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

/** 전자레인지 캐논의 클라이언트 쪽: 발사 입력, 겨누는 자세, 빔을 버티는 자세와 은박지 모션, 1인칭 움직임 */
public final class MicrowaveClient {
	private static final Identifier AIM = FryingPanMod.id("microwave_aim");
	private static final Identifier BEAM = FryingPanMod.id("microwave_beam");
	private static final Identifier ACTION = FryingPanMod.id("microwave_action");
	/** MicrowaveAnim 번호 순서 */
	private static final String[] NAMES = {"microwave_shot", "microwave_foil"};
	/** MicrowaveAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {380, 1900};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastShot = -1000;

	private MicrowaveClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(AIM, 910, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(BEAM, 1013, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1014, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(MicrowaveAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(MicrowaveClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastShot = -1000;
		});
		ClientPreAttackCallback.EVENT.register(MicrowaveClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 펄스 샷 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.MICROWAVE_CANNON) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if (!player.isUsingItem()
				&& (player.age < lastShot || player.age - lastShot >= MicrowaveSkills.pulseInterval(stack))
				&& ClientPlayNetworking.canSend(MicrowaveShotPayload.ID)) {
			lastShot = player.age;
			ClientPlayNetworking.send(MicrowaveShotPayload.INSTANCE);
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
				&& player.getMainHandStack().isOf(FryingPanMod.MICROWAVE_CANNON) && player.getOffHandStack().isEmpty();
	}

	/** 매 틱: 들고 있는 동안 겨누는 자세, 빔을 쏘는 동안 버티는 자세 */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> base = layer(player, AIM);
			ModifierLayer<IAnimation> beam = layer(player, BEAM);
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (base == null || beam == null || action == null) {
				continue;
			}
			if (!aiming(player)) {
				if (base.isActive() || beam.isActive() || action.isActive()) {
					base.setAnimation(null);
					beam.setAnimation(null);
					action.setAnimation(null);
				}
				continue;
			}
			if (!base.isActive()) {
				base.setAnimation(animation(player, AIM));
			}
			boolean beaming = beaming(player);
			if (beaming != beam.isActive()) {
				if (beaming) {
					beam.setAnimation(animation(player, BEAM));
				} else {
					beam.setAnimation(null);
				}
			}
		}
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < MicrowaveAnim.PULSE || anim > MicrowaveAnim.FOIL) {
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
		return beaming(player) || get(player.getId()) != null;
	}

	private static boolean beaming(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.MICROWAVE_CANNON);
	}

	private static float ramp(float t, float from, float to) {
		float f = MathHelper.clamp((t - from) / (to - from), 0.0F, 1.0F);
		return f * f * (3.0F - 2.0F * f);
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
		if (beaming(player)) { // 몸 앞으로 당겨 받치고 부들부들
			float time = player.getItemUseTime() + tickDelta;
			float raise = MathHelper.clamp(time / 3.0F, 0.0F, 1.0F);
			x = -0.14F * raise + MathHelper.sin(time * 4.7F) * 0.007F;
			y = 0.07F * raise + MathHelper.cos(time * 5.9F) * 0.006F;
			z = 0.05F * raise + MathHelper.sin(time * 7.3F) * 0.006F;
			pitch = 3.0F * raise;
		} else if (play != null && play.anim() == MicrowaveAnim.FOIL) {
			// 포구를 이쪽으로 돌려 은박지를 넣고 → 다시 겨눈 채 부풀어 떨다가 → 반동
			float open = ramp(t, 0.0F, 0.14F) * (1.0F - ramp(t, 0.36F, 0.47F));
			float brace = ramp(t, 0.40F, 0.50F) * (1.0F - ramp(t, 0.86F, 1.0F));
			float rumble = t > 0.40F && t < 0.79F ? (t - 0.40F) / 0.39F : 0.0F;
			float kick = ramp(t, 0.77F, 0.81F) * (1.0F - ramp(t, 0.81F, 0.97F));
			x = -0.34F * open - 0.18F * brace + MathHelper.sin(t * 410.0F) * 0.016F * rumble;
			y = 0.12F * open + 0.07F * brace + 0.08F * kick + MathHelper.cos(t * 530.0F) * 0.013F * rumble;
			z = -0.18F * open + 0.34F * kick;
			yaw = 105.0F * open;
			pitch = 10.0F * open + 26.0F * kick;
			roll = -8.0F * open;
		} else if (play != null) { // 펄스 반동
			float kick = t < 0.18F ? t / 0.18F : (1.0F - t) * (1.0F - t) / 0.6724F;
			y = 0.035F * kick;
			z = 0.11F * kick;
			pitch = 9.0F * kick;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
