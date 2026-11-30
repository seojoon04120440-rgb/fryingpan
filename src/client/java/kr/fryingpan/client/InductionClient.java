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
import kr.fryingpan.InductionAnim;
import kr.fryingpan.InductionAnimPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 인덕션의 클라이언트 쪽: 1인칭 모션과 3인칭 전신 모션(playerAnimator) */
public final class InductionClient {
	private static final Identifier ACTION = FryingPanMod.id("induction_action");
	/** InductionAnim 번호 순서 */
	private static final String[] NAMES = {"induction_bash", "induction_backhand", "induction_pulse", "induction_ult"};
	private static final int[] DURATION = {380, 380, 520, 950};
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[][][] KEYS = {
			{{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, 0.18F, 0.18F, 0.02F, 10, -30, -28},
					{0.46F, -0.62F, -0.04F, -0.34F, -30, 56, 28}, {0.66F, -0.70F, -0.10F, -0.30F, -34, 62, 34},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{{0.00F, 0, 0, 0, 0, 0, 0}, {0.18F, -0.60F, -0.04F, -0.14F, -10, 52, 34},
					{0.46F, 0.08F, 0.14F, -0.36F, -26, -44, -24}, {0.66F, 0.14F, 0.16F, -0.30F, -26, -50, -30},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, -0.46F, 0.14F, -0.10F, 0, 34, -8},
					{0.36F, -0.46F, 0.12F, -0.42F, -8, 36, -8}, {0.74F, -0.46F, 0.12F, -0.38F, -6, 36, -8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{{0.00F, 0, 0, 0, 0, 0, 0}, {0.30F, -0.36F, 0.38F, -0.30F, 34, 24, 4},
					{0.46F, -0.36F, 0.42F, -0.30F, 42, 24, 4}, {0.56F, -0.44F, -0.30F, -0.34F, -82, 20, 4},
					{0.82F, -0.44F, -0.32F, -0.34F, -84, 20, 4}, {1.00F, 0, 0, 0, 0, 0, 0}}};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static boolean backhand;

	private InductionClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1002, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(InductionAnimPayload.ID,
				(payload, context) -> start(payload.entityId(), payload.anim()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> PLAYS.clear());
	}

	static void swing(ClientPlayerEntity player) {
		start(player.getId(), backhand ? InductionAnim.BACKHAND : InductionAnim.BASH);
		backhand = !backhand;
	}

	private static Play active(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}

	public static boolean isActive(AbstractClientPlayerEntity player) {
		return active(player.getId()) != null;
	}

	public static void applyFirstPerson(AbstractClientPlayerEntity player, int side, MatrixStack matrices) {
		float[] pose = new float[6];
		Play play = active(player.getId());
		if (play != null) {
			float[][] keys = KEYS[play.anim()];
			float t = MathHelper.clamp(play.progress(), 0.0F, 1.0F);
			int i = 0;
			while (i < keys.length - 2 && t >= keys[i + 1][0]) {
				i++;
			}
			float[] a = keys[i];
			float[] b = keys[i + 1];
			float f = MathHelper.clamp((t - a[0]) / Math.max(0.0001F, b[0] - a[0]), 0.0F, 1.0F);
			f = f * f * (3.0F - 2.0F * f);
			for (int k = 0; k < 6; k++) {
				pose[k] = MathHelper.lerp(f, a[k + 1], b[k + 1]);
			}
		}
		matrices.translate(side * (0.56F + pose[0]), -0.52F + pose[1], -0.72F + pose[2]);
		matrices.translate(0.0F, -0.08F, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * pose[4]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * pose[5]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[3]));
		matrices.translate(0.0F, 0.08F, 0.0F);
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(ACTION);
	}

	private static KeyframeAnimation find(String name) {
		return PlayerAnimationRegistry.getAnimation(FryingPanMod.id(name)) instanceof KeyframeAnimation animation
				? animation : null;
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> layer = layer(client);
		return layer != null && layer.isActive();
	}

	private static void start(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < 0 || anim >= NAMES.length) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || layer(player) == null) {
			return;
		}
		boolean moving = !player.isOnGround() || player.limbAnimator.getSpeed() > 0.2F;
		KeyframeAnimation animation = moving && anim != InductionAnim.ULT ? find(NAMES[anim] + "_move") : null;
		if (animation == null) {
			animation = find(NAMES[anim]);
		}
		if (animation == null) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		inner.addModifier(aim(player), 0);
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer(player).replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), inner, true);
	}

	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM && part != PartKey.LEFT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * MathHelper.RADIANS_PER_DEGREE * 0.7F;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, 0.0F, 0.0F), new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}
		};
	}
}
