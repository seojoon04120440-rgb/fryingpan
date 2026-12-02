package kr.fryingpan.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
import kr.fryingpan.HexAnim;
import kr.fryingpan.HexDollAnimPayload;
import kr.fryingpan.HexDollConfig;
import kr.fryingpan.HexSkillPayload;
import kr.fryingpan.HexSkills;
import kr.fryingpan.HexStatePayload;
import kr.fryingpan.motion.Keyframes;
import kr.fryingpan.motion.PoseBlender;
import kr.fryingpan.HexSwingPayload;
import kr.fryingpan.KitchenMaterials;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;

/** 심연의 저주인형의 클라이언트 쪽: 좌클릭, 전용 키 6개, 모션, 1인칭 양손, 화면 표시 */
public final class HexDollClient {
	private static final Identifier IDLE = FryingPanMod.id("hex_idle_layer");
	private static final Identifier ACTION = FryingPanMod.id("hex_action_layer");
	/** HexAnim 번호 순서 */
	private static final String[] NAMES = {"hex_strike", "hex_resonance", "hex_pin_eye", "hex_pin_heart",
			"hex_pin_legs", "hex_pin_throat", "hex_tune", "hex_finish"};
	/** HexAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {800, 1100, 700, 700, 700, 700, 800, 3600};
	/** 기본 키: 눈 Z, 심장 R, 다리 V, 목 G, 조율 B, 해방 H (설정 > 조작에서 바꿀 수 있다) */
	private static final int[] DEFAULT_KEYS = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_G,
			GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_H};
	private static final KeyBinding[] KEYS = new KeyBinding[HexSkills.SKILLS];

	/**
	 * 1인칭 자세 하나: 시각, 인형의 이동(x, y, z)과 회전(pitch, yaw, roll),
	 * 압정 손의 위치(x, y, z), 팔 각도(pitch, yaw), 압정 각도(pitch, yaw). 오른손잡이 기준.
	 */
	private static final float[] REST = key(0.0F, 0, 0, 0, 0, 0, 0, 0.42F, -0.36F, -0.72F, 62, 28, 8, 55);
	private static final float[][][] POSES = poses();

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSwing = -1000;
	private static HexStatePayload state;
	/** state 를 받은 뒤 흐른 틱 */
	private static int stateAge;
	private static ItemStack tack;
	private static final PoseBlender BLENDER = new PoseBlender();

	private HexDollClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(IDLE, 1031, player -> new ModifierLayer<>());
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1032, player -> new ModifierLayer<>());
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new HexDollFeatureRenderer(playerRenderer));
			}
		});
		for (int i = 0; i < KEYS.length; i++) {
			KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fryingpan.hex_" + HexSkills.NAMES[i],
					InputUtil.Type.KEYSYM, DEFAULT_KEYS[i], "category.fryingpan.hex"));
		}
		ClientPlayNetworking.registerGlobalReceiver(HexDollAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(HexStatePayload.ID, (payload, context) -> {
			state = payload;
			stateAge = 0;
		});
		ClientTickEvents.START_CLIENT_TICK.register(HexDollClient::keys);
		ClientTickEvents.END_CLIENT_TICK.register(HexDollClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
			state = null;
		});
		ClientPreAttackCallback.EVENT.register(HexDollClient::onAttackKey);
		HudRenderCallback.EVENT.register((context, tickCounter) -> hud(context));
	}

	/** 전설 무기 공용 키 슬롯 i 번의 현재 키 이름 (연옥의 식칼 화면 표시용) */
	static Text keyLabel(int i) {
		return KEYS[i].getBoundKeyLocalizedText();
	}

	static ItemStack tack() {
		if (tack == null) {
			tack = new ItemStack(KitchenMaterials.BLACK_IRON_TACK);
		}
		return tack;
	}

	/** 좌클릭(꾹 눌러도)은 헥스 링크 스트라이크 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.HEX_DOLL) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= HexDollConfig.INTERVAL)
				&& ClientPlayNetworking.canSend(HexSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(HexSwingPayload.INSTANCE);
		}
		return true;
	}

	/** 전용 키: 인형을 들고 있을 때만 서버에 알린다. 눌림은 언제나 비워서 나중에 몰려 나가지 않게 한다. */
	private static void keys(MinecraftClient client) {
		boolean holds = client.player != null && client.currentScreen == null && !client.player.isSpectator()
				&& (client.player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)
						|| client.player.getMainHandStack().isOf(FryingPanMod.PURGATORY_CLEAVER)
						|| client.player.getMainHandStack().isOf(FryingPanMod.GLUTTONY_SILVERWARE)
						|| client.player.getMainHandStack().isOf(FryingPanMod.HOURGLASS_RUIN)
						|| client.player.getMainHandStack().isOf(FryingPanMod.BANQUET_HARVESTER)
						|| client.player.getMainHandStack().isOf(FryingPanMod.TWIN_CARVERS)
						|| client.player.getMainHandStack().isOf(FryingPanMod.REVOLVING_SCYTHE)
						|| client.player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER));
		for (int i = 0; i < KEYS.length; i++) {
			boolean pressed = false;
			while (KEYS[i].wasPressed()) {
				pressed = true;
			}
			if (pressed && holds && ClientPlayNetworking.canSend(HexSkillPayload.ID)) {
				ClientPlayNetworking.send(new HexSkillPayload(i));
			}
		}
	}

	/** 매 틱: 들고 있는 동안의 자세 */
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
				idle.setAnimation(animation(player, FryingPanMod.id("hex_idle")));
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
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * 0.6F * MathHelper.RADIANS_PER_DEGREE;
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

	static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isInSwimmingPose()
				&& player.getOffHandStack().isEmpty() // 두 손을 쓴다.
				&& player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL);
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < HexAnim.STRIKE || anim > HexAnim.CANCEL) {
			return;
		}
		Entity entity = client.world.getEntityById(entityId);
		if (anim == HexAnim.CANCEL) {
			PLAYS.remove(entityId);
			if (entity instanceof AbstractClientPlayerEntity player && layer(player, ACTION) != null) {
				layer(player, ACTION).setAnimation(null);
			}
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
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

	// ------------------------------------------------------------ 1인칭: 왼손의 인형, 오른손의 압정

	public static void renderFirstPerson(AbstractClientPlayerEntity player, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light) {
		HeldItemRenderer renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer();
		ItemStack stack = player.getMainHandStack();
		boolean rightArm = player.getMainArm() == Arm.RIGHT;
		int side = rightArm ? 1 : -1;
		Play play = get(player.getId());
		float t = play == null ? 0.0F : MathHelper.clamp(play.progress(), 0.0F, 1.0F);
		float[] p = BLENDER.update(stack.getItem(), play, pose(play, t), Util.getMeasuringTimeMs());
		float time = (Util.getMeasuringTimeMs() % 100000L) / 1000.0F;
		float breathe = MathHelper.sin(time * 2.1F) * 0.008F;
		// 의식 중에는 인형이 떨린다.
		float shake = play != null && play.anim() == HexAnim.FINISH && t > 0.2F && t < 0.86F
				? MathHelper.sin(time * 90.0F) * 0.008F : 0.0F;

		float dollX = -0.36F + p[1] + shake;
		float dollY = -0.30F + p[2] + breathe + shake * 0.6F;
		float dollZ = -0.85F + p[3];

		matrices.push();
		matrices.translate(0.0F, -0.6F * equipProgress, 0.0F);
		boolean visible = !player.isInvisible();
		if (visible) {
			arm(player, matrices, vertexConsumers, light, !rightArm, side * (dollX - 0.15F), dollY - 0.11F,
					dollZ + 0.02F, 58.0F, -side * 40.0F);
		}
		matrices.push();
		matrices.translate(side * dollX, dollY, dollZ);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * p[5]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * p[6]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p[4]));
		matrices.scale(0.8F, 0.8F, 0.8F);
		renderer.renderItem(player, stack, rightArm ? ModelTransformationMode.FIRST_PERSON_LEFT_HAND
				: ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, rightArm, matrices, vertexConsumers, light);
		matrices.pop();

		float handY = p[8] - breathe;
		if (visible) {
			arm(player, matrices, vertexConsumers, light, rightArm, side * p[7], handY, p[9], p[10], side * p[11]);
		}
		matrices.push();
		matrices.translate(side * p[7], handY + 0.02F, p[9] - 0.02F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * p[13]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p[12]));
		matrices.scale(0.35F, 0.35F, 0.35F);
		renderer.renderItem(player, tack(), ModelTransformationMode.NONE, false, matrices, vertexConsumers, light);
		matrices.pop();
		matrices.pop();
	}

	/** 키프레임 사이를 부드럽게 잇는다. (0번 칸은 시간) */
	private static float[] pose(Play play, float t) {
		float[] pose = REST.clone();
		if (play != null) {
			float[] values = new float[REST.length - 1];
			Keyframes.sample(POSES[play.anim()], t, values);
			System.arraycopy(values, 0, pose, 1, values.length);
		}
		return pose;
	}

	private static float[] key(float time, float dx, float dy, float dz, float pitch, float yaw, float roll, float hx,
			float hy, float hz, float armPitch, float armYaw, float pinPitch, float pinYaw) {
		return new float[] {time, dx, dy, dz, pitch, yaw, roll, hx, hy, hz, armPitch, armYaw, pinPitch, pinYaw};
	}

	private static float[] rest(float time) {
		float[] pose = REST.clone();
		pose[0] = time;
		return pose;
	}

	/** 압정 꽂기: (x, y) 는 박히는 자리, (wx, wy, wz) 는 뽑아 드는 거리 */
	private static float[][] stab(float x, float y, float wx, float wy, float wz) {
		return new float[][] {rest(0.0F),
				key(0.22F, 0.12F, 0.02F, 0, 0, 0, 0, x + wx, y + wy, -0.69F + wz, 62, 30, 6, 45),
				key(0.34F, 0.12F, 0.02F, 0, 0, 0, 0, x + wx * 1.1F, y + wy * 1.1F, -0.69F + wz * 1.1F, 62, 30, 6, 45),
				key(0.43F, 0.09F, 0.01F, -0.03F, -9, -6, 8, x - 0.02F, y, -0.71F, 60, 50, 0, 45),
				key(0.52F, 0.12F, 0.02F, 0, 0, 0, 0, x, y, -0.69F, 60, 50, 0, 45),
				key(0.70F, 0.12F, 0.02F, 0, 0, 0, 0, x, y, -0.69F, 60, 50, 0, 45),
				rest(1.0F)};
	}

	private static float[][][] poses() {
		// 좌클릭: 오른손의 압정을 뒤로 뺐다가 인형 배에 콕 찔러 넣고, 한 번 비튼 뒤 뽑는다.
		// 찔리는 순간(0.375)은 서버의 타격 시점(6틱 / 16틱)과 같다.
		float[][] strike = {rest(0.0F),
				key(0.20F, 0.14F, 0.03F, 0, 2, 4, -3, 0.18F, -0.08F, -0.60F, 62, 34, 4, 45),
				key(0.28F, 0.14F, 0.03F, 0, 3, 5, -4, 0.22F, -0.07F, -0.58F, 63, 32, 6, 45),
				key(0.375F, 0.09F, 0.00F, -0.06F, -12, -9, 11, -0.17F, -0.15F, -0.72F, 60, 52, -2, 45),
				key(0.50F, 0.11F, 0.01F, -0.03F, -5, -4, 5, -0.15F, -0.16F, -0.71F, 61, 51, 10, 38),
				key(0.62F, 0.12F, 0.02F, -0.01F, -1, -1, 1, -0.13F, -0.15F, -0.70F, 60, 50, 4, 45),
				key(0.80F, 0.07F, 0.01F, 0, 0, 0, 0, 0.24F, -0.22F, -0.68F, 61, 44, 7, 50),
				rest(1.0F)};
		float[][] resonance = {rest(0.0F),
				key(0.25F, 0.30F, 0.28F, -0.05F, 15, 0, 0, 0.30F, 0.00F, -0.74F, 80, 24, 40, 45),
				key(0.40F, 0.34F, 0.33F, -0.02F, 22, 0, 0, 0.30F, 0.05F, -0.74F, 84, 24, 46, 45),
				key(0.50F, 0.30F, 0.03F, -0.22F, -18, 0, 0, 0.22F, -0.16F, -0.90F, 60, 36, 0, 55),
				key(0.70F, 0.30F, 0.04F, -0.18F, -12, 0, 0, 0.24F, -0.18F, -0.86F, 60, 36, 0, 55),
				rest(1.0F)};
		float[][] tune = {rest(0.0F),
				key(0.30F, 0.12F, 0.02F, 0, 0, 0, 0, -0.10F, -0.17F, -0.69F, 60, 50, 0, 45),
				key(0.55F, 0.10F, 0.04F, 0, 6, 8, -8, 0.34F, 0.08F, -0.66F, 76, 30, -30, 30),
				key(0.75F, 0.12F, 0.03F, 0, 2, 0, 0, 0.33F, 0.06F, -0.66F, 74, 30, -24, 34),
				rest(1.0F)};
		List<float[]> finish = new ArrayList<>();
		finish.add(rest(0.0F));
		finish.add(key(0.12F, 0.28F, 0.18F, 0, 8, 0, 0, 0.32F, -0.06F, -0.74F, 74, 30, 20, 50));
		finish.add(key(0.25F, 0.36F, 0.28F, -0.02F, 14, 0, 0, 0.38F, 0.14F, -0.70F, 86, 28, 45, 45));
		int[] pulses = {20, 28, 36, 44, 52};
		for (int i = 0; i < pulses.length; i++) { // 파동마다 한 번씩 내리꽂는다.
			float roll = i % 2 == 0 ? 8.0F : -8.0F;
			finish.add(key((pulses[i] + 1) / 72.0F, 0.34F, 0.24F, -0.05F, 0, 0, roll, 0.10F, -0.01F, -0.71F, 66, 50, 0,
					45));
			finish.add(key((pulses[i] + 5.5F) / 72.0F, 0.36F, 0.28F, -0.02F, 14, 0, 0, 0.40F, 0.16F, -0.68F, 86, 28,
					45, 45));
		}
		finish.add(key(59.0F / 72.0F, 0.37F, 0.31F, 0, 18, 0, 0, 0.48F, 0.28F, -0.62F, 96, 25, 60, 40));
		finish.add(key(61.0F / 72.0F, 0.34F, 0.19F, -0.16F, -16, 0, 0, 0.09F, -0.06F, -0.82F, 62, 52, -6, 45));
		finish.add(key(66.0F / 72.0F, 0.35F, 0.19F, -0.14F, -12, 0, 0, 0.10F, -0.06F, -0.80F, 62, 52, -4, 45));
		finish.add(rest(1.0F));
		return new float[][][] {strike, resonance,
				stab(-0.12F, -0.08F, 0.28F, 0.16F, 0.10F), // 눈
				stab(-0.12F, -0.18F, 0.36F, 0.02F, 0.16F), // 심장
				stab(-0.08F, -0.32F, 0.28F, 0.28F, 0.08F), // 다리
				stab(-0.12F, -0.13F, 0.44F, -0.02F, 0.04F), // 목
				tune, finish.toArray(new float[0][])};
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

	// ------------------------------------------------------------ 화면 표시

	/** 화면 오른쪽 아래: 결속 대상과 저주 중첩, 전용 키 6개의 상태 */
	private static void hud(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (state == null || client.player == null || client.world == null || client.options.hudHidden
				|| client.player.isSpectator() || !client.player.getMainHandStack().isOf(FryingPanMod.HEX_DOLL)
				|| state.cooldowns().size() < HexSkills.SKILLS) {
			return;
		}
		Text[] labels = new Text[HexSkills.SKILLS];
		int width = 96;
		for (int i = 0; i < labels.length; i++) {
			labels[i] = Text.literal("[").append(KEYS[i].getBoundKeyLocalizedText()).append("] ")
					.append(Text.translatable("hud.fryingpan.hex_" + HexSkills.NAMES[i]));
			width = Math.max(width, client.textRenderer.getWidth(labels[i]) + 34);
		}
		Entity target = state.target() < 0 ? null : client.world.getEntityById(state.target());
		Text title = state.target() < 0 ? Text.translatable("hud.fryingpan.hex_unbound")
				: Text.translatable("hud.fryingpan.hex_bound",
						target == null ? Text.literal("?") : target.getName(), state.stacks());
		int right = context.getScaledWindowWidth() - 3;
		int bottom = context.getScaledWindowHeight() - 26; // F 표시 줄보다 위
		int top = bottom - 11 * HexSkills.SKILLS;
		int x = right - width;
		for (int i = 0; i < labels.length; i++) {
			int y = top + i * 11;
			int left = state.cooldowns().get(i) - stateAge;
			boolean pinned = i < 4 && (state.pins() & 1 << i) != 0;
			context.fill(x, y, right, y + 10, 0x90100618);
			context.fill(x, y, x + 2, y + 10, pinned ? 0xFFE01822 : left > 0 ? 0xFF5A4A66 : 0xFFB066FF);
			context.drawTextWithShadow(client.textRenderer, labels[i], x + 5, y + 1,
					left > 0 ? 0xFF8F8598 : pinned ? 0xFFFF8F86 : 0xFFF0E6FF);
			if (left > 0) {
				String seconds = Integer.toString((left + 19) / 20);
				context.drawTextWithShadow(client.textRenderer, seconds,
						right - 3 - client.textRenderer.getWidth(seconds), y + 1, 0xFFFFA24A);
			} else if (pinned) {
				context.fill(right - 8, y + 3, right - 4, y + 7, 0xFFE01822);
			}
		}
		int titleWidth = Math.max(width, client.textRenderer.getWidth(title) + 8);
		context.fill(right - titleWidth, top - 16, right, top - 2, 0xB0200C2E);
		context.fill(right - titleWidth, top - 4, right - titleWidth + titleWidth * state.stacks()
				/ HexDollConfig.MAX_STACKS, top - 2, 0xFFB066FF);
		context.drawTextWithShadow(client.textRenderer, title, right - titleWidth + 4, top - 14,
				state.target() < 0 ? 0xFF9A8AA8 : 0xFFFFD36A);
	}
}
