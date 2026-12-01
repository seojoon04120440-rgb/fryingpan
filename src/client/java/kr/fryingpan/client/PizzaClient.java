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
import kr.fryingpan.PizzaAnim;
import kr.fryingpan.PizzaAnimPayload;
import kr.fryingpan.PizzaConfig;
import kr.fryingpan.PizzaDashPayload;
import kr.fryingpan.PizzaSwingPayload;
import kr.fryingpan.PizzaTorquePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/** 피자 커터 톱날창의 클라이언트 쪽: 좌클릭 입력, 모션, 돌진 이동, 토크 표시 */
public final class PizzaClient {
	private static final Identifier ACTION = FryingPanMod.id("pizza_action");
	/** PizzaAnim 번호 순서 */
	private static final String[] NAMES = {"pizza_thrust", "pizza_slash", "pizza_dash", "pizza_throw", "pizza_catch"};
	/** PizzaAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {500, 550, 650, 750, 550};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int torque;
	private static int maxTorque = PizzaConfig.TORQUE_MAX;
	private static int dashTicks;
	private static Vec3d dashDirection = Vec3d.ZERO;

	private PizzaClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1019, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(PizzaAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(PizzaTorquePayload.ID, (payload, context) -> {
			torque = payload.torque();
			maxTorque = Math.max(1, payload.max());
		});
		ClientPlayNetworking.registerGlobalReceiver(PizzaDashPayload.ID, (payload, context) -> {
			if (payload.ticks() <= 0 && dashTicks > 0) {
				brake(context.player());
			}
			dashTicks = payload.ticks();
			dashDirection = new Vec3d(payload.x(), 0.0, payload.z());
		});
		ClientTickEvents.END_CLIENT_TICK.register(PizzaClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			torque = 0;
			dashTicks = 0;
		});
		ClientPreAttackCallback.EVENT.register(PizzaClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 찌르기·긁어베기 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.PIZZA_CUTTER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= PizzaConfig.SLASH_INTERVAL)
				&& ClientPlayNetworking.canSend(PizzaSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(PizzaSwingPayload.INSTANCE);
		}
		return true;
	}

	/** 돌진 중에는 정해진 방향으로 달린다. (자기 캐릭터의 움직임은 클라이언트가 정한다) */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		ClientPlayerEntity self = client.player;
		if (dashTicks > 0 && self != null) {
			if (!holding(self) || self.hasVehicle()) {
				dashTicks = 0;
			} else {
				Vec3d velocity = self.getVelocity();
				self.setVelocity(dashDirection.x * PizzaConfig.DASH_SPEED, Math.max(velocity.y, -0.2),
						dashDirection.z * PizzaConfig.DASH_SPEED);
				if (--dashTicks == 0) {
					brake(self);
				}
			}
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> action = layer(player);
			if (action != null && action.isActive() && !holding(player)) {
				action.setAnimation(null);
				PLAYS.remove(player.getId());
			}
		}
	}

	private static void brake(ClientPlayerEntity player) {
		Vec3d velocity = player.getVelocity();
		player.setVelocity(velocity.x * 0.25, velocity.y, velocity.z * 0.25);
	}

	/** 핫바 오른쪽, F 표시 위에 회전 토크 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.PIZZA_CUTTER)) {
			return;
		}
		int shown = Math.min(torque, maxTorque);
		int width = maxTorque * 5 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.torque", shown, maxTorque),
				x, y - 11, shown >= PizzaConfig.BLEED_TORQUE ? 0xFFFFA030 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxTorque; i++) {
			int color = i >= shown ? 0xFF404048 : i >= PizzaConfig.TURBO_TORQUE - 1 ? 0xFFFF5530
					: i >= PizzaConfig.BLEED_TORQUE - 1 ? 0xFFFFA030 : 0xFFD8DEE8;
			context.fill(x + 2 + i * 5, y + 2, x + 6 + i * 5, y + 11, color);
		}
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(ACTION);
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
				&& player.getMainHandStack().isOf(FryingPanMod.PIZZA_CUTTER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < PizzaAnim.THRUST || anim > PizzaAnim.CATCH) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !holding(player)) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player);
		ModifierLayer<IAnimation> next = animation(player, FryingPanMod.id(NAMES[anim]));
		if (layer != null && next != null) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), next, true);
		}
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> action = layer(client);
		return action != null && action.isActive();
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
		if (play != null && play.anim() == PizzaAnim.THRUST) { // 뒤로 당겼다가 가운데로 곧게 찌른다.
			float wind = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.2F, 0.4F));
			float stab = ramp(t, 0.2F, 0.4F) * (1.0F - ramp(t, 0.62F, 1.0F));
			x = 0.08F * wind - 0.34F * stab;
			y = -0.04F * wind + 0.04F * stab;
			z = 0.24F * wind - 0.55F * stab;
			pitch = 10.0F * wind - 52.0F * stab;
		} else if (play != null && play.anim() == PizzaAnim.SLASH) { // 오른쪽 위에서 왼쪽 아래로 긁는다.
			float wind = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.18F, 0.42F));
			float cut = ramp(t, 0.18F, 0.5F) * (1.0F - ramp(t, 0.7F, 1.0F));
			x = 0.18F * wind - 0.62F * cut;
			y = 0.24F * wind - 0.24F * cut;
			z = 0.06F * wind - 0.3F * cut;
			yaw = -20.0F * wind + 30.0F * cut;
			roll = -22.0F * wind + 52.0F * cut;
			pitch = 18.0F * wind - 36.0F * cut;
		} else if (play != null && play.anim() == PizzaAnim.DASH) { // 가운데에 겨누고 덜덜 떨며 달린다.
			float hold = ramp(t, 0.0F, 0.15F) * (1.0F - ramp(t, 0.75F, 1.0F));
			float shake = MathHelper.sin(t * 90.0F) * 0.012F * hold;
			x = -0.42F * hold + shake;
			y = 0.07F * hold + shake;
			z = -0.28F * hold;
			pitch = -50.0F * hold;
		} else if (play != null && play.anim() == PizzaAnim.THROW) { // 크게 젖혔다가 휘둘러 던진다.
			float wind = ramp(t, 0.0F, 0.34F) * (1.0F - ramp(t, 0.34F, 0.5F));
			float cast = ramp(t, 0.34F, 0.5F) * (1.0F - ramp(t, 0.72F, 1.0F));
			x = 0.14F * wind - 0.4F * cast;
			y = 0.3F * wind - 0.16F * cast;
			z = 0.2F * wind - 0.45F * cast;
			pitch = 42.0F * wind - 58.0F * cast;
			roll = -16.0F * wind + 20.0F * cast;
		} else if (play != null && play.anim() == PizzaAnim.CATCH) { // 날을 받으며 뒤로 밀린다.
			float hit = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.35F, 1.0F));
			x = -0.1F * hit;
			y = 0.08F * hit;
			z = 0.3F * hit;
			pitch = 22.0F * hit;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
