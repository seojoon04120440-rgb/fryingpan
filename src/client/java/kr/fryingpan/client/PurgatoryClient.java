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
import kr.fryingpan.PurgatoryAnim;
import kr.fryingpan.PurgatoryAnimPayload;
import kr.fryingpan.PurgatoryConfig;
import kr.fryingpan.PurgatorySwingPayload;
import kr.fryingpan.PurgatoryStatePayload;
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

/** 연옥의 식칼의 클라이언트 쪽: 좌클릭 입력, 모션, 담금질 온도와 전용 키 상태 표시 */
public final class PurgatoryClient {
	private static final Identifier IDLE = FryingPanMod.id("purgatory_idle");
	private static final Identifier ACTION = FryingPanMod.id("purgatory_action");
	/** PurgatoryAnim 번호 순서 */
	private static final String[] NAMES = {"purgatory_swing_side", "purgatory_swing_over", "purgatory_guard",
			"purgatory_ember", "purgatory_quench", "purgatory_iaido", "purgatory_furnace", "purgatory_forge",
			"purgatory_judgment"};
	/** PurgatoryAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {700, 700, 500, 900, 800, 500, 900, 900, 1900};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 옆 대참격: 묵직한 식칼을 뒤로 감았다가 길게 쓸어 벤다. (맞는 순간 0.5)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.28F, 0.02F, 0.08F, -4, -30, -26},
					{0.48F, -0.70F, -0.05F, -0.38F, -18, 34, 40}, {0.66F, -0.78F, -0.08F, -0.34F, -22, 36, 44},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 내려찍는 대참격
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, -0.28F, 0.42F, -0.12F, 46, 0, 4},
					{0.48F, -0.38F, -0.30F, -0.46F, -80, 3, 4}, {0.70F, -0.38F, -0.32F, -0.44F, -84, 3, 4},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 강철 쳐내기: 식칼을 비스듬히 세워 막는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, -0.12F, 0.10F, -0.20F, -20, 40, -30},
					{0.55F, -0.12F, 0.10F, -0.22F, -24, 42, -34}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 화염 담금질: 칼날을 치켜들고 불길을 불어넣는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.12F, 0.30F, -0.10F, 30, 10, 6},
					{0.72F, -0.12F, 0.32F, -0.10F, 32, 10, 6}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 냉각 경화: 칼날을 아래로 담갔다가 번쩍 들어 올린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.20F, -0.30F, -0.10F, 50, 0, 0},
					{0.55F, -0.20F, -0.35F, -0.10F, 52, 0, 0}, {0.80F, -0.15F, 0.10F, -0.20F, -20, 0, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 칠흑 발도 일섬: 허리춤에서 뽑아 한 번에 긋는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.30F, 0.00F, 0.10F, -5, -34, -30},
					{0.42F, -0.70F, 0.00F, -0.50F, -12, 40, 50}, {0.70F, -0.74F, 0.00F, -0.46F, -14, 42, 52},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 용광로 지면 파쇄: 높이 들었다가 땅에 내리꽂는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.35F, -0.26F, 0.46F, -0.14F, 56, 2, 4},
					{0.50F, -0.26F, 0.48F, -0.16F, 58, 2, 4}, {0.62F, -0.40F, -0.44F, -0.54F, -88, 4, 6},
					{0.85F, -0.40F, -0.46F, -0.50F, -90, 4, 6}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 불꽃 제련 회수: 칼을 크게 한 바퀴 돌려 불꽃을 터뜨린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.20F, 0.10F, 0.00F, 0, -60, -20},
					{0.60F, -0.40F, 0.10F, -0.30F, -10, 60, 30}, {0.80F, -0.34F, 0.06F, -0.26F, -8, 52, 24},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 연옥의 심판: 머리 위로 치켜들고 불길을 모은 뒤 한 번에 내리친다. (모으는 구간 0.12 ~ 0.63)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.15F, -0.24F, 0.40F, -0.14F, 50, 2, 4},
					{0.63F, -0.28F, 0.50F, -0.18F, 60, 2, 4}, {0.73F, -0.42F, -0.44F, -0.56F, -92, 4, 6},
					{0.92F, -0.42F, -0.46F, -0.52F, -94, 4, 6}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static PurgatoryStatePayload state;
	private static int stateAge;

	private PurgatoryClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1035, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1036, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(PurgatoryAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(PurgatoryStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(PurgatoryClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(PurgatoryClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 연옥 대참격 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.PURGATORY_CLEAVER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= PurgatoryConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(PurgatorySwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(PurgatorySwingPayload.INSTANCE);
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

	/** 화면 오른쪽 아래: 담금질 온도 막대와 전용 키 5개·심판의 상태 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.PURGATORY_CLEAVER)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.purgatory_" + kr.fryingpan.PurgatorySkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int heat = Math.min(state.heat(), PurgatoryConfig.MAX_HEAT);
		boolean critical = heat >= PurgatoryConfig.MAX_HEAT;
		int ember = state.ember() - stateAge;
		Text title = Text.translatable("hud.fryingpan.purgatory_heat", heat, PurgatoryConfig.MAX_HEAT);
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0180806);
		int barColor = critical ? 0xFFFF2A18 : heat >= PurgatoryConfig.BLAZE_HEAT ? 0xFFFFA040
				: heat >= PurgatoryConfig.HOT_HEAT ? 0xFFE0541C : 0xFF6A3A30;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * heat / PurgatoryConfig.MAX_HEAT, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				critical ? 0xFFFF6A4A : ember > 0 ? 0xFFFFC060 : 0xFFE0D0C0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			context.fill(x, y, right, y + 10, 0x90180806);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF5A3A30 : i == 0 && ember > 0 ? 0xFFFFC060 : 0xFFE0541C);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF8F8078 : 0xFFFFE8D8);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFFFA24A);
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
				&& player.getMainHandStack().isOf(FryingPanMod.PURGATORY_CLEAVER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < PurgatoryAnim.SWING_SIDE || anim >= PurgatoryAnim.COUNT) {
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
			boolean charging = play.anim() == PurgatoryAnim.JUDGMENT && t > 0.12F && t < 0.63F;
			if (charging || (play.anim() == PurgatoryAnim.EMBER && t > 0.2F && t < 0.8F)) { // 달궈지는 칼을 쥔 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
