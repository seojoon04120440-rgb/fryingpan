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
import kr.fryingpan.CarverAnim;
import kr.fryingpan.CarverAnimPayload;
import kr.fryingpan.CarverConfig;
import kr.fryingpan.CarverSwingPayload;
import kr.fryingpan.CarverStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;
import kr.fryingpan.motion.PoseBlender;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** 셰프 카빙 나이프의 클라이언트 쪽: 좌클릭 입력, 모션, 예리함 표시 */
public final class CarverClient {
	private static final Identifier IDLE = FryingPanMod.id("carver_idle");
	private static final Identifier ACTION = FryingPanMod.id("carver_action");
	/** CarverAnim 번호 순서 */
	private static final String[] NAMES = {"carver_cross_a", "carver_cross_b", "carver_hone", "carver_flurry", "carver_finish"};
	/** CarverAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {600, 600, 900, 1500, 700};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.14F, 0.12F, -0.12F, -0.06F, 24, -20, -12}, {0.3F, -0.3F, 0.06F, -0.44F, -52, 24, 14}, {0.47F, -0.06F, 0.12F, -0.12F, 12, 20, -14}, {0.62F, -0.32F, 0.04F, -0.46F, -54, -24, -14}, {0.8F, -0.3F, 0.05F, -0.4F, -40, -18, -10}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.14F, -0.12F, -0.12F, -0.06F, 24, 20, 12}, {0.3F, 0.3F, 0.06F, -0.44F, -52, -24, -14}, {0.47F, 0.06F, 0.12F, -0.12F, 12, -20, 14}, {0.62F, 0.32F, 0.04F, -0.46F, -54, 24, 14}, {0.8F, 0.3F, 0.05F, -0.4F, -40, 18, 10}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.18F, -0.22F, -0.1F, -0.24F, 12, 38, 8}, {0.3F, -0.28F, -0.06F, -0.34F, -14, 34, -16}, {0.4F, -0.26F, -0.08F, -0.34F, 16, 36, 14}, {0.5F, -0.28F, -0.06F, -0.34F, -14, 34, -16}, {0.6F, -0.26F, -0.08F, -0.34F, 16, 36, 14}, {0.7F, -0.28F, -0.06F, -0.34F, -14, 34, -16}, {0.82F, -0.2F, 0.06F, -0.36F, -36, 20, -10}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.08F, 0.12F, -0.1F, 0.0F, 28, -14, -10}, {0.18F, -0.12F, 0.0F, -0.58F, -70, 6, 0}, {0.26F, -0.3F, 0.06F, -0.44F, -48, 24, 14}, {0.33F, 0.3F, 0.06F, -0.44F, -48, -24, -14}, {0.4F, -0.3F, 0.06F, -0.44F, -48, 24, 14}, {0.47F, 0.3F, 0.06F, -0.44F, -48, -24, -14}, {0.54F, -0.3F, 0.06F, -0.44F, -48, 24, 14}, {0.61F, 0.3F, 0.06F, -0.44F, -48, -24, -14}, {0.68F, -0.3F, 0.06F, -0.44F, -48, 24, 14}, {0.75F, 0.3F, 0.06F, -0.44F, -48, -24, -14}, {0.82F, -0.3F, 0.06F, -0.44F, -48, 24, 14}, {0.92F, -0.1F, 0.0F, -0.3F, -30, 0, 0}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}},
			{{0.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}, {0.3F, 0.08F, 0.26F, -0.18F, 36, 0, 0}, {0.45F, 0.0F, 0.28F, -0.2F, 40, 0, 0}, {0.6F, -0.34F, 0.0F, -0.56F, -62, 28, 16}, {0.78F, -0.34F, 0.0F, -0.54F, -60, -28, -16}, {1.0F, 0.0F, 0.0F, 0.0F, 0, 0, 0}}};
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private static final PoseBlender ROD_BLENDER = new PoseBlender();
	private static ItemStack rod;
	private static ItemStack rodHoned;
	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static int edge;
	private static int crits;

	private CarverClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1039, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1040, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(CarverAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(CarverStatePayload.ID, (payload, context) -> {
			edge = payload.edge();
			crits = payload.crits();
		});
		ClientTickEvents.END_CLIENT_TICK.register(CarverClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			edge = 0;
			crits = 0;
		});
		ClientPreAttackCallback.EVENT.register(CarverClient::onAttackKey);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new CarverFeatureRenderer(playerRenderer));
			}
		});
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 좌클릭(꾹 눌러도)은 건져 올리기 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.CHEF_CARVER) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= CarverConfig.MIN_INTERVAL)
				&& ClientPlayNetworking.canSend(CarverSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(CarverSwingPayload.INSTANCE);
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

	/** 핫바 오른쪽, F 표시 위에 예리함 칸과 확정 치명타 수를 그린다. */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || client.player.isSpectator()
				|| !client.player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER)) {
			return;
		}
		int max = CarverConfig.MAX_EDGE;
		int shown = Math.min(edge, max);
		int width = max * 7 + 3;
		int x = context.getScaledWindowWidth() / 2 + 97;
		int y = context.getScaledWindowHeight() - 36;
		context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.carver", shown, max),
				x, y - 11, shown >= max ? 0xFF80E0FF : 0xFFD0D0D0);
		context.fill(x, y, x + width, y + 13, 0x90000000);
		for (int i = 0; i < max; i++) {
			context.fill(x + 2 + i * 7, y + 2, x + 8 + i * 7, y + 11, i >= shown ? 0xFF404048 : 0xFFE8F4FF);
		}
		if (crits > 0) {
			context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.fryingpan.carver_honed", crits),
					x, y + 16, 0xFF60D8FF);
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
				&& player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < CarverAnim.CROSS_A || anim > CarverAnim.FINISH) {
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
		}
		return pose;
	}

	/** 칼을 주 손에, 연마봉을 반대 손에 든다. 반대 손이 비어 있을 때만 두 손으로 든다. */
	static boolean twoHanded(PlayerEntity player) {
		return player.getMainHandStack().isOf(FryingPanMod.CHEF_CARVER) && player.getOffHandStack().isEmpty();
	}

	/** 반대 손에 든 연마봉. 칼이 연마 중이면 불꽃이 튀는 모양 */
	static ItemStack rodStack(PlayerEntity player) {
		CustomModelDataComponent data = player.getMainHandStack().get(DataComponentTypes.CUSTOM_MODEL_DATA);
		boolean honed = data != null && !data.floats().isEmpty() && data.floats().get(0) >= 1.0F;
		if (rod == null) {
			rod = withModel(20);
			rodHoned = withModel(21);
		}
		return honed ? rodHoned : rod;
	}

	private static ItemStack withModel(int model) {
		ItemStack stack = new ItemStack(FryingPanMod.CHEF_CARVER);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of()));
		return stack;
	}

	/** 1인칭: 반대 손의 연마봉. 칼과 같은 동작을 거울처럼 따라 한다. */
	public static void renderRodFirstPerson(HeldItemRenderer renderer, AbstractClientPlayerEntity player, float tickDelta,
			float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		boolean right = player.getMainArm() == Arm.RIGHT;
		int side = right ? -1 : 1; // 연마봉은 반대쪽
		Object motion = motionKey(player);
		float[] target = motion == null ? new float[] {0.0F, -0.6F * equipProgress, 0.0F, 0.0F, 0.0F, 0.0F}
				: firstPerson(player, tickDelta);
		float[] pose = ROD_BLENDER.update(FryingPanMod.CHEF_CARVER, motion, target, Util.getMeasuringTimeMs());
		matrices.push();
		matrices.translate(side * (0.56F + pose[0]), -0.52F + pose[1], -0.72F + pose[2]);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * pose[4]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * pose[5]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[3]));
		renderer.renderItem(player, rodStack(player), right ? ModelTransformationMode.FIRST_PERSON_LEFT_HAND
				: ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, right, matrices, vertexConsumers, light);
		matrices.pop();
	}
}
