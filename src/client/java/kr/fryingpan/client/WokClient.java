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
import kr.fryingpan.WokAnim;
import kr.fryingpan.WokAnimPayload;
import kr.fryingpan.WokSkills;
import kr.fryingpan.WokSwingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 화구 캐논의 클라이언트 쪽: 좌클릭 입력, 두 손으로 드는 자세, 화염을 버티는 자세, 후려치기와 용오름 모션, 1인칭 움직임 */
public final class WokClient {
	private static final Identifier IDLE = FryingPanMod.id("wok_idle");
	private static final Identifier FIRE = FryingPanMod.id("wok_fire");
	private static final Identifier ACTION = FryingPanMod.id("wok_action");
	/** WokAnim 번호 순서 */
	private static final String[] NAMES = {"wok_smash", "wok_storm"};
	/** WokAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {700, 1000};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSmash = -1000;

	private WokClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1022, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(FIRE, 1023, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1024, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(WokAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(WokClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSmash = -1000;
		});
		ClientPreAttackCallback.EVENT.register(WokClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 화구 후려치기 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.WOK_BURNER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if (!player.isUsingItem()
				&& (player.age < lastSmash || player.age - lastSmash >= WokSkills.smashInterval(stack))
				&& ClientPlayNetworking.canSend(WokSwingPayload.ID)) {
			lastSmash = player.age;
			ClientPlayNetworking.send(WokSwingPayload.INSTANCE);
		}
		return true;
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
			float pitch = MathHelper.clamp(player.getPitch(), -70.0F, 70.0F) * MathHelper.RADIANS_PER_DEGREE;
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

	/** 두 손으로 받쳐 들 수 있는지 (왼손에 다른 아이템이 있으면 자세를 잡지 않는다) */
	private static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getMainHandStack().isOf(FryingPanMod.WOK_BURNER) && player.getOffHandStack().isEmpty();
	}

	private static boolean spraying(PlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.WOK_BURNER);
	}

	/** 매 틱: 들고 있는 동안의 자세, 불을 뿜는 동안 버티는 자세 */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> idle = layer(player, IDLE);
			ModifierLayer<IAnimation> fire = layer(player, FIRE);
			ModifierLayer<IAnimation> action = layer(player, ACTION);
			if (idle == null || fire == null || action == null) {
				continue;
			}
			if (!holding(player)) {
				if (idle.isActive() || fire.isActive() || action.isActive()) {
					idle.setAnimation(null);
					fire.setAnimation(null);
					action.setAnimation(null);
				}
				continue;
			}
			if (!idle.isActive()) {
				idle.setAnimation(animation(player, IDLE));
			}
			boolean spraying = spraying(player);
			if (spraying != fire.isActive()) {
				fire.setAnimation(spraying ? animation(player, FIRE) : null);
			}
		}
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < WokAnim.SMASH || anim > WokAnim.STORM) {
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
		ModifierLayer<IAnimation> layer = layer(client, IDLE);
		return layer != null && layer.isActive();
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
		return spraying(player) || get(player.getId()) != null;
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
		if (play != null && play.anim() == WokAnim.STORM) { // 하늘로 치켜들었다가 앞으로 내리꽂는다.
			float raise = ramp(t, 0.0F, 0.25F) * (1.0F - ramp(t, 0.45F, 0.6F));
			float slam = ramp(t, 0.45F, 0.6F) * (1.0F - ramp(t, 0.75F, 1.0F));
			float shake = MathHelper.sin(t * 110.0F) * 0.012F * (raise + slam);
			x = -0.26F * raise - 0.4F * slam + shake;
			y = 0.3F * raise + 0.02F * slam + shake;
			z = 0.04F * raise - 0.36F * slam;
			pitch = 52.0F * raise - 22.0F * slam;
		} else if (play != null) { // 오른쪽 뒤로 당겼다가 화구 헤드로 후려친다.
			float wind = ramp(t, 0.0F, 0.16F) * (1.0F - ramp(t, 0.16F, 0.32F));
			float hit = ramp(t, 0.16F, 0.32F) * (1.0F - ramp(t, 0.55F, 1.0F));
			x = 0.2F * wind - 0.5F * hit;
			y = 0.08F * wind + 0.04F * hit;
			z = 0.16F * wind - 0.42F * hit;
			yaw = -34.0F * wind + 38.0F * hit;
			roll = -18.0F * wind + 24.0F * hit;
			pitch = 8.0F * wind - 12.0F * hit;
		} else if (spraying(player)) { // 가운데로 당겨 받치고 화력에 밀려 부들부들
			float time = player.getItemUseTime() + tickDelta;
			float raise = MathHelper.clamp(time / 4.0F, 0.0F, 1.0F);
			x = -0.2F * raise + MathHelper.sin(time * 4.3F) * 0.008F;
			y = 0.1F * raise + MathHelper.cos(time * 5.7F) * 0.007F;
			z = -0.08F * raise + MathHelper.sin(time * 7.1F) * 0.012F;
			pitch = 2.0F * raise;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}
}
