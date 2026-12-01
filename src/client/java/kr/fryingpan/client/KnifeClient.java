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
import kr.fryingpan.KnifeAnim;
import kr.fryingpan.KnifeAnimPayload;
import kr.fryingpan.KnifeBlockItem;
import kr.fryingpan.KnifeConfig;
import kr.fryingpan.KnifeSkills;
import kr.fryingpan.KnifeStatePayload;
import kr.fryingpan.KnifeThrowPayload;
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

/** 원목 나이프 블록의 클라이언트 쪽: 좌클릭 입력, 모션, 칼이 뽑혀 나가는 1인칭 연출, 칼집 표시 */
public final class KnifeClient {
	private static final Identifier ACTION = FryingPanMod.id("knife_action");
	/** KnifeAnim 번호 순서 */
	private static final String[] NAMES = {"knife_throw", "knife_bash", "knife_fan", "knife_rain"};
	/** KnifeAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {320, 400, 550, 950};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastThrow = -1000;
	private static int knives = KnifeConfig.SLOTS;
	private static int slots = KnifeConfig.SLOTS;
	private static int chain;

	private KnifeClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1020, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(KnifeAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(KnifeStatePayload.ID, (payload, context) -> {
			knives = payload.knives();
			slots = Math.max(1, payload.slots());
			chain = payload.chain();
		});
		ClientTickEvents.END_CLIENT_TICK.register(KnifeClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastThrow = -1000;
			knives = KnifeConfig.SLOTS;
			slots = KnifeConfig.SLOTS;
			chain = 0;
		});
		ClientPreAttackCallback.EVENT.register(KnifeClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 식칼 던지기. 연쇄가 쌓이면 간격이 짧아진다. */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.KNIFE_BLOCK) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastThrow || player.age - lastThrow >= KnifeSkills.throwInterval(chain))
				&& ClientPlayNetworking.canSend(KnifeThrowPayload.ID)) {
			lastThrow = player.age;
			ClientPlayNetworking.send(KnifeThrowPayload.INSTANCE);
		}
		return true;
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> action = layer(player);
			if (action != null && action.isActive() && !holding(player)) {
				action.setAnimation(null);
				PLAYS.remove(player.getId());
			}
		}
	}

	/** 핫바 오른쪽, F 표시 위에 칼집 칸과 투척 연쇄를 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.KNIFE_BLOCK)) {
			return;
		}
		int shown = Math.min(knives, slots);
		int width = slots * 5 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		Text text = chain > 0 ? Text.translatable("hud.fryingpan.knife_chain", shown, slots, chain)
				: Text.translatable("hud.fryingpan.knife", shown, slots);
		context.drawTextWithShadow(client.textRenderer, text, x, y - 11, chain >= KnifeConfig.CHAIN_MAX ? 0xFFFF5530
				: chain > 0 ? 0xFFFFA030 : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < slots; i++) {
			int left = x + 2 + i * 5;
			if (i < shown) { // 위는 칼날, 아래는 손잡이
				context.fill(left + 1, y + 2, left + 3, y + 7, 0xFFD8DEE8);
				context.fill(left, y + 7, left + 4, y + 11, 0xFF8A5A30);
			} else {
				context.fill(left, y + 9, left + 4, y + 11, 0xFF404048);
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(ACTION);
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
				&& player.getMainHandStack().isOf(FryingPanMod.KNIFE_BLOCK);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < KnifeAnim.THROW || anim > KnifeAnim.RAIN) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !holding(player)) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player);
		ModifierLayer<IAnimation> next = animation(player, FryingPanMod.id(NAMES[anim]));
		if (layer != null && next != null) {
			layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), next, true);
		}
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> action = layer(client);
		return action != null && action.isActive();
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
		if (play != null && play.anim() == KnifeAnim.THROW) { // 칼이 빠지는 반동으로 블록이 살짝 눌린다.
			float kick = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.3F, 1.0F));
			x = -0.08F * kick;
			y = -0.07F * kick;
			z = 0.08F * kick;
			pitch = -14.0F * kick;
			roll = 8.0F * kick;
		} else if (play != null && play.anim() == KnifeAnim.BASH) { // 뒤로 당겼다가 블록째 후려친다.
			float wind = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.2F, 0.4F));
			float hit = ramp(t, 0.2F, 0.42F) * (1.0F - ramp(t, 0.6F, 1.0F));
			x = 0.14F * wind - 0.4F * hit;
			y = 0.14F * wind - 0.04F * hit;
			z = 0.16F * wind - 0.45F * hit;
			pitch = 22.0F * wind - 42.0F * hit;
			yaw = 26.0F * hit;
		} else if (play != null && play.anim() == KnifeAnim.FAN) { // 블록을 앞으로 눕혀 가로로 휘두른다.
			float hold = ramp(t, 0.0F, 0.25F) * (1.0F - ramp(t, 0.7F, 1.0F));
			float sweep = ramp(t, 0.15F, 0.6F);
			x = (-0.22F - 0.38F * sweep) * hold;
			y = 0.05F * hold;
			z = -0.2F * hold;
			pitch = -48.0F * hold;
			yaw = (-26.0F + 52.0F * sweep) * hold;
		} else if (play != null && play.anim() == KnifeAnim.RAIN) { // 높이 치켜들었다가 앞으로 내린다.
			float raise = ramp(t, 0.0F, 0.25F) * (1.0F - ramp(t, 0.55F, 0.72F));
			float drop = ramp(t, 0.55F, 0.72F) * (1.0F - ramp(t, 0.82F, 1.0F));
			x = -0.34F * raise - 0.24F * drop;
			y = 0.42F * raise - 0.1F * drop;
			z = -0.14F * raise - 0.28F * drop;
			pitch = 20.0F * raise - 34.0F * drop;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}

	/** 1인칭에서 지금 블록을 빠져나가는 칼의 수 */
	public static int flying(AbstractClientPlayerEntity player) {
		Play play = get(player.getId());
		if (play == null) {
			return 0;
		}
		float t = play.progress();
		if (play.anim() == KnifeAnim.THROW) {
			return t < 0.6F ? 1 : 0;
		}
		return play.anim() == KnifeAnim.FAN && t > 0.12F && t < 0.62F ? KnifeConfig.FAN_KNIVES : 0;
	}

	/** index 번째 칼의 자리를 잡고 그릴 아이템을 돌려준다. */
	public static ItemStack applyFlying(AbstractClientPlayerEntity player, int side, int index, MatrixStack matrices) {
		Play play = get(player.getId());
		boolean fan = play != null && play.anim() == KnifeAnim.FAN;
		float t = play == null ? 0.0F : play.progress();
		float go = fan ? ramp(t, 0.12F, 0.62F) : ramp(t, 0.0F, 0.6F);
		float spread = fan ? index - (KnifeConfig.FAN_KNIVES - 1) / 2.0F : 0.0F;
		float startX = side * (fan ? 0.25F : 0.42F);
		matrices.translate(MathHelper.lerp(go, startX, spread * 0.55F), MathHelper.lerp(go, -0.22F, -0.04F),
				MathHelper.lerp(go, -0.75F, -2.6F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.lerp(go, side * 28.0F, -spread * 12.0F)));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((1.0F - go) * 30.0F));
		matrices.scale(0.42F, 0.42F, 0.42F);
		return KnifeBlockItem.knife(index % 3 == 1 ? KnifeBlockItem.PARING_KNIFE
				: index % 3 == 2 ? KnifeBlockItem.BREAD_KNIFE : KnifeBlockItem.CHEF_KNIFE);
	}
}
