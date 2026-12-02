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
import kr.fryingpan.motion.Keyframes;
import kr.fryingpan.motion.PoseBlender;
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
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * 원목 나이프 블록의 클라이언트 쪽: 좌클릭 입력, 모션, 칼집 표시.
 * 반대 손에 블록을 들고 주로 쓰는 손으로 칼을 뽑아 던지는 모습을 그린다. (다른 손에 아이템이 있으면 블록만 주 손에)
 */
public final class KnifeClient {
	private static final Identifier ACTION = FryingPanMod.id("knife_action");
	private static final Identifier IDLE = FryingPanMod.id("knife_idle");
	/** KnifeAnim 번호 순서 */
	private static final String[] NAMES = {"knife_throw", "knife_bash", "knife_fan", "knife_rain"};
	/** KnifeAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {340, 400, 550, 950};

	// 1인칭의 칼 쥔 손: 시점, x, y, z, 팔 기울기, 팔 돌림, 칼 기울기, 칼 돌림 (오른손잡이 기준)
	private static final float[] REST = {0.0F, 0.46F, -0.40F, -0.74F, 62.0F, 28.0F, 38.0F, 42.0F};
	private static final float[][][] HAND = {
			{REST, // 던지기: 블록에서 뽑아 어깨 위로 올렸다가 뿌린다.
					{0.16F, -0.30F, 0.01F, -0.78F, 34.0F, 58.0F, -62.0F, 25.0F},
					{0.32F, -0.06F, 0.08F, -0.78F, 44.0F, 42.0F, -28.0F, 52.0F},
					{0.46F, 0.46F, -0.12F, -0.66F, 85.0F, 20.0F, 70.0F, 20.0F},
					{0.62F, 0.20F, -0.26F, -0.98F, 25.0F, 20.0F, -10.0F, 8.0F},
					at(1.0F)},
			{REST, // 후려치기: 칼 쥔 손은 살짝 뒤로 뺀다.
					{0.3F, 0.56F, -0.46F, -0.62F, 62.0F, 34.0F, 38.0F, 42.0F},
					at(1.0F)},
			{REST, // 부채꼴: 한 움큼 뽑아 가로로 흩뿌린다.
					{0.16F, -0.30F, 0.01F, -0.78F, 34.0F, 58.0F, -62.0F, 25.0F},
					{0.32F, -0.22F, -0.08F, -0.76F, 52.0F, 52.0F, 8.0F, 70.0F},
					{0.58F, 0.62F, -0.18F, -0.86F, 40.0F, -12.0F, 5.0F, -35.0F},
					at(1.0F)},
			{REST, // 블레이드 레인: 칼을 치켜들었다가 앞을 가리킨다.
					{0.25F, 0.30F, 0.02F, -0.76F, 100.0F, 22.0F, 85.0F, 12.0F},
					{0.55F, 0.30F, 0.04F, -0.76F, 104.0F, 22.0F, 88.0F, 12.0F},
					{0.72F, 0.18F, -0.22F, -1.0F, 20.0F, 22.0F, -20.0F, 10.0F},
					at(1.0F)}};

	/** 시점만 바꾼 쉬는 자세 */
	private static float[] at(float time) {
		return new float[] {time, 0.46F, -0.40F, -0.74F, 62.0F, 28.0F, 38.0F, 42.0F};
	}

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static final PoseBlender BLENDER = new PoseBlender();
	private static int lastThrow = -1000;
	private static int knives = KnifeConfig.SLOTS;
	private static int slots = KnifeConfig.SLOTS;
	private static int chain;

	private KnifeClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1020, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1021, player -> new ModifierLayer<>());
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new KnifeFeatureRenderer(playerRenderer));
			}
		});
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
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (action != null && action.isActive() && !holding(player)) {
				action.setAnimation(null);
				PLAYS.remove(player.getId());
			}
			ModifierLayer<IAnimation> idle = layer(player, IDLE);
			if (idle == null) {
				continue;
			}
			boolean carry = holding(player) && twoHanded(player);
			if (carry && !idle.isActive()
					&& PlayerAnimationRegistry.getAnimation(IDLE) instanceof KeyframeAnimation animation) {
				idle.setAnimation(new KeyframeAnimationPlayer(animation));
			} else if (!carry && idle.isActive()) {
				idle.setAnimation(null);
			}
		}
	}

	/** 다른 손이 비어 있어서 블록과 칼을 나눠 들 수 있는지 */
	static boolean twoHanded(PlayerEntity player) {
		return player.getOffHandStack().isEmpty();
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
		ModifierLayer<IAnimation> action = layer(client, ACTION);
		ModifierLayer<IAnimation> idle = layer(client, IDLE);
		return action != null && action.isActive() || idle != null && idle.isActive();
	}

	private static Play get(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}

	/** 3인칭에서 주로 쓰는 손에 칼이 보이는지. 던지는 순간부터 새 칼을 뽑을 때까지는 비어 있다. */
	static boolean showsKnife(PlayerEntity player) {
		if (KnifeBlockItem.shownHandles(player.getMainHandStack()) == 0) {
			return false;
		}
		Play play = get(player.getId());
		if (play == null) {
			return true;
		}
		float t = play.progress();
		if (play.anim() == KnifeAnim.THROW) {
			return t < 0.55F || t > 0.85F;
		}
		return play.anim() != KnifeAnim.FAN || t < 0.4F || t > 0.8F;
	}

	/** from 에서 to 사이를 0 → 1 로 부드럽게 */
	private static float ramp(float t, float from, float to) {
		float s = MathHelper.clamp((t - from) / (to - from), 0.0F, 1.0F);
		return s * s * (3.0F - 2.0F * s);
	}

	/** 1인칭: 반대 손에는 나이프 블록, 주로 쓰는 손에는 뽑아 든 칼 */
	public static void renderFirstPerson(AbstractClientPlayerEntity player, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light) {
		HeldItemRenderer renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer();
		ItemStack stack = player.getMainHandStack();
		boolean rightArm = player.getMainArm() == Arm.RIGHT;
		int side = rightArm ? 1 : -1;
		Play play = get(player.getId());
		float t = play == null ? 0.0F : MathHelper.clamp(play.progress(), 0.0F, 1.0F);
		matrices.push();
		matrices.translate(0.0F, -0.6F * equipProgress, 0.0F);

		float x = 0.0F;
		float y = 0.0F;
		float z = 0.0F;
		float pitch = 0.0F;
		float yaw = 0.0F;
		float roll = 0.0F;
		if (play != null && play.anim() == KnifeAnim.THROW) { // 칼을 뽑을 때 블록이 살짝 딸려 올라온다.
			float tug = ramp(t, 0.1F, 0.24F) * (1.0F - ramp(t, 0.3F, 0.65F));
			x = 0.05F * tug;
			y = 0.05F * tug;
			pitch = -8.0F * tug;
			roll = 8.0F * tug;
		} else if (play != null && play.anim() == KnifeAnim.BASH) { // 뒤로 당겼다가 블록째 후려친다.
			float wind = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.2F, 0.4F));
			float hit = ramp(t, 0.2F, 0.42F) * (1.0F - ramp(t, 0.6F, 1.0F));
			x = 0.14F * wind - 0.4F * hit;
			y = 0.14F * wind - 0.04F * hit;
			z = 0.16F * wind - 0.45F * hit;
			pitch = 22.0F * wind - 42.0F * hit;
			yaw = 26.0F * hit;
		} else if (play != null && play.anim() == KnifeAnim.FAN) { // 블록을 앞으로 기울여 칼을 내준다.
			float hold = ramp(t, 0.0F, 0.2F) * (1.0F - ramp(t, 0.5F, 1.0F));
			x = -0.1F * hold;
			y = 0.06F * hold;
			pitch = -16.0F * hold;
			yaw = 8.0F * hold;
		} else if (play != null && play.anim() == KnifeAnim.RAIN) { // 높이 치켜들었다가 앞으로 내린다.
			float raise = ramp(t, 0.0F, 0.25F) * (1.0F - ramp(t, 0.55F, 0.72F));
			float drop = ramp(t, 0.55F, 0.72F) * (1.0F - ramp(t, 0.82F, 1.0F));
			x = -0.2F * raise - 0.14F * drop;
			y = 0.34F * raise - 0.06F * drop;
			z = -0.14F * raise - 0.2F * drop;
			pitch = 18.0F * raise - 30.0F * drop;
		}
		// 블록(0~5)과 칼 든 손(6~)의 자세를 함께 이어 붙인다.
		float[] hand = hand(play, t);
		float[] all = new float[6 + hand.length];
		System.arraycopy(new float[] {x, y, z, pitch, yaw, roll}, 0, all, 0, 6);
		System.arraycopy(hand, 0, all, 6, hand.length);
		all = BLENDER.update(stack.getItem(), play, all, Util.getMeasuringTimeMs());
		x = all[0];
		y = all[1];
		z = all[2];
		pitch = all[3];
		yaw = all[4];
		roll = all[5];
		System.arraycopy(all, 6, hand, 0, hand.length);
		boolean visible = !player.isInvisible();
		if (visible) {
			arm(player, matrices, vertexConsumers, light, !rightArm, -side * (0.76F + x), -0.40F + y, -0.70F + z,
					58.0F, -side * 52.0F);
		}
		matrices.push();
		matrices.translate(-side * (0.56F + x), -0.45F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
		renderer.renderItem(player, stack, rightArm ? ModelTransformationMode.FIRST_PERSON_LEFT_HAND
				: ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, rightArm, matrices, vertexConsumers, light);
		matrices.pop();

		if (visible) {
			arm(player, matrices, vertexConsumers, light, rightArm, side * hand[1], hand[2], hand[3], hand[4],
					side * hand[5]);
		}
		boolean gone = play != null && (play.anim() == KnifeAnim.THROW && t >= 0.58F && t < 0.85F
				|| play.anim() == KnifeAnim.FAN && t >= 0.4F && t < 0.82F);
		if (!gone && KnifeBlockItem.shownHandles(stack) > 0) {
			matrices.push();
			matrices.translate(side * hand[1], hand[2] + 0.02F, hand[3] - 0.02F);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * hand[7]));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(hand[6]));
			matrices.scale(0.55F, 0.55F, 0.55F);
			matrices.translate(0.0F, 0.0F, -5.5F / 16.0F); // 손잡이가 손에 오도록
			renderer.renderItem(player, KnifeBlockItem.knife(KnifeBlockItem.CHEF_KNIFE), ModelTransformationMode.NONE,
					false, matrices, vertexConsumers, light);
			matrices.pop();
		}
		for (int i = 0, count = flying(play, t); i < count; i++) {
			matrices.push();
			ItemStack knife = applyFlying(play, t, side, i, matrices);
			renderer.renderItem(player, knife, ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
			matrices.pop();
		}
		matrices.pop();
	}

	/** 키프레임 사이의 손 자세 (0번 칸은 시간) */
	private static float[] hand(Play play, float t) {
		float[] pose = REST.clone();
		if (play != null) {
			float[] values = new float[REST.length - 1];
			Keyframes.sample(HAND[play.anim()], t, values);
			System.arraycopy(values, 0, pose, 1, values.length);
		}
		return pose;
	}

	/** 손이 (x, y, z)에 오도록 플레이어 스킨의 팔을 그린다. */
	private static void arm(AbstractClientPlayerEntity player, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, boolean right, float x, float y, float z, float pitch,
			float yaw) {
		boolean slim = player.getSkinTextures().model() == SkinTextures.Model.SLIM;
		matrices.push();
		matrices.translate(x, y, z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
		matrices.scale(0.75F, 0.75F, 0.75F);
		matrices.translate(-GloveRenderer.armX(-1.0F, right, slim) / 16.0F, -9.5F / 16.0F, 0.0F);
		RenderLayer skin = RenderLayer.getEntityTranslucent(player.getSkinTextures().texture());
		GloveRenderer.drawArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV, right, slim,
				false);
		if (player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
			GloveRenderer.drawArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV, right,
					slim, true);
		}
		matrices.pop();
	}

	/** 1인칭에서 지금 손을 떠나 날아가는 칼의 수 */
	private static int flying(Play play, float t) {
		if (play == null) {
			return 0;
		}
		if (play.anim() == KnifeAnim.THROW) {
			return t >= 0.58F && t < 0.98F ? 1 : 0;
		}
		return play.anim() == KnifeAnim.FAN && t >= 0.4F && t < 0.78F ? KnifeConfig.FAN_KNIVES : 0;
	}

	/** index 번째 칼의 자리를 잡고 그릴 아이템을 돌려준다. */
	private static ItemStack applyFlying(Play play, float t, int side, int index, MatrixStack matrices) {
		boolean fan = play.anim() == KnifeAnim.FAN;
		float go = fan ? ramp(t, 0.4F, 0.78F) : ramp(t, 0.58F, 0.98F);
		float spread = fan ? index - (KnifeConfig.FAN_KNIVES - 1) / 2.0F : 0.0F;
		float startX = side * (fan ? 0.1F : 0.18F);
		matrices.translate(MathHelper.lerp(go, startX, spread * 0.55F), MathHelper.lerp(go, -0.22F, -0.04F),
				MathHelper.lerp(go, -0.95F, -2.6F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.lerp(go, side * 16.0F, -spread * 12.0F)));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((go - 1.0F) * 20.0F));
		matrices.scale(0.42F, 0.42F, 0.42F);
		return KnifeBlockItem.knife(index % 3 == 1 ? KnifeBlockItem.PARING_KNIFE
				: index % 3 == 2 ? KnifeBlockItem.BREAD_KNIFE : KnifeBlockItem.CHEF_KNIFE);
	}
}
