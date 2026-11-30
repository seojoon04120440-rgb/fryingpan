package kr.fryingpan.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KetchupPayload;
import kr.fryingpan.SauceAnim;
import kr.fryingpan.SauceAnimPayload;
import kr.fryingpan.SauceConfig;
import kr.fryingpan.SauceSkills;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 케첩 & 머스타드의 클라이언트 쪽: 발사 입력, 겨누는 자세와 반동, 양손 렌더링 */
public final class SauceClient {
	private static final Identifier AIM = FryingPanMod.id("sauce_aim");
	private static final Identifier LEFT = FryingPanMod.id("sauce_shot_left");
	private static final Identifier RIGHT = FryingPanMod.id("sauce_shot_right");
	private static final Identifier FLOOD = FryingPanMod.id("sauce_flood");

	private static final class Shots {
		long ketchup = -10000;
		long mustard = -10000;
		long flood = -10000;
	}

	private static final Map<Integer, Shots> SHOTS = new HashMap<>();
	private static int lastShot = -1000;

	private SauceClient() {
	}

	static void register() {
		int priority = 903;
		for (Identifier id : new Identifier[] {AIM, LEFT, RIGHT, FLOOD}) {
			PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(id, priority, player -> new ModifierLayer<>());
			priority = priority == 903 ? 1003 : priority + 1;
		}
		ClientPlayNetworking.registerGlobalReceiver(SauceAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(SauceClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SHOTS.clear();
			lastShot = -1000;
		});
		ClientPreAttackCallback.EVENT.register(SauceClient::onAttackKey);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new SauceFeatureRenderer(playerRenderer));
			}
		});
	}

	/** 좌클릭(꾹 눌러도)은 케첩 발사. 머스타드를 쏘는 중에도 같이 쏠 수 있다. */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.SAUCE_BOTTLES) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastShot || player.age - lastShot >= SauceSkills.ketchupInterval(stack))
				&& ClientPlayNetworking.canSend(KetchupPayload.ID)) {
			lastShot = player.age;
			ClientPlayNetworking.send(KetchupPayload.INSTANCE);
		}
		return true;
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player, Identifier id) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(id);
	}

	/** 층의 모션을 바꾼다. 팔은 보는 방향을 따라간다. (그 모션이 움직이는 팔만) */
	private static void set(AbstractClientPlayerEntity player, Identifier id, boolean right, boolean left) {
		ModifierLayer<IAnimation> layer = layer(player, id);
		if (layer == null || !(PlayerAnimationRegistry.getAnimation(id) instanceof KeyframeAnimation animation)) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		inner.addModifier(aim(player, right, left), 0);
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer.setAnimation(inner);
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player, boolean right, boolean left) {
		return new AdjustmentModifier(part -> {
			if (!(right && part == PartKey.RIGHT_ARM) && !(left && part == PartKey.LEFT_ARM)) {
				return Optional.empty();
			}
			float pitch = player.getPitch() * MathHelper.RADIANS_PER_DEGREE;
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

	/** 두 손에 소스통을 들고 있는지 (왼손에 다른 아이템이 있으면 자세를 잡지 않는다) */
	private static boolean aiming(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getMainHandStack().isOf(FryingPanMod.SAUCE_BOTTLES) && player.getOffHandStack().isEmpty();
	}

	/** 매 틱: 들고 있는 동안 겨누는 자세를 유지한다. */
	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> layer = layer(player, AIM);
			if (layer == null) {
				continue;
			}
			if (aiming(player)) {
				if (!layer.isActive()) {
					set(player, AIM, true, true);
				}
			} else if (layer.isActive()) {
				for (Identifier id : new Identifier[] {AIM, LEFT, RIGHT, FLOOD}) {
					layer(player, id).setAnimation(null);
				}
			}
		}
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> layer = layer(client, AIM);
		return layer != null && layer.isActive();
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) {
			return;
		}
		Shots shots = SHOTS.computeIfAbsent(entityId, id -> new Shots());
		long now = Util.getMeasuringTimeMs();
		Entity entity = client.world.getEntityById(entityId);
		AbstractClientPlayerEntity player = entity instanceof AbstractClientPlayerEntity found && aiming(found) ? found : null;
		if (anim == SauceAnim.KETCHUP) {
			shots.ketchup = now;
			if (player != null) {
				set(player, LEFT, false, true);
			}
		} else if (anim == SauceAnim.MUSTARD) {
			shots.mustard = now;
			if (player != null) {
				set(player, RIGHT, true, false);
			}
		} else if (anim == SauceAnim.FLOOD) {
			shots.flood = now;
			if (player != null) {
				set(player, FLOOD, true, true);
			}
		}
	}

	/** 소스통이 눌린 정도 (0 = 원래 모양, 1 = 꽉 쥠) */
	static float squeeze(int entityId, boolean ketchup) {
		Shots shots = SHOTS.get(entityId);
		if (shots == null) {
			return 0.0F;
		}
		long now = Util.getMeasuringTimeMs();
		long flood = now - shots.flood;
		if (flood >= 0 && flood < SauceConfig.FLOOD_TICKS * 50L) {
			return 0.5F + 0.5F * MathHelper.sin(flood * 0.031F + (ketchup ? 0.0F : MathHelper.PI));
		}
		float passed = (now - (ketchup ? shots.ketchup : shots.mustard)) / (ketchup ? 320.0F : 150.0F);
		if (passed < 0.0F || passed >= 1.0F) {
			return 0.0F;
		}
		return passed < 0.2F ? passed / 0.2F : (1.0F - passed) / 0.8F;
	}

	/** 손에 그릴 때 쓰는 아이템 모양 (오른손 맥락이면 머스타드, 왼손이면 케첩) */
	static ItemStack handStack(ItemStack stack) {
		ItemStack shown = stack.copy();
		shown.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of(1.0F), List.of(), List.of(), List.of()));
		return shown;
	}

	/** 몸통이 찌그러지며 앞으로 늘어난다. */
	static void deform(MatrixStack matrices, float squeeze) {
		matrices.scale(1.0F - 0.38F * squeeze, 1.0F - 0.3F * squeeze, 1.0F + 0.24F * squeeze);
	}

	/** 1인칭: 두 소스통을 총처럼 겨눠 든다. */
	public static void renderFirstPerson(AbstractClientPlayerEntity player, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light) {
		HeldItemRenderer renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer();
		ItemStack shown = handStack(player.getMainHandStack());
		for (int side : new int[] {1, -1}) {
			boolean left = side < 0;
			float squeeze = squeeze(player.getId(), left);
			float kick = squeeze * (left ? 1.0F : 0.55F);
			matrices.push();
			matrices.translate(side * 0.46F, -0.40F - equipProgress * 0.6F + 0.04F * kick, -0.82F + 0.16F * kick);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 7.0F));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(11.0F * kick));
			deform(matrices, squeeze);
			renderer.renderItem(player, shown, left ? ModelTransformationMode.FIRST_PERSON_LEFT_HAND
					: ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, left, matrices, vertexConsumers, light);
			matrices.pop();
		}
	}
}
