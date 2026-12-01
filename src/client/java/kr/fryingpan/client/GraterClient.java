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
import kr.fryingpan.GraterAnim;
import kr.fryingpan.GraterAnimPayload;
import kr.fryingpan.GraterSkills;
import kr.fryingpan.GraterSwingPayload;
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

/** 치즈 그레이터의 클라이언트 쪽: 좌클릭 입력, 방패 자세와 타격·돌진·눈보라 모션, 1인칭 움직임 */
public final class GraterClient {
	private static final Identifier GUARD = FryingPanMod.id("grater_guard");
	private static final Identifier ACTION = FryingPanMod.id("grater_action");
	/** GraterAnim 번호 순서 */
	private static final String[] NAMES = {"grater_swing", "grater_block", "grater_bash", "grater_blizzard"};
	/** GraterAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {560, 300, 600, 5500};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;

	private GraterClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(GUARD, 1015, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1016, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(GraterAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(GraterClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
		});
		ClientPreAttackCallback.EVENT.register(GraterClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 후려치기, 방패 자세에서 새로 누르면 실드 배시 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.CHEESE_GRATER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		boolean send = player.isUsingItem() ? clickCount > 0
				: player.age < lastSwing || player.age - lastSwing >= GraterSkills.swingInterval(stack);
		if (send && ClientPlayNetworking.canSend(GraterSwingPayload.ID)) {
			if (!player.isUsingItem()) {
				lastSwing = player.age;
			}
			ClientPlayNetworking.send(GraterSwingPayload.INSTANCE);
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
				&& player.getMainHandStack().isOf(FryingPanMod.CHEESE_GRATER);
	}

	private static boolean guarding(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.CHEESE_GRATER);
	}

	/** 매 틱: 우클릭을 누르는 동안 강판을 세운 자세 */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> guard = layer(player, GUARD);
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (guard == null || action == null) {
				continue;
			}
			if (!holding(player)) {
				if (guard.isActive() || action.isActive()) {
					guard.setAnimation(null);
					action.setAnimation(null);
					PLAYS.remove(player.getId());
				}
				continue;
			}
			boolean up = guarding(player);
			if (up != guard.isActive()) {
				if (up) {
					guard.setAnimation(animation(player, GUARD));
				} else {
					guard.setAnimation(null);
				}
			}
		}
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < GraterAnim.SWING || anim > GraterAnim.BLIZZARD) {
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
		ModifierLayer<IAnimation> guard = layer(client, GUARD);
		ModifierLayer<IAnimation> action = layer(client, ACTION);
		return guard != null && guard.isActive() || action != null && action.isActive();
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
		return guarding(player) || get(player.getId()) != null;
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
		if (guarding(player)) { // 묵직하게 들어 올려 몸 앞에 세운다. 살짝 넘쳤다가 자리를 잡는다.
			float time = player.getItemUseTime() + tickDelta;
			float s = MathHelper.clamp(time / 5.0F, 0.0F, 1.0F);
			float raise = 1.0F + 2.2F * (s - 1.0F) * (s - 1.0F) * (s - 1.0F) + 1.2F * (s - 1.0F) * (s - 1.0F);
			x = -0.34F * raise;
			y = 0.16F * raise;
			z = -0.06F * raise;
			yaw = 22.0F * raise;
			pitch = 4.0F * raise;
			if (play != null && play.anim() == GraterAnim.BLOCK) { // 막은 충격
				float jolt = 1.0F - t;
				z += 0.16F * jolt;
				y += MathHelper.sin(t * 40.0F) * 0.02F * jolt;
				roll = MathHelper.sin(t * 33.0F) * 7.0F * jolt;
			}
		} else if (play != null && play.anim() == GraterAnim.SWING) {
			// 치켜들었다가 → 모서리로 내리찍고 → 옆으로 긁어낸다.
			float lift = ramp(t, 0.0F, 0.20F) * (1.0F - ramp(t, 0.20F, 0.32F));
			float chop = ramp(t, 0.20F, 0.32F) * (1.0F - ramp(t, 0.68F, 1.0F));
			float scrape = ramp(t, 0.32F, 0.62F) * (1.0F - ramp(t, 0.68F, 1.0F));
			x = -0.05F * lift - 0.22F * chop - 0.42F * scrape;
			y = 0.30F * lift - 0.12F * chop;
			z = 0.05F * lift - 0.20F * chop;
			pitch = 38.0F * lift - 46.0F * chop;
			yaw = 34.0F * scrape;
			roll = 18.0F * scrape;
		} else if (play != null && play.anim() == GraterAnim.BASH) { // 앞세워 들이받기
			float thrust = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.55F, 1.0F));
			x = -0.36F * thrust;
			y = 0.14F * thrust;
			z = -0.45F * thrust;
			yaw = 20.0F * thrust;
			pitch = -12.0F * thrust;
		} else if (play != null && play.anim() == GraterAnim.BLIZZARD) { // 빠르게 위아래로 갈기
			float hold = ramp(t, 0.0F, 0.08F) * (1.0F - ramp(t, 0.93F, 1.0F));
			float time = t * DURATION[GraterAnim.BLIZZARD] / 50.0F;
			float grind = t > 0.09F ? MathHelper.sin(time * 2.4F) : 0.0F;
			x = -0.30F * hold;
			y = (-0.02F + 0.13F * grind) * hold;
			z = -0.10F * hold;
			yaw = 26.0F * hold;
			pitch = (-8.0F + 10.0F * grind) * hold;
		} else if (play != null) { // 방패를 내린 직후의 충격
			z = 0.10F * (1.0F - t);
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
