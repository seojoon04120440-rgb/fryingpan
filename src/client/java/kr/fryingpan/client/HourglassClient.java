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
import kr.fryingpan.HourglassAnim;
import kr.fryingpan.HourglassAnimPayload;
import kr.fryingpan.HourglassConfig;
import kr.fryingpan.HourglassSwingPayload;
import kr.fryingpan.HourglassStatePayload;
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

/** 멸망의 모래시계의 클라이언트 쪽: 좌클릭 입력, 모션, 시간 균열·되감기·가속과 전용 키 상태 표시 */
public final class HourglassClient {
	private static final Identifier IDLE = FryingPanMod.id("hourglass_idle");
	private static final Identifier ACTION = FryingPanMod.id("hourglass_action");
	/** HourglassAnim 번호 순서 */
	private static final String[] NAMES = {"hourglass_strike", "hourglass_strike_alt", "hourglass_slow",
			"hourglass_decay", "hourglass_reckon", "hourglass_rewind", "hourglass_sunder", "hourglass_haste",
			"hourglass_epoch"};
	/** HourglassAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {450, 450, 500, 900, 1100, 900, 1000, 800, 2200};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 크로노 스트라이크: 모래시계를 비스듬히 뒤집어 모래를 부채꼴로 뿌려 낸다. (뿌리는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.10F, 0.16F, 0.04F, 14, -46, -30},
					{0.40F, -0.12F, 0.04F, -0.30F, -10, 40, 26}, {0.65F, -0.06F, 0.0F, -0.16F, -4, 14, 8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 크로노 스트라이크(반대 방향으로 모래를 쓸어 뿌린다)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, -0.12F, 0.14F, 0.04F, 12, 46, 30},
					{0.40F, 0.10F, 0.04F, -0.30F, -10, -40, -26}, {0.65F, 0.04F, 0.0F, -0.16F, -4, -14, -8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 템포럴 슬로우: 모래시계를 내밀어 시간 파동을 밀어낸다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.04F, 0.12F, 0.10F, 18, 0, 0},
					{0.45F, -0.06F, 0.0F, -0.46F, -22, 0, 0}, {0.70F, -0.06F, 0.0F, -0.40F, -20, 0, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 쇠퇴의 모래장: 모래시계를 땅으로 기울여 모래를 흩뿌린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.10F, 0.14F, -0.06F, 18, -34, -20},
					{0.55F, 0.12F, 0.16F, -0.08F, 22, -40, -24}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 인과 정산: 모래시계를 뒤집어 응축한 시간을 터뜨린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, 0.04F, 0.20F, 0.06F, 26, -6, -4},
					{0.30F, -0.08F, 0.02F, -0.38F, -16, 4, 2}, {0.50F, -0.06F, 0.06F, -0.30F, -10, 2, 2},
					{0.70F, -0.08F, 0.0F, -0.36F, -14, 3, 2}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 시간 회귀: 모래시계를 몸쪽으로 되감는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.16F, 0.10F, 0.04F, 4, -50, -24},
					{0.50F, -0.20F, 0.12F, -0.24F, -8, 48, 22}, {0.75F, 0.10F, 0.10F, -0.12F, 2, -30, -14},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 모래 폭풍 단절: 높이 들었다가 시간 단층을 가르듯 내려친다. (내려치는 순간 0.62)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.10F, 0.46F, -0.06F, 52, 0, 0},
					{0.55F, -0.12F, 0.50F, -0.08F, 56, 0, 0}, {0.68F, -0.22F, -0.30F, -0.40F, -70, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 반전과 가속: 모래시계를 거꾸로 돌려 세운다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.02F, 0.06F, -0.40F, -18, 0, 0},
					{0.65F, 0.06F, -0.04F, 0.10F, 14, 0, 0}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 종말의 시각: 두 팔로 높이 들어 시간을 멈췄다가 내리긋는다. (모으는 구간 0.1 ~ 0.57)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.14F, 0.10F, 0.38F, -0.08F, 44, -10, -10},
					{0.57F, 0.12F, 0.46F, -0.10F, 54, -12, -12}, {0.66F, -0.20F, -0.34F, -0.46F, -80, 4, 4},
					{0.90F, -0.20F, -0.34F, -0.42F, -80, 4, 4}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static HourglassStatePayload state;
	private static int stateAge;

	private HourglassClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1037, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1038, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(HourglassAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(HourglassStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(HourglassClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(HourglassClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 크로노 스트라이크 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.HOURGLASS_RUIN) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		int interval = state != null && state.haste() - stateAge > 0 ? HourglassConfig.HASTE_INTERVAL : HourglassConfig.INTERVAL;
		if ((player.age < lastSwing || player.age - lastSwing >= interval)
				&& ClientPlayNetworking.canSend(HourglassSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(HourglassSwingPayload.INSTANCE);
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

	/** 화면 오른쪽 아래: 포식 스택 막대, 은식기 수, 전용 키 5개·만찬의 상태 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.HOURGLASS_RUIN)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.hourglass_" + kr.fryingpan.HourglassSkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int cracks = Math.max(0, state.cracks());
		int max = Math.max(HourglassConfig.MAX_CRACK, cracks);
		boolean deep = cracks >= 6;
		int haste = state.haste() - stateAge;
		int history = Math.min(state.history(), HourglassConfig.REWIND_TICKS);
		Text title = Text.translatable("hud.fryingpan.hourglass_crack", cracks, max, history / 20);
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0140E04);
		int barColor = deep ? 0xFFFFB020 : cracks >= 3 ? 0xFFC8923C : 0xFF8C7648;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * cracks / max, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				deep ? 0xFFFFD27A : haste > 0 ? 0xFFFFE8A0 : 0xFFEADCC0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			context.fill(x, y, right, y + 10, 0x90140E04);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF4A4030 : i == 4 && haste > 0 ? 0xFFFFE8A0 : 0xFFE0A840);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF8A7C60 : 0xFFFFF4DC);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFFFD890);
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
				&& player.getMainHandStack().isOf(FryingPanMod.HOURGLASS_RUIN);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < HourglassAnim.STRIKE || anim >= HourglassAnim.COUNT) {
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
			boolean charging = play.anim() == HourglassAnim.EPOCH && t > 0.1F && t < 0.57F;
			if (charging || (play.anim() == HourglassAnim.HASTE && t > 0.2F && t < 0.8F)) { // 모래가 쏟아지며 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
