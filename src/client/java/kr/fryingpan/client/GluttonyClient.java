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
import kr.fryingpan.GluttonyAnim;
import kr.fryingpan.GluttonyAnimPayload;
import kr.fryingpan.GluttonyConfig;
import kr.fryingpan.GluttonySwingPayload;
import kr.fryingpan.GluttonyStatePayload;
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

/** 포식의 은식기 세트의 클라이언트 쪽: 좌클릭 입력, 모션, 포식 스택·은식기와 전용 키 상태 표시 */
public final class GluttonyClient {
	private static final Identifier IDLE = FryingPanMod.id("gluttony_idle");
	private static final Identifier ACTION = FryingPanMod.id("gluttony_action");
	/** GluttonyAnim 번호 순서 */
	private static final String[] NAMES = {"gluttony_throw", "gluttony_throw_alt", "gluttony_fork",
			"gluttony_aegis", "gluttony_barrage", "gluttony_vortex", "gluttony_guillotine", "gluttony_devour",
			"gluttony_feast"};
	/** GluttonyAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {450, 450, 500, 900, 1100, 900, 1000, 800, 2200};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 은식기 사출(오른손): 손목을 튕겨 앞으로 쏜다. (나가는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, 0.06F, 0.10F, 0.06F, 10, -8, -6},
					{0.40F, -0.10F, 0.02F, -0.34F, -14, 6, 4}, {0.65F, -0.06F, 0.0F, -0.18F, -6, 3, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 은식기 사출(반대쪽)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, -0.12F, 0.08F, 0.06F, 8, 12, 8},
					{0.40F, 0.04F, 0.02F, -0.32F, -12, -8, -4}, {0.65F, 0.02F, 0.0F, -0.16F, -5, -3, -2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 포크 결박: 포크를 똑바로 내뻗어 꽂는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.04F, 0.12F, 0.10F, 18, 0, 0},
					{0.45F, -0.06F, 0.0F, -0.46F, -22, 0, 0}, {0.70F, -0.06F, 0.0F, -0.40F, -20, 0, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 원탁의 장벽: 두 팔을 벌려 식기를 둘레에 풀어 놓는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.10F, 0.14F, -0.06F, 18, -34, -20},
					{0.55F, 0.12F, 0.16F, -0.08F, 22, -40, -24}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 일제 사격: 손가락을 퉁겨 연달아 쏟아낸다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, 0.04F, 0.20F, 0.06F, 26, -6, -4},
					{0.30F, -0.08F, 0.02F, -0.38F, -16, 4, 2}, {0.50F, -0.06F, 0.06F, -0.30F, -10, 2, 2},
					{0.70F, -0.08F, 0.0F, -0.36F, -14, 3, 2}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 소용돌이: 팔을 크게 휘저어 식기를 휘감는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, 0.16F, 0.10F, 0.04F, 4, -50, -24},
					{0.50F, -0.20F, 0.12F, -0.24F, -8, 48, 22}, {0.75F, 0.10F, 0.10F, -0.12F, 2, -30, -14},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 사형 선고: 한 손을 높이 들었다가 내려친다. (내려치는 순간 0.62)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.10F, 0.46F, -0.06F, 52, 0, 0},
					{0.55F, -0.12F, 0.50F, -0.08F, 56, 0, 0}, {0.68F, -0.22F, -0.30F, -0.40F, -70, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 회수와 탐식: 허공을 움켜쥐어 끌어당긴다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.02F, 0.06F, -0.40F, -18, 0, 0},
					{0.65F, 0.06F, -0.04F, 0.10F, 14, 0, 0}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 심연의 최후 만찬: 두 팔을 높이 들어 군단을 펼쳤다가 내리긋는다. (모으는 구간 0.1 ~ 0.57)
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
	private static GluttonyStatePayload state;
	private static int stateAge;

	private GluttonyClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1035, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1036, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(GluttonyAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(GluttonyStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(GluttonyClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(GluttonyClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 은식기 사출 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.GLUTTONY_SILVERWARE) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= GluttonyConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(GluttonySwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(GluttonySwingPayload.INSTANCE);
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
				|| !client.player.getMainHandStack().isOf(FryingPanMod.GLUTTONY_SILVERWARE)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.gluttony_" + kr.fryingpan.GluttonySkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int stacks = Math.max(0, state.stacks());
		int max = Math.max(GluttonyConfig.MAX_STACK, stacks);
		boolean full = stacks >= GluttonyConfig.MAX_STACK;
		int aegis = state.aegis() - stateAge;
		Text title = Text.translatable("hud.fryingpan.gluttony_stack", stacks, max, state.ready(), GluttonyConfig.UTENSILS);
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0120A18);
		int barColor = full ? 0xFFC03CFF : stacks >= 4 ? 0xFF8A4CD0 : 0xFFB8BCC8;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * stacks / max, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				full ? 0xFFE08CFF : aegis > 0 ? 0xFFD8E4FF : 0xFFE6E2F0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			context.fill(x, y, right, y + 10, 0x90120A18);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF4A4458 : i == 0 && aegis > 0 ? 0xFFD8E4FF : 0xFFA070E0);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF8A8498 : 0xFFF0ECFF);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFC8A8FF);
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
				&& player.getMainHandStack().isOf(FryingPanMod.GLUTTONY_SILVERWARE);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < GluttonyAnim.SWING_SIDE || anim >= GluttonyAnim.COUNT) {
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
			boolean charging = play.anim() == GluttonyAnim.FEAST && t > 0.1F && t < 0.57F;
			if (charging || (play.anim() == GluttonyAnim.AEGIS && t > 0.2F && t < 0.8F)) { // 달궈지는 칼을 쥔 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
