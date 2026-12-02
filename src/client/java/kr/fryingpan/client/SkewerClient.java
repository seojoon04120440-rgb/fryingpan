package kr.fryingpan.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
import kr.fryingpan.motion.Keyframes;
import kr.fryingpan.SkewerAnim;
import kr.fryingpan.SkewerAnimPayload;
import kr.fryingpan.SkewerConfig;
import kr.fryingpan.SkewerSwingPayload;
import kr.fryingpan.SkewerStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** 대형 바비큐 꼬챙이의 클라이언트 쪽: 좌클릭 입력, 모션, 그릴 열기 표시 */
public final class SkewerClient {
	private static final Identifier IDLE = FryingPanMod.id("skewer_idle");
	private static final Identifier ACTION = FryingPanMod.id("skewer_action");
	/** SkewerAnim 번호 순서 */
	private static final String[] NAMES = {"skewer_thrust_a", "skewer_thrust_b", "skewer_lunge", "skewer_inferno", "skewer_blast"};
	/** SkewerAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {500, 500, 700, 1600, 800};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.25F, 0.1F, -0.1F, 0.14F, 22, -8, -4}, {0.4F, -0.04F, 0.02F, -0.62F, -70, 6, 0}, {0.58F, -0.04F, 0.02F, -0.6F, -68, 6, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.25F, -0.1F, -0.1F, 0.14F, 22, 8, 4}, {0.4F, 0.04F, 0.02F, -0.62F, -70, -6, 0}, {0.58F, 0.04F, 0.02F, -0.6F, -68, -6, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.2F, 0.06F, -0.04F, 0.18F, 28, 0, 0}, {0.4F, -0.02F, 0.04F, -0.7F, -78, 0, 0}, {0.7F, -0.02F, 0.04F, -0.66F, -74, 0, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.06F, 0.1F, -0.06F, 0.1F, 24, -10, -6}, {0.14F, -0.04F, 0.02F, -0.66F, -74, 8, 0}, {0.2F, -0.05F, 0.03F, -0.62F, -66, 10, 6}, {0.27F, 0.05F, -0.03F, -0.54F, -74, -10, -6}, {0.34F, -0.05F, 0.03F, -0.62F, -66, 10, 6}, {0.41F, 0.05F, -0.03F, -0.54F, -74, -10, -6}, {0.48F, -0.05F, 0.03F, -0.62F, -66, 10, 6}, {0.55F, 0.05F, -0.03F, -0.54F, -74, -10, -6}, {0.62F, -0.05F, 0.03F, -0.62F, -66, 10, 6}, {0.69F, 0.05F, -0.03F, -0.54F, -74, -10, -6}, {0.86F, 0.0F, 0.0F, -0.3F, -30, 0, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.3F, 0.06F, 0.3F, -0.12F, 40, 0, 0}, {0.5F, 0.0F, 0.34F, -0.14F, 44, 0, 0}, {0.66F, -0.12F, -0.04F, -0.6F, -76, 0, 0}, {0.84F, -0.12F, -0.04F, -0.56F, -72, 0, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int heat;
	private static int maxHeat = SkewerConfig.MAX_HEAT;

	private SkewerClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1039, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1040, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(SkewerAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(SkewerStatePayload.ID, (payload, context) -> {
			heat = payload.heat();
			maxHeat = Math.max(1, payload.max());
		});
		ClientTickEvents.END_CLIENT_TICK.register(SkewerClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			heat = 0;
		});
		ClientPreAttackCallback.EVENT.register(SkewerClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 건져 올리기 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.ROTISSERIE_SKEWER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= SkewerConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(SkewerSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(SkewerSwingPayload.INSTANCE);
		}
		return true;
	}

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

	/** 핫바 오른쪽, F 표시 위에 그릴 열기 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.ROTISSERIE_SKEWER)) {
			return;
		}
		int shown = Math.min(heat, maxHeat);
		int width = maxHeat * 7 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		boolean hot = shown >= SkewerConfig.IGNITE_HEAT;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.skewer", shown, maxHeat),
				x, y - 11, hot ? 0xFFFF7040 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxHeat; i++) {
			int color = i >= shown ? 0xFF404048 : i >= SkewerConfig.IGNITE_HEAT - 1 ? 0xFFFF5530 : 0xFFE8B070;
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
				&& player.getMainHandStack().isOf(FryingPanMod.ROTISSERIE_SKEWER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < SkewerAnim.THRUST_A || anim > SkewerAnim.BLAST) {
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

	/** 지금 1인칭 동작. 평소 자세면 null */
	static Object motionKey(AbstractClientPlayerEntity player) {
		Play play = get(player.getId());
		if (play != null) {
			return play;
		}
		return null;
	}

	static float[] firstPerson(AbstractClientPlayerEntity player, float tickDelta) {
		float[] pose = REST.clone();
		Play play = get(player.getId());
		if (play != null) {
			float t = MathHelper.clamp(play.progress(), 0.0F, 1.0F);
			Keyframes.sample(KEYS[play.anim()], t, pose);
		}
		return pose;
	}
}
