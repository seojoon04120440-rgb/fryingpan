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
import kr.fryingpan.EclipseAnim;
import kr.fryingpan.EclipseAnimPayload;
import kr.fryingpan.EclipseConfig;
import kr.fryingpan.EclipseSwingPayload;
import kr.fryingpan.EclipseStatePayload;
import kr.fryingpan.EclipseSkyPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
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

/** 백식의 해체도의 클라이언트 쪽: 좌클릭 발도 입력, 모션, 일식 광휘 스택·개기일식과 전용 키 상태 표시, 하늘의 태양 교체 신호 */
public final class EclipseClient {
	private static final Identifier IDLE = FryingPanMod.id("eclipse_idle");
	private static final Identifier ACTION = FryingPanMod.id("eclipse_action");
	/** EclipseAnim 번호 순서 */
	private static final String[] NAMES = {"eclipse_draw", "eclipse_draw_alt", "eclipse_arc", "eclipse_flash",
			"eclipse_leap", "eclipse_veil", "eclipse_lid", "eclipse_descent", "eclipse_finale"};
	/** EclipseAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {700, 700, 620, 620, 560, 900, 900, 1100, 2900};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 백식 발도 일섬: 허리의 칼집에서 뽑아 수평으로 길게 긋고, 잠시 멈췄다가 납도한다. (긋는 순간 0.2)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.10F, 0.20F, -0.20F, 0.12F, -12, 52, 32},
					{0.24F, -0.32F, 0.02F, -0.40F, -8, -62, -26}, {0.52F, -0.28F, 0.00F, -0.34F, -6, -56, -22},
					{0.78F, 0.08F, -0.12F, 0.04F, 4, 22, 12}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 반대 방향 발도: 위에서 비스듬히 내려 긋는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.10F, -0.10F, 0.20F, 0.08F, 30, -30, -20},
					{0.24F, 0.20F, -0.14F, -0.38F, -40, 40, 22}, {0.52F, 0.18F, -0.12F, -0.32F, -36, 36, 20},
					{0.78F, 0.04F, -0.08F, 0.02F, -4, 10, 6}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 코로나 호 참격: 몸을 돌리며 반달을 크게 긋는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.24F, 0.04F, 0.08F, 6, 66, 30},
					{0.45F, -0.32F, 0.06F, -0.32F, -4, -72, -30}, {0.70F, -0.14F, 0.02F, -0.12F, -2, -26, -10},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 직시의 섬광: 칼날을 세워 눈앞에 들어 태양빛을 비춘다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.10F, 0.28F, -0.12F, 40, 0, 6},
					{0.60F, -0.10F, 0.30F, -0.14F, 44, 0, 6}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 백야를 가르는 도약 발도: 낮게 웅크렸다가 튀어 나가며 긋는다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, 0.18F, -0.10F, 0.14F, 14, 46, 22},
					{0.42F, -0.26F, -0.04F, -0.50F, -26, -50, -22}, {0.72F, -0.10F, -0.02F, -0.22F, -8, -16, -8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 코로나의 열기 장막: 칼을 위로 들어 둘레에 원을 그린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.06F, 0.28F, -0.04F, 32, 26, 14},
					{0.60F, -0.08F, 0.30F, -0.04F, 34, -28, -14}, {0.82F, 0.02F, 0.06F, -0.10F, 8, 6, 4},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 검은 솥뚜껑의 낙하: 칼끝으로 하늘을 가리켰다가 내리꽂는다. (0.55)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.06F, 0.36F, -0.04F, 48, 0, 0},
					{0.50F, -0.08F, 0.40F, -0.06F, 52, 0, 0}, {0.58F, -0.12F, -0.24F, -0.34F, -58, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 개기일식 강림: 칼을 하늘 높이 치켜들어 태양을 가린다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.35F, 0.00F, 0.44F, -0.06F, 58, 0, 0},
					{0.75F, 0.00F, 0.46F, -0.06F, 60, 0, 0}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 태양을 품은 백식의 만찬: 치켜들어 모으다가(0.1~0.5) 사방을 긋고, 마지막에 크게 내려벤다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.12F, 0.08F, 0.40F, -0.08F, 50, -8, -8},
					{0.50F, 0.10F, 0.46F, -0.10F, 56, -10, -10}, {0.60F, -0.30F, 0.04F, -0.36F, -8, -60, -24},
					{0.70F, 0.24F, 0.02F, -0.34F, -8, 56, 24}, {0.86F, -0.16F, -0.32F, -0.44F, -76, 4, 4},
					{0.94F, -0.14F, -0.30F, -0.40F, -72, 4, 4}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static EclipseStatePayload state;
	private static int stateAge;

	private EclipseClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1047, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1048, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(EclipseAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(EclipseStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(EclipseClient::tick);
		ClientPlayNetworking.registerGlobalReceiver(EclipseSkyPayload.ID,
				(payload, context) -> EclipseSkyClient.set(payload.ticks(), payload.scale()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			EclipseSkyClient.set(0, 100);
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(EclipseClient::onAttackKey);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new EclipseFeatureRenderer(playerRenderer));
			}
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 백식 발도 일섬 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.ECLIPSE_CLEAVER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		int stacks = state == null ? 0 : Math.max(0, state.stacks());
		int interval = state != null && state.eclipse() - stateAge > 0 ? EclipseConfig.ECLIPSE_INTERVAL
				: Math.max(EclipseConfig.MIN_INTERVAL, EclipseConfig.INTERVAL - stacks / 3);
		if ((player.age < lastSwing || player.age - lastSwing >= interval)
				&& ClientPlayNetworking.canSend(EclipseSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(EclipseSwingPayload.INSTANCE);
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
			if (!holding(player) || (EclipseFeatureRenderer.look(player) == 0 && get(player.getId()) == null)) {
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

	/** 화면 오른쪽 아래: 일식 광휘 막대와 전용 키 5개·궁극기의 재사용 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.eclipse_" + kr.fryingpan.EclipseSkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int stacks = Math.max(0, state.stacks());
		int max = Math.max(1, state.max());
		int eclipse = state.eclipse() - stateAge;
		boolean flash = state.flash() - stateAge > 0;
		Text title = Text.translatable(eclipse > 0 ? "hud.fryingpan.eclipse_stack_active" : "hud.fryingpan.eclipse_stack",
				stacks, max, Math.max(0, (eclipse + 19) / 20));
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0120E06);
		int barColor = eclipse > 0 ? 0xFFFFF6DC : stacks >= 6 ? 0xFFFFC94A : stacks >= 3 ? 0xFFD49A2E : 0xFF7A5A22;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * stacks / max, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				eclipse > 0 ? 0xFFFFFBEA : 0xFFF2DEB0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			boolean lit = (i == 4 && eclipse > 0) || (i == 0 && flash);
			context.fill(x, y, right, y + 10, 0x90120E06);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF3E3424 : lit ? 0xFFFFF6DC : 0xFFE8B44A);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF857A62 : 0xFFFFF4DA);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFFFE2A0);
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
				&& player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < EclipseAnim.DRAW || anim >= EclipseAnim.COUNT) {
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
			boolean charging = play.anim() == EclipseAnim.FINALE && t > 0.1F && t < 0.5F;
			if (charging || (play.anim() == EclipseAnim.DESCENT && t > 0.3F && t < 0.8F)) { // 태양을 떠받치며 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
