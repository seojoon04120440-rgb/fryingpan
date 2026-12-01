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
import kr.fryingpan.WheelAnim;
import kr.fryingpan.WheelAnimPayload;
import kr.fryingpan.WheelConfig;
import kr.fryingpan.WheelSkills;
import kr.fryingpan.WheelDashPayload;
import kr.fryingpan.WheelSwingPayload;
import kr.fryingpan.WheelStatePayload;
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

/** 피자 커터 휠의 클라이언트 쪽: 좌클릭 입력, 모션, 대시 이동, 휠 가속 표시 */
public final class WheelClient {
	private static final Identifier IDLE = FryingPanMod.id("wheel_idle");
	private static final Identifier ACTION = FryingPanMod.id("wheel_action");
	/** WheelAnim 번호 순서 */
	private static final String[] NAMES = {"wheel_slash_right", "wheel_slash_left", "wheel_dash", "wheel_shred"};
	/** WheelAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {360, 360, 450, 1950};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int stacks;
	private static int maxStacks = WheelConfig.MAX_STACKS;
	private static int dashTicks;
	private static Vec3d dashDirection = Vec3d.ZERO;

	private WheelClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1025, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1026, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(WheelAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(WheelStatePayload.ID, (payload, context) -> {
			stacks = payload.stacks();
			maxStacks = Math.max(1, payload.max());
		});
		ClientPlayNetworking.registerGlobalReceiver(WheelDashPayload.ID, (payload, context) -> {
			if (payload.ticks() <= 0 && dashTicks > 0) {
				brake(context.player());
			}
			dashTicks = payload.ticks();
			dashDirection = new Vec3d(payload.x(), 0.0, payload.z());
		});
		ClientTickEvents.END_CLIENT_TICK.register(WheelClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			stacks = 0;
			dashTicks = 0;
		});
		ClientPreAttackCallback.EVENT.register(WheelClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 퀵 휠 슬래시. 가속할수록 빨라진다. */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.PIZZA_WHEEL) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= WheelSkills.interval(stacks))
				&& ClientPlayNetworking.canSend(WheelSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(WheelSwingPayload.INSTANCE);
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
				self.setVelocity(dashDirection.x * WheelConfig.DASH_SPEED, Math.max(velocity.y, -0.2),
						dashDirection.z * WheelConfig.DASH_SPEED);
				if (--dashTicks == 0) {
					brake(self);
				}
			}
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

	private static void brake(ClientPlayerEntity player) {
		Vec3d velocity = player.getVelocity();
		player.setVelocity(velocity.x * 0.25, velocity.y, velocity.z * 0.25);
	}

	/** 핫바 오른쪽, F 표시 위에 휠 가속 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.PIZZA_WHEEL)) {
			return;
		}
		int shown = Math.min(stacks, maxStacks);
		int width = maxStacks * 7 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		boolean hot = shown >= WheelConfig.HOT_STACKS;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.wheel", shown, maxStacks),
				x, y - 11, hot ? 0xFFFF7040 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxStacks; i++) {
			int color = i >= shown ? 0xFF404048 : i >= WheelConfig.HOT_STACKS - 1 ? 0xFFFF5530 : 0xFFD8DEE8;
			context.fill(x + 2 + i * 7, y + 2, x + 8 + i * 7, y + 11, color);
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
				&& player.getMainHandStack().isOf(FryingPanMod.PIZZA_WHEEL);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < WheelAnim.SLASH_RIGHT || anim > WheelAnim.SHRED) {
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
		if (play != null && (play.anim() == WheelAnim.SLASH_RIGHT || play.anim() == WheelAnim.SLASH_LEFT)) {
			// 휠을 눌러 대고 가로로 짧게 긁는다. (좌우 번갈아)
			float from = play.anim() == WheelAnim.SLASH_RIGHT ? 1.0F : -1.0F;
			float wind = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.18F, 0.4F));
			float cut = ramp(t, 0.18F, 0.55F) * (1.0F - ramp(t, 0.65F, 1.0F));
			float side0 = from > 0.0F ? 0.14F : -0.55F;
			float side1 = from > 0.0F ? -0.55F : 0.06F;
			x = side0 * wind + side1 * cut;
			y = 0.1F * wind - 0.05F * cut;
			z = 0.02F * wind - 0.34F * cut;
			yaw = from * (-26.0F * wind + 30.0F * cut);
			roll = from * (-30.0F * wind + 34.0F * cut);
			pitch = -8.0F * wind - 28.0F * cut;
		} else if (play != null && play.anim() == WheelAnim.DASH) { // 휠을 가운데 앞으로 내밀고 파고든다.
			float hold = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.7F, 1.0F));
			float shake = MathHelper.sin(t * 80.0F) * 0.012F * hold;
			x = -0.46F * hold + shake;
			y = 0.1F * hold + shake;
			z = -0.42F * hold;
			pitch = -40.0F * hold;
		} else if (play != null && play.anim() == WheelAnim.SHRED) { // 좌우로 난도질하다 마지막에 크게 벤다.
			float spin = ramp(t, 0.0F, 0.06F) * (1.0F - ramp(t, 0.72F, 0.78F));
			float wind = ramp(t, 0.72F, 0.8F) * (1.0F - ramp(t, 0.82F, 0.88F));
			float cut = ramp(t, 0.82F, 0.9F) * (1.0F - ramp(t, 0.93F, 1.0F));
			float sweep = MathHelper.sin(t * 62.0F);
			float bob = MathHelper.cos(t * 124.0F);
			x = (-0.3F + 0.26F * sweep) * spin + 0.18F * wind - 0.62F * cut;
			y = (0.06F + 0.07F * bob) * spin + 0.26F * wind - 0.22F * cut;
			z = -0.34F * spin + 0.1F * wind - 0.42F * cut;
			yaw = 26.0F * sweep * spin - 24.0F * wind + 34.0F * cut;
			roll = 36.0F * sweep * spin - 26.0F * wind + 54.0F * cut;
			pitch = -26.0F * spin + 22.0F * wind - 40.0F * cut;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
