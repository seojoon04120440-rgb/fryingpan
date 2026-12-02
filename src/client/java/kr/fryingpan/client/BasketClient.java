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
import kr.fryingpan.BasketAnim;
import kr.fryingpan.BasketAnimPayload;
import kr.fryingpan.BasketConfig;
import kr.fryingpan.BasketSwingPayload;
import kr.fryingpan.BasketStatePayload;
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

/** 튀김 바스켓의 클라이언트 쪽: 좌클릭 입력, 모션, 기름 열기 표시 */
public final class BasketClient {
	private static final Identifier IDLE = FryingPanMod.id("basket_idle");
	private static final Identifier ACTION = FryingPanMod.id("basket_action");
	/** BasketAnim 번호 순서 */
	private static final String[] NAMES = {"basket_scoop", "basket_dip", "basket_splatter", "basket_haul"};
	/** BasketAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {500, 500, 600, 1100};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{ // 건져 올리기: 바구니를 낮게 담갔다가 위로 퍼 올린다. (맞는 순간 0.4)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, -0.14F, -0.30F, -0.06F, 28, 2, 0},
					{0.40F, -0.30F, 0.16F, -0.40F, -54, 3, 0}, {0.60F, -0.30F, 0.18F, -0.38F, -58, 3, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 한 번 더 담갔다가 건져 올리기 (번갈아, 살짝 옆으로)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, 0.10F, -0.32F, -0.04F, 32, -10, -6},
					{0.40F, -0.34F, 0.14F, -0.38F, -50, 12, 8}, {0.60F, -0.34F, 0.16F, -0.36F, -54, 12, 8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 기름 튀기기: 바구니를 아래로 담갔다가 앞으로 털어 낸다.
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, -0.20F, -0.20F, -0.10F, 24, 4, 0},
					{0.42F, -0.30F, 0.10F, -0.46F, -48, 6, 0}, {0.62F, -0.30F, 0.08F, -0.46F, -52, 6, 0},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 대형 튀김 건지기: 바구니를 낮게 끌어 놓았다가 크게 퍼 올린다. (뜨는 순간 0.5)
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.25F, -0.18F, -0.40F, -0.10F, 40, 2, 0},
					{0.45F, -0.20F, -0.44F, -0.12F, 44, 2, 0}, {0.60F, -0.36F, 0.34F, -0.46F, -78, 4, 0},
					{0.82F, -0.36F, 0.30F, -0.44F, -82, 4, 0}, {1.00F, 0, 0, 0, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int stacks;
	private static int maxStacks = BasketConfig.MAX_BATTER;

	private BasketClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1039, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1040, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(BasketAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(BasketStatePayload.ID, (payload, context) -> {
			stacks = payload.stacks();
			maxStacks = Math.max(1, payload.max());
		});
		ClientTickEvents.END_CLIENT_TICK.register(BasketClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			stacks = 0;
		});
		ClientPreAttackCallback.EVENT.register(BasketClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 건져 올리기 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.FRY_BASKET) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= BasketConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(BasketSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(BasketSwingPayload.INSTANCE);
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

	/** 핫바 오른쪽, F 표시 위에 기름 열기 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.FRY_BASKET)) {
			return;
		}
		int shown = Math.min(stacks, maxStacks);
		int width = maxStacks * 7 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		boolean hot = shown >= BasketConfig.RICH_BATTER;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.basket", shown, maxStacks),
				x, y - 11, hot ? 0xFFFF7040 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxStacks; i++) {
			int color = i >= shown ? 0xFF404048 : i >= BasketConfig.RICH_BATTER - 1 ? 0xFFFF5530 : 0xFFD8DEE8;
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
				&& player.getMainHandStack().isOf(FryingPanMod.FRY_BASKET);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < BasketAnim.SCOOP || anim > BasketAnim.HAUL) {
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
			if (play.anim() == BasketAnim.HAUL && t > 0.05F && t < 0.46F) { // 기름이 끓어오르는 동안 바구니가 떨린다.
				float time = Util.getMeasuringTimeMs() * 0.06F;
				pose[0] += MathHelper.sin(time * 2.3F) * 0.007F;
				pose[1] += MathHelper.cos(time * 3.1F) * 0.006F;
			}
		}
		return pose;
	}
}
