package kr.fryingpan.client;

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
import kr.fryingpan.ShearAnim;
import kr.fryingpan.ShearAnimPayload;
import kr.fryingpan.ShearProps;
import kr.fryingpan.ShearSkills;
import kr.fryingpan.ShearSnipPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 주방 가위의 클라이언트 쪽: 좌클릭 입력, 전신 모션, 두 날이 따로 벌어졌다 닫히는 1인칭 */
public final class ShearClient {
	private static final Identifier ACTION = FryingPanMod.id("shear_action");
	/** ShearAnim 번호 순서 */
	private static final String[] NAMES = {"shear_snip", "shear_parry", "shear_counter", "shear_finale"};
	/** ShearAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {450, 450, 420, 1600};

	// {진행도, 자세를 잡은 정도, 크기, 날 벌림(도), 가위를 기울인 각도(도)}
	private static final float[][][] KEYS = {
			{ // 교차 2연속 가위질
					{0.00F, 0, 1.0F, 0, 0}, {0.11F, 1, 1.7F, 40, 38}, {0.22F, 1, 1.85F, -5, 38},
					{0.34F, 1, 1.7F, 40, -38}, {0.47F, 1, 1.85F, -5, -38}, {0.70F, 1, 1.6F, -3, -32},
					{1.00F, 0, 1.0F, 0, 0}},
			{ // 싹둑 패링
					{0.00F, 0, 1.0F, 0, 0}, {0.18F, 1, 1.9F, 55, 0}, {0.44F, 1, 2.0F, 60, 0},
					{0.55F, 1, 2.15F, -7, 0}, {0.78F, 1, 1.9F, -6, 0}, {1.00F, 0, 1.0F, 0, 0}},
			{ // 카운터 참격
					{0.00F, 0.6F, 1.8F, 55, 62}, {0.20F, 1, 2.2F, -8, 62}, {0.65F, 1, 2.0F, -8, 70},
					{1.00F, 0, 1.0F, 0, 0}},
			{ // 거대 가위 일섬
					{0.00F, 0, 1.0F, 0, 0}, {0.22F, 1, 2.2F, 52, 0}, {0.58F, 1, 2.45F, 64, 0},
					{0.66F, 1, 2.6F, -9, 0}, {0.84F, 1, 2.4F, -8, 0}, {1.00F, 0, 1.0F, 0, 0}}};

	// models/item/kitchen_shears.json 의 1인칭 표시 값과 같아야 한다.
	private static final float[] ROTATION = {-28, -12, 24};
	private static final float[] TRANSLATION = {0.6F, 2.6F, 0.0F};
	private static final float SCALE = 0.5F;
	private static final float PIVOT_ABOVE_CENTER = 1.0F / 16.0F;

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int lastSnip = -1000;

	private ShearClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1012, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(ShearAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(ShearClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSnip = -1000;
		});
		ClientPreAttackCallback.EVENT.register(ShearClient::onAttackKey);
	}

	/** 좌클릭(꾹 눌러도)은 가위질. 블록을 보고 있으면 캐기도 그대로 된다. */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.KITCHEN_SHEARS) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if (!player.isUsingItem()
				&& (player.age < lastSnip || player.age - lastSnip >= ShearSkills.snipInterval(stack))
				&& ClientPlayNetworking.canSend(ShearSnipPayload.ID)) {
			lastSnip = player.age;
			ClientPlayNetworking.send(ShearSnipPayload.INSTANCE);
		}
		return client.crosshairTarget == null || client.crosshairTarget.getType() != HitResult.Type.BLOCK;
	}

	@SuppressWarnings("unchecked")
	private static ModifierLayer<IAnimation> layer(AbstractClientPlayerEntity player) {
		return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(ACTION);
	}

	private static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !player.isSleeping()
				&& player.getMainHandStack().isOf(FryingPanMod.KITCHEN_SHEARS);
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> layer = layer(player);
			if (layer != null && layer.isActive() && !holding(player)) {
				layer.setAnimation(null);
			}
		}
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < ShearAnim.SNIP || anim > ShearAnim.FINALE) {
			return;
		}
		PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
		Entity entity = client.world.getEntityById(entityId);
		if (!(entity instanceof AbstractClientPlayerEntity player) || !holding(player)) {
			return;
		}
		ModifierLayer<IAnimation> layer = layer(player);
		if (layer == null || !(PlayerAnimationRegistry.getAnimation(FryingPanMod.id(NAMES[anim]))
				instanceof KeyframeAnimation animation)) {
			return;
		}
		ModifierLayer<IAnimation> inner = new ModifierLayer<>();
		inner.addModifier(aim(player), 0);
		inner.setAnimation(new KeyframeAnimationPlayer(animation));
		layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(1, Ease.INOUTSINE), inner, true);
	}

	/** 두 팔이 보는 위아래 방향을 따라가게 한다. */
	private static AdjustmentModifier aim(AbstractClientPlayerEntity player) {
		return new AdjustmentModifier(part -> {
			if (part != PartKey.RIGHT_ARM && part != PartKey.LEFT_ARM) {
				return Optional.empty();
			}
			float pitch = MathHelper.clamp(player.getPitch(), -60.0F, 60.0F) * MathHelper.RADIANS_PER_DEGREE * 0.8F;
			return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(pitch, 0.0F, 0.0F),
					new Vec3f(0.0F, 0.0F, 0.0F)));
		}) {
			@Override
			protected float getFadeIn() {
				return 1.0F;
			}
		};
	}

	public static boolean isPosing(PlayerEntity player) {
		if (!(player instanceof AbstractClientPlayerEntity client)) {
			return false;
		}
		ModifierLayer<IAnimation> layer = layer(client);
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
		return get(player.getId()) != null;
	}

	/** 날 두 짝을 피벗을 중심으로 따로 돌려 그린다. 가위는 화면 가운데로 나오며 커진다. */
	public static void renderFirstPerson(HeldItemRenderer renderer, AbstractClientPlayerEntity player, ItemStack item,
			int side, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		Play play = get(player.getId());
		if (play == null) {
			return;
		}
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
		float weight = MathHelper.lerp(f, a[1], b[1]);
		float size = MathHelper.lerp(f, a[2], b[2]);
		float open = MathHelper.lerp(f, a[3], b[3]);
		float roll = MathHelper.lerp(f, a[4], b[4]);
		float shake = play.anim() == ShearAnim.FINALE && t > 0.25F && t < 0.58F
				? MathHelper.sin(t * 190.0F) * 0.012F : 0.0F;

		float radians = MathHelper.RADIANS_PER_DEGREE;
		Quaternionf display = new Quaternionf().rotationXYZ(ROTATION[0] * radians, side * ROTATION[1] * radians,
				side * ROTATION[2] * radians);
		Vector3f shift = new Vector3f(side * TRANSLATION[0], TRANSLATION[1], TRANSLATION[2]).div(16.0F);
		Vector3f pivot = new Vector3f(0.0F, PIVOT_ABOVE_CENTER * SCALE, 0.0F);
		// 평소의 피벗 위치에서 화면 가운데로
		Vector3f rest = display.transform(new Vector3f(pivot)).add(shift).add(side * 0.56F, -0.52F, -0.72F);
		Vector3f front = new Vector3f(side * 0.14F + shake, -0.30F, -0.95F);
		Vector3f at = rest.lerp(front, weight);
		// 날이 앞쪽 위를 향하고, 기울여서 X 자를 그린다.
		Quaternionf aimed = new Quaternionf().rotationZ(side * roll * radians).rotateX(-52.0F * radians);
		Quaternionf rotation = new Quaternionf(display).slerp(aimed, weight);

		boolean right = side > 0;
		for (int blade : new int[] {ShearProps.HALF_A, ShearProps.HALF_B}) {
			ItemStack half = item.copy();
			half.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) blade), List.of(), List.of(), List.of()));
			float angle = blade == ShearProps.HALF_A ? open : -open;
			matrices.push();
			matrices.translate(at.x, at.y, at.z);
			matrices.multiply(rotation);
			matrices.scale(size, size, size);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
			matrices.translate(-pivot.x, -pivot.y, -pivot.z);
			matrices.multiply(new Quaternionf(display).conjugate());
			matrices.translate(-shift.x, -shift.y, -shift.z);
			renderer.renderItem(player, half, right ? ModelTransformationMode.FIRST_PERSON_RIGHT_HAND
					: ModelTransformationMode.FIRST_PERSON_LEFT_HAND, !right, matrices, vertexConsumers, light);
			matrices.pop();
		}
	}
}
