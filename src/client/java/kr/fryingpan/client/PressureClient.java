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
import kr.fryingpan.PressureAnim;
import kr.fryingpan.PressureAnimPayload;
import kr.fryingpan.PressureConfig;
import kr.fryingpan.PressureSwingPayload;
import kr.fryingpan.PressureStatePayload;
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

/** 업소용 압력솥의 클라이언트 쪽: 좌클릭 입력, 모션, 압력 게이지 표시 */
public final class PressureClient {
	private static final Identifier IDLE = FryingPanMod.id("pressure_idle");
	private static final Identifier ACTION = FryingPanMod.id("pressure_action");
	private static final Identifier GRIND_ANIMATION = FryingPanMod.id("pressure_charge");
	/** PressureAnim 번호 순서 */
	private static final String[] NAMES = {"pressure_bash_side", "pressure_bash_over", "pressure_release", "pressure_overdrive"};
	/** PressureAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {550, 550, 600, 1500};
	/** 1인칭: 우클릭을 누르고 압력을 모으는 동안 */
	private static final Object GRIND = new Object();
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 옆 배시: 몸 쪽으로 당겼다가 뚜껑 가장자리로 옆으로 후려친다. (맞는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.20F, 0.00F, 0.06F, -4, -22, -20},
					{0.40F, -0.58F, -0.04F, -0.28F, -18, 26, 34}, {0.60F, -0.64F, -0.08F, -0.24F, -22, 28, 38},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 위 배시: 솥을 머리 위로 들었다가 뚜껑째 내리찍는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, -0.28F, 0.34F, -0.10F, 38, 0, 4},
					{0.40F, -0.38F, -0.26F, -0.38F, -72, 3, 4}, {0.62F, -0.38F, -0.28F, -0.36F, -76, 3, 4},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 분출: 솥을 앞으로 기울여 밸브 쪽을 겨누고 증기를 뿜는다.
					{0.00F, -0.30F, -0.02F, -0.34F, -20, 8, 0}, {0.15F, -0.34F, 0.04F, -0.50F, -40, 8, 0},
					{0.60F, -0.34F, 0.04F, -0.50F, -40, 8, 0}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 안전밸브 해제: 솥을 가슴 앞에 끌어안고 떨다가(0.6) 위로 들어 터뜨린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.10F, -0.22F, -0.06F, -0.16F, -8, 4, 0},
					{0.50F, -0.24F, -0.06F, -0.18F, -10, 4, 0}, {0.68F, -0.26F, 0.30F, -0.22F, 30, 4, 4},
					{0.78F, -0.30F, 0.36F, -0.30F, 44, 4, 6}, {0.90F, -0.20F, 0.10F, -0.14F, 14, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	/** 압력을 모을 때의 자세: 솥을 몸 앞에 세우고 버틴다. */
	private static final float[] PUSH = {-0.30F, 0.00F, -0.30F, -14, 8, 0};
	private static final Set<Integer> GRINDING = new HashSet<>();

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int stacks;
	private static int maxStacks = PressureConfig.MAX_PRESSURE;

	private PressureClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1033, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1034, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(PressureAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(PressureStatePayload.ID, (payload, context) -> {
			stacks = payload.stacks();
			maxStacks = Math.max(1, payload.max());
		});
		ClientTickEvents.END_CLIENT_TICK.register(PressureClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			stacks = 0;
		});
		ClientPreAttackCallback.EVENT.register(PressureClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 헤비 슬래시. RPM 이 오를수록 빨라진다. */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.PRESSURE_COOKER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= PressureConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(PressureSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(PressureSwingPayload.INSTANCE);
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
					GRINDING.remove(player.getId());
				}
				continue;
			}
			if (!idle.isActive()) {
				idle.setAnimation(animation(player, IDLE));
			}
			boolean grinding = grinding(player);
			if (grinding && !GRINDING.contains(player.getId())) { // 갈기 시작: 앞으로 들이밀고 떤다.
				ModifierLayer<IAnimation> next = animation(player, GRIND_ANIMATION);
				if (next != null) {
					GRINDING.add(player.getId());
					action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(3, Ease.INOUTSINE), next, true);
				}
			} else if (!grinding && GRINDING.remove(player.getId())) { // 다른 모션으로 바뀌지 않았을 때만 거둔다.
				action.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(4, Ease.INOUTSINE), null);
			}
		}
	}

	/** 핫바 오른쪽, F 표시 위에 모터 RPM 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.PRESSURE_COOKER)) {
			return;
		}
		int shown = Math.min(stacks, maxStacks);
		int width = maxStacks * 7 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		boolean hot = shown >= PressureConfig.HOT_PRESSURE;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.pressure", shown, maxStacks),
				x, y - 11, hot ? 0xFFFF7040 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxStacks; i++) {
			int color = i >= shown ? 0xFF404048 : i >= PressureConfig.HOT_PRESSURE - 1 ? 0xFFFF5530 : 0xFFD8DEE8;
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

	/** 우클릭을 누르고 있는 동안 (사용 중인 것이 압력솥) */
	private static boolean grinding(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.PRESSURE_COOKER);
	}

	private static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getMainHandStack().isOf(FryingPanMod.PRESSURE_COOKER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < PressureAnim.SLASH_HORIZONTAL || anim > PressureAnim.OVERDRIVE) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		GRINDING.remove(entityId); // 새 모션이 갈기 모션을 대신한다.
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
		return grinding(player) ? GRIND : null;
	}

	static float[] firstPerson(AbstractClientPlayerEntity player, float tickDelta) {
		float[] pose = REST.clone();
		Play play = get(player.getId());
		if (play != null) {
			float t = MathHelper.clamp(play.progress(), 0.0F, 1.0F);
			Keyframes.sample(KEYS[play.anim()], t, pose);
			if (play.anim() == PressureAnim.OVERDRIVE && t > 0.05F && t < 0.64F) { // 모터가 도는 동안 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * 0.007F;
				pose[1] += MathHelper.cos(time * 3.1F) * 0.006F;
			}
		} else if (grinding(player)) {
			float time = player.getItemUseTime() + tickDelta;
			float push = MathHelper.clamp(time / 5.0F, 0.0F, 1.0F);
			push = 1.0F - (1.0F - push) * (1.0F - push);
			for (int i = 0; i < 6; i++) {
				pose[i] = PUSH[i] * push;
			}
			pose[0] += MathHelper.sin(time * 3.7F) * 0.010F * push; // 체인에 걸려 몸 앞에서 떨린다.
			pose[1] += MathHelper.cos(time * 4.9F) * 0.008F * push;
			pose[3] += MathHelper.sin(time * 5.3F) * 1.2F * push;
		}
		return pose;
	}
}
