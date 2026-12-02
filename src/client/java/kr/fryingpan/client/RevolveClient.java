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
import kr.fryingpan.RevolveAnim;
import kr.fryingpan.RevolveAnimPayload;
import kr.fryingpan.RevolveConfig;
import kr.fryingpan.RevolveSwingPayload;
import kr.fryingpan.RevolveStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** 심연의 연회 윤회낫의 클라이언트 쪽: 좌클릭 입력, 모션, 윤회 스택·끝없는 윤회와 전용 키 상태 표시 */
public final class RevolveClient {
	private static final Identifier IDLE = FryingPanMod.id("revolve_idle");
	private static final Identifier ACTION = FryingPanMod.id("revolve_action");
	/** RevolveAnim 번호 순서 */
	private static final String[] NAMES = {"revolve_slash_a", "revolve_slash_b", "revolve_throw", "revolve_mark",
			"revolve_step", "revolve_whirl", "revolve_slam", "revolve_trance", "revolve_finale"};
	/** RevolveAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {340, 340, 560, 620, 520, 900, 900, 900, 2400};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 밤의 칼날: 오른쪽 아래에서 왼쪽 위로 빠르게 긋는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.24F, 0.14F, -0.04F, 0.04F, 10, 34, 16},
					{0.48F, -0.22F, 0.04F, -0.30F, -34, -36, -18}, {0.72F, -0.10F, 0.0F, -0.12F, -10, -12, -6},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 새벽의 칼날: 반대 방향으로 비스듬히 베어 올린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.24F, -0.14F, -0.04F, 0.04F, 10, -34, -16},
					{0.48F, 0.22F, 0.04F, -0.30F, -34, 36, 18}, {0.72F, 0.10F, 0.0F, -0.12F, -10, 12, 6},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 교차 일섬: 두 팔을 모았다가 X 로 긋는다. (긋는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, 0.10F, -0.06F, 0.10F, 14, 40, 20},
					{0.40F, -0.24F, 0.0F, -0.46F, -50, -44, -22}, {0.60F, -0.12F, 0.02F, -0.26F, -20, -16, -8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 자정의 틈새 표식: 칼끝으로 앞의 급소를 겨눈다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.04F, 0.10F, 0.08F, 16, 0, 0},
					{0.52F, -0.04F, 0.02F, -0.42F, -24, 0, 0}, {0.78F, -0.04F, 0.02F, -0.36F, -20, 0, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 여명의 그림자 순보: 낮게 숙여 칼을 뒤로 감았다가 앞으로 그으며 지나간다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.16F, -0.06F, 0.12F, 14, 40, 18},
					{0.42F, -0.22F, -0.04F, -0.48F, -26, -44, -20}, {0.70F, -0.10F, -0.02F, -0.22F, -8, -16, -8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 쌍날 칼날 폭풍: 몸을 축으로 칼을 크게 휘돌린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.18F, 0.08F, 0.04F, 8, 60, 26},
					{0.40F, -0.22F, 0.06F, -0.26F, -6, -56, -24}, {0.60F, 0.18F, 0.06F, -0.10F, 6, 52, 22},
					{0.80F, -0.20F, 0.04F, -0.22F, -4, -44, -18}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 새벽의 검우 강하: 칼을 높이 들었다가 내리꽂는다. (내리꽂는 순간 0.5)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.06F, 0.34F, -0.04F, 44, 0, 0},
					{0.46F, -0.08F, 0.38F, -0.06F, 48, 0, 0}, {0.54F, -0.12F, -0.24F, -0.32F, -56, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 무아의 연회 각성: 칼을 위로 들어 기운을 열어 올린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.06F, 0.28F, -0.04F, 32, 24, 14},
					{0.60F, -0.08F, 0.30F, -0.04F, 34, -26, -14}, {0.82F, 0.02F, 0.06F, -0.10F, 8, 6, 4},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 종막의 카빙: 두 칼을 치켜들어 모으다가 X 로 내려긋는다. (모으는 구간 0.1 ~ 0.6)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.14F, 0.10F, 0.38F, -0.08F, 44, -10, -10},
					{0.60F, 0.12F, 0.46F, -0.10F, 54, -12, -12}, {0.72F, -0.22F, -0.34F, -0.44F, -76, 4, 4},
					{0.92F, -0.20F, -0.32F, -0.40F, -76, 4, 4}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static RevolveStatePayload state;
	private static int stateAge;

	private RevolveClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1045, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1046, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(RevolveAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(RevolveStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(RevolveClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(RevolveClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 쌍날 연속 카빙 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.REVOLVING_SCYTHE) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		int stacks = state == null ? 0 : Math.max(0, state.stacks());
		int interval = state != null && state.trance() - stateAge > 0 ? RevolveConfig.TRANCE_INTERVAL
				: Math.max(RevolveConfig.MIN_INTERVAL, RevolveConfig.INTERVAL - stacks / 3);
		if ((player.age < lastSwing || player.age - lastSwing >= interval)
				&& ClientPlayNetworking.canSend(RevolveSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(RevolveSwingPayload.INSTANCE);
		}
		return true;
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		if (!client.isPaused()) {
			stateAge++;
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

	/** 화면 오른쪽 아래: 교차 스택 막대와 전용 키 5개·종막의 재사용 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.REVOLVING_SCYTHE)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.revolve_" + kr.fryingpan.RevolveSkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int stacks = Math.max(0, state.stacks());
		int max = Math.max(1, state.max());
		boolean ripe = stacks >= 6;
		int trance = state.trance() - stateAge;
		Text title = Text.translatable("hud.fryingpan.revolve_stack", stacks, max);
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0100A1C);
		int barColor = trance > 0 ? 0xFFBFE4FF : ripe ? 0xFF9C7CFF : stacks >= 3 ? 0xFF6F5AC8 : 0xFF3E3668;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * stacks / max, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				trance > 0 ? 0xFFD8EEFF : ripe ? 0xFFC4B2FF : 0xFFDCD6F0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			context.fill(x, y, right, y + 10, 0x90100A1C);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF34304A : i == 4 && trance > 0 ? 0xFFBFE4FF : 0xFF8F7BFF);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF70688A : 0xFFEDEAFF);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFC8D8FF);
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
				&& player.getMainHandStack().isOf(FryingPanMod.REVOLVING_SCYTHE);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < RevolveAnim.SLASH_NIGHT || anim >= RevolveAnim.COUNT) {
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
			boolean charging = play.anim() == RevolveAnim.FINALE && t > 0.1F && t < 0.6F;
			if (charging || (play.anim() == RevolveAnim.TRANCE && t > 0.2F && t < 0.8F)) { // 모래가 쏟아지며 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
