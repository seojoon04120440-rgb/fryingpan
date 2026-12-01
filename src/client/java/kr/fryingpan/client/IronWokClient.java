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
import kr.fryingpan.IronWokAnim;
import kr.fryingpan.IronWokAnimPayload;
import kr.fryingpan.IronWokConfig;
import kr.fryingpan.IronWokSwingPayload;
import kr.fryingpan.IronWokStatePayload;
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

/** 무쇠 웍의 클라이언트 쪽: 좌클릭 입력, 모션, 축열 표시 */
public final class IronWokClient {
	private static final Identifier IDLE = FryingPanMod.id("iron_wok_idle");
	private static final Identifier ACTION = FryingPanMod.id("iron_wok_action");
	/** IronWokAnim 번호 순서 */
	private static final String[] NAMES = {"iron_wok_scoop", "iron_wok_guard", "iron_wok_blast"};
	/** IronWokAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {600, 600, 1200};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int heat;
	private static int maxHeat = IronWokConfig.MAX_HEAT;

	private IronWokClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1027, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1028, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(IronWokAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(IronWokStatePayload.ID, (payload, context) -> {
			heat = payload.heat();
			maxHeat = Math.max(1, payload.max());
		});
		ClientTickEvents.END_CLIENT_TICK.register(IronWokClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			heat = 0;
		});
		ClientPreAttackCallback.EVENT.register(IronWokClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 퍼 올리기 강타 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.CAST_IRON_WOK) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= IronWokConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(IronWokSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(IronWokSwingPayload.INSTANCE);
		}
		return true;
	}

	/** 매 틱: 들고 있는 동안의 자세 */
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

	/** 핫바 오른쪽, F 표시 위에 축열 칸을 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.CAST_IRON_WOK)) {
			return;
		}
		int shown = Math.min(heat, maxHeat);
		int width = maxHeat * 5 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		boolean hot = shown >= IronWokConfig.HOT;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.iron_wok", shown, maxHeat),
				x, y - 11, hot ? 0xFFFF7040 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < maxHeat; i++) {
			int color = i >= shown ? 0xFF404048 : i >= IronWokConfig.MAX_HEAT - 1 ? 0xFFFFF080
					: i >= IronWokConfig.HOT - 1 ? 0xFFFF5A1E : 0xFFB06048;
			context.fill(x + 2 + i * 5, y + 2, x + 6 + i * 5, y + 11, color);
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
				&& player.getMainHandStack().isOf(FryingPanMod.CAST_IRON_WOK);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < IronWokAnim.SCOOP || anim > IronWokAnim.BLAST) {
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
		if (play != null && play.anim() == IronWokAnim.SCOOP) { // 아래로 내렸다가 앞으로 크게 퍼 올린다.
			float low = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.2F, 0.42F));
			float up = ramp(t, 0.2F, 0.45F) * (1.0F - ramp(t, 0.62F, 1.0F));
			x = 0.08F * low - 0.42F * up;
			y = -0.3F * low + 0.26F * up;
			z = 0.1F * low - 0.28F * up;
			yaw = -16.0F * low + 18.0F * up;
			roll = -20.0F * low + 16.0F * up;
			pitch = -30.0F * low + 36.0F * up;
		} else if (play != null && play.anim() == IronWokAnim.GUARD) { // 가운데 아래에 세워 들고 밀어낸다.
			float hold = ramp(t, 0.0F, 0.14F) * (1.0F - ramp(t, 0.75F, 1.0F));
			float shove = ramp(t, 0.12F, 0.22F) * (1.0F - ramp(t, 0.28F, 0.55F));
			x = -0.4F * hold;
			y = -0.04F * hold;
			z = -0.02F * hold - 0.3F * shove;
			pitch = 4.0F * hold - 10.0F * shove;
		} else if (play != null && play.anim() == IronWokAnim.BLAST) { // 높이 치켜들었다가 내리친다.
			float raise = ramp(t, 0.0F, 0.26F) * (1.0F - ramp(t, 0.5F, 0.6F));
			float slam = ramp(t, 0.5F, 0.6F) * (1.0F - ramp(t, 0.76F, 1.0F));
			float shake = MathHelper.sin(t * 100.0F) * 0.014F * raise;
			x = -0.3F * raise - 0.42F * slam + shake;
			y = 0.34F * raise - 0.3F * slam + shake;
			z = 0.02F * raise - 0.34F * slam;
			pitch = 34.0F * raise - 44.0F * slam;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
