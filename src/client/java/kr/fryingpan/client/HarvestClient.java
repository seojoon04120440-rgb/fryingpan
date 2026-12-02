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
import kr.fryingpan.HarvestAnim;
import kr.fryingpan.HarvestAnimPayload;
import kr.fryingpan.HarvestConfig;
import kr.fryingpan.HarvestSwingPayload;
import kr.fryingpan.HarvestStatePayload;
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

/** 만찬의 수확자의 클라이언트 쪽: 좌클릭 입력, 모션, 수확 스택·풍요의 역전과 전용 키 상태 표시 */
public final class HarvestClient {
	private static final Identifier IDLE = FryingPanMod.id("harvest_idle");
	private static final Identifier ACTION = FryingPanMod.id("harvest_action");
	/** HarvestAnim 번호 순서 */
	private static final String[] NAMES = {"harvest_sweep", "harvest_sweep_alt", "harvest_spin", "harvest_mark",
			"harvest_blitz", "harvest_nova", "harvest_fetter", "harvest_inversion", "harvest_finale"};
	/** HarvestAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {500, 500, 750, 700, 850, 1100, 1000, 1100, 3300};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 수확의 대참격: 낫을 오른쪽 뒤로 끌었다가 왼쪽으로 크게 휩쓴다. (휘두르는 순간 0.42)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, 0.16F, 0.04F, 0.06F, 8, 40, 18},
					{0.42F, -0.22F, 0.02F, -0.34F, -8, -46, -22}, {0.66F, -0.12F, 0.0F, -0.18F, -4, -20, -10},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 수확의 대참격(반대 방향)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, -0.18F, 0.04F, 0.06F, 8, -40, -18},
					{0.42F, 0.20F, 0.02F, -0.34F, -8, 46, 22}, {0.66F, 0.10F, 0.0F, -0.18F, -4, 20, 10},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 영혼 낫질 회수: 낫을 크게 돌려 안으로 끌어당긴다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.20F, 0.10F, 0.04F, 10, 70, 30},
					{0.45F, -0.24F, 0.06F, -0.30F, -6, -60, -26}, {0.70F, 0.06F, 0.04F, -0.16F, 4, 20, 10},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 수확의 표식: 낫끝으로 앞의 대상을 찍듯 겨눈다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.28F, 0.04F, 0.12F, 0.10F, 18, 0, 0},
					{0.50F, -0.06F, 0.02F, -0.44F, -22, 0, 0}, {0.75F, -0.06F, 0.02F, -0.38F, -20, 0, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 사신의 돌진 베기: 몸을 낮추고 낫을 뒤로 감았다가 앞으로 한 번에 긋는다. (긋는 순간 0.36)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, 0.20F, -0.06F, 0.12F, 12, 50, 22},
					{0.36F, -0.26F, -0.04F, -0.50F, -14, -54, -24}, {0.62F, -0.14F, -0.02F, -0.26F, -6, -24, -10},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 영혼 수확 파동: 높이 치켜들었다가 땅으로 내리꽂아 퍼뜨린다. (내리꽂는 순간 0.5)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.06F, 0.34F, -0.04F, 46, 0, 0},
					{0.46F, -0.08F, 0.38F, -0.06F, 50, 0, 0}, {0.54F, -0.14F, -0.26F, -0.34F, -60, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 기근의 족쇄: 낫을 높이 들어 땅을 향해 꽂는다. (꽂는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.26F, -0.08F, 0.40F, -0.06F, 50, 0, 0},
					{0.38F, -0.10F, 0.42F, -0.08F, 52, 0, 0}, {0.48F, -0.12F, -0.32F, -0.30F, -64, 2, 2},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 풍요의 역전: 낫을 머리 위로 휘돌려 영혼을 끌어모은다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, 0.08F, 0.30F, -0.04F, 34, 30, 16},
					{0.60F, -0.10F, 0.28F, -0.04F, 32, -34, -18}, {0.82F, 0.02F, 0.06F, -0.10F, 8, 6, 4},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 최후의 추수: 두 팔로 낫을 높이 치켜들어 영혼을 모으다가 사선으로 내려긋는다. (모으는 구간 0.1 ~ 0.56)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.14F, 0.10F, 0.40F, -0.08F, 46, -10, -10},
					{0.56F, 0.12F, 0.48F, -0.10F, 56, -12, -12}, {0.68F, -0.22F, -0.36F, -0.46F, -80, 4, 4},
					{0.90F, -0.20F, -0.34F, -0.42F, -80, 4, 4}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static HarvestStatePayload state;
	private static int stateAge;

	private HarvestClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1041, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1042, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(HarvestAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(HarvestStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.END_CLIENT_TICK.register(HarvestClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(HarvestClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 크로노 스트라이크 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.BANQUET_HARVESTER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		int interval = state != null && state.inversion() - stateAge > 0 ? HarvestConfig.INVERSION_INTERVAL : HarvestConfig.INTERVAL;
		if ((player.age < lastSwing || player.age - lastSwing >= interval)
				&& ClientPlayNetworking.canSend(HarvestSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(HarvestSwingPayload.INSTANCE);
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

	/** 화면 오른쪽 아래: 수확 스택 막대와 전용 키 5개·최후의 추수의 재사용 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.BANQUET_HARVESTER)
				|| state.cooldowns().size() < 6) {
			return;
		}
		Text[] labels = new Text[6];
		int width = 100;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(HexDollClient.keyLabel(i)).append("] ")
					.append(Text.translatable("hud.fryingpan.harvest_" + kr.fryingpan.HarvestSkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * labels.length;
		int x = right - width;
		int stacks = Math.max(0, state.stacks());
		int max = Math.max(1, state.max());
		boolean ripe = stacks >= 6;
		int inversion = state.inversion() - stateAge;
		Text title = Text.translatable("hud.fryingpan.harvest_stack", stacks, max);
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0180606);
		int barColor = inversion > 0 ? 0xFFFF7A5C : ripe ? 0xFFE02A3C : stacks >= 3 ? 0xFFA82434 : 0xFF6E2A34;
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * stacks / max, top - 2, barColor);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				inversion > 0 ? 0xFFFFC2A8 : ripe ? 0xFFFF8A94 : 0xFFEAD0D0);
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			context.fill(x, y, right, y + 10, 0x90180606);
			context.fill(x, y, x + 2, y + 10, left > 0 ? 0xFF4A3036 : i == 4 && inversion > 0 ? 0xFFFF7A5C : 0xFFE0384A);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF8A6A70 : 0xFFFFE8EA);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFFFB0B8);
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
				&& player.getMainHandStack().isOf(FryingPanMod.BANQUET_HARVESTER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < HarvestAnim.SWEEP || anim >= HarvestAnim.COUNT) {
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
			boolean charging = play.anim() == HarvestAnim.FINALE && t > 0.1F && t < 0.57F;
			if (charging || (play.anim() == HarvestAnim.INVERSION && t > 0.2F && t < 0.8F)) { // 모래가 쏟아지며 손이 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * (charging ? 0.012F : 0.007F);
				pose[1] += MathHelper.cos(time * 3.1F) * (charging ? 0.010F : 0.006F);
			}
		}
		return pose;
	}
}
