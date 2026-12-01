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
import kr.fryingpan.MeatHookAnim;
import kr.fryingpan.MeatHookAnimPayload;
import kr.fryingpan.MeatHookChainPayload;
import kr.fryingpan.MeatHookConfig;
import kr.fryingpan.MeatHookItem;
import kr.fryingpan.MeatHookMath;
import kr.fryingpan.MeatHookReelPayload;
import kr.fryingpan.MeatHookSkills;
import kr.fryingpan.MeatHookSwingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** 사슬 고기 갈고리의 클라이언트 쪽: 좌클릭 입력, 모션, 실시간 3D 사슬, 와이어 이동 */
public final class MeatHookClient {
	private static final Identifier ACTION = FryingPanMod.id("hook_action");
	/** MeatHookAnim 번호 순서 */
	private static final String[] NAMES = {"hook_whip", "hook_throw", "hook_yank", "hook_ult"};
	/** MeatHookAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {550, 450, 650, 1100};
	private static final float LINK_SIZE = 0.42F;
	private static final double LINK_STEP = 0.19;

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	/** 서버가 알려 준 사슬 하나. 틱 사이는 이전 지점과 새 지점을 이어 부드럽게 그린다. */
	private static final class Chain {
		int targetId;
		Vec3d previous;
		Vec3d point;
		int life;
		int age;
		boolean red;
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	/** (주인 id, 슬롯) → 사슬 */
	private static final Map<Long, Chain> CHAINS = new HashMap<>();
	private static final ItemStack[] PARTS = new ItemStack[5];
	private static Vec3d anchor;
	private static int reelAge;
	private static int stuck;
	private static Vec3d reelLast;
	private static int lastSwing = -1000;

	private MeatHookClient() {
	}

	static void register() {
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION, 1017, player -> new ModifierLayer<>());
		ClientPlayNetworking.registerGlobalReceiver(MeatHookAnimPayload.ID,
				(payload, context) -> play(payload.entityId(), payload.anim()));
		ClientPlayNetworking.registerGlobalReceiver(MeatHookChainPayload.ID, (payload, context) -> chain(payload));
		ClientPlayNetworking.registerGlobalReceiver(MeatHookReelPayload.ID, (payload, context) -> {
			anchor = payload.active() ? new Vec3d(payload.x(), payload.y(), payload.z()) : null;
			reelAge = 0;
			stuck = 0;
			reelLast = null;
		});
		ClientTickEvents.END_CLIENT_TICK.register(MeatHookClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			CHAINS.clear();
			anchor = null;
			lastSwing = -1000;
		});
		ClientPreAttackCallback.EVENT.register(MeatHookClient::onAttackKey);
		WorldRenderEvents.AFTER_ENTITIES.register(MeatHookClient::render);
	}

	/** 좌클릭(꾹 눌러도)은 사슬 채찍 */
	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		if (!stack.isOf(FryingPanMod.MEAT_HOOK) || player.isSpectator()
				|| (clickCount == 0 && !client.options.attackKey.isPressed())) {
			return false;
		}
		if ((player.age < lastSwing || player.age - lastSwing >= MeatHookSkills.whipInterval(stack))
				&& ClientPlayNetworking.canSend(MeatHookSwingPayload.ID)) {
			lastSwing = player.age;
			ClientPlayNetworking.send(MeatHookSwingPayload.INSTANCE);
		}
		return true;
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
				&& player.getMainHandStack().isOf(FryingPanMod.MEAT_HOOK);
	}

	private static long key(int owner, int slot) {
		return (long) owner << 32 | slot;
	}

	private static void chain(MeatHookChainPayload payload) {
		long key = key(payload.ownerId(), payload.slot());
		if (payload.life() <= 0) {
			CHAINS.remove(key);
			return;
		}
		Vec3d point = new Vec3d(payload.x(), payload.y(), payload.z());
		Chain chain = CHAINS.get(key);
		if (chain == null) {
			chain = new Chain();
			// 새로 던진 사슬은 손에서 뻗어 나간다.
			Entity owner = MinecraftClient.getInstance().world == null ? null
					: MinecraftClient.getInstance().world.getEntityById(payload.ownerId());
			chain.previous = owner == null ? point : owner.getEyePos();
			CHAINS.put(key, chain);
		} else {
			chain.previous = chain.point;
		}
		chain.point = point;
		chain.targetId = payload.targetId();
		chain.life = payload.life();
		chain.age = 0;
		chain.red = payload.red();
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		CHAINS.values().removeIf(chain -> {
			if (++chain.age > chain.life) {
				return true;
			}
			if (chain.age > 1) {
				chain.previous = chain.point;
			}
			return false;
		});
		reel(client.player);
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			ModifierLayer<IAnimation> action = layer(player);
			if (action != null && action.isActive() && !holding(player)) {
				action.setAnimation(null);
				PLAYS.remove(player.getId());
			}
		}
	}

	/** 갈고리가 박힌 지점으로 날아간다. */
	private static void reel(ClientPlayerEntity player) {
		if (anchor == null) {
			return;
		}
		if (player == null || !holding(player) || player.hasVehicle() || player.getAbilities().flying) {
			anchor = null;
			return;
		}
		stuck = reelLast != null && player.getPos().squaredDistanceTo(reelLast) < 0.01 ? stuck + 1 : 0;
		reelLast = player.getPos();
		Vec3d body = player.getPos().add(0.0, 0.9, 0.0);
		if (body.distanceTo(anchor) < MeatHookConfig.REEL_STOP || reelAge >= MeatHookConfig.REEL_LIMIT || stuck >= 8) {
			Vec3d velocity = player.getVelocity();
			// 턱을 넘을 수 있게 살짝 튀어 오른다.
			player.setVelocity(velocity.x * 0.3, Math.max(velocity.y * 0.3, 0.45), velocity.z * 0.3);
			anchor = null;
			return;
		}
		player.setVelocity(MeatHookMath.reel(body, anchor, reelAge, player.isOnGround(), player.horizontalCollision));
		reelAge++;
	}

	private static void play(int entityId, int anim) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || anim < MeatHookAnim.WHIP || anim > MeatHookAnim.ULT) {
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

	private static boolean wired(int ownerId) {
		return CHAINS.containsKey(key(ownerId, 0));
	}

	/** 지금 1인칭 전용 자세를 그려야 하는지 */
	public static boolean isActive(AbstractClientPlayerEntity player) {
		return wired(player.getId()) || get(player.getId()) != null;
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
		if (play != null && play.anim() == MeatHookAnim.WHIP) { // 오른쪽 뒤로 감았다가 왼쪽 앞으로 후려친다.
			float wind = ramp(t, 0.0F, 0.18F) * (1.0F - ramp(t, 0.18F, 0.42F));
			float snap = ramp(t, 0.18F, 0.52F) * (1.0F - ramp(t, 0.68F, 1.0F));
			x = 0.22F * wind - 0.55F * snap;
			y = 0.20F * wind - 0.08F * snap;
			z = 0.12F * wind - 0.28F * snap;
			yaw = -35.0F * wind + 55.0F * snap;
			roll = -25.0F * wind + 40.0F * snap;
			pitch = 20.0F * wind - 28.0F * snap;
		} else if (play != null && play.anim() == MeatHookAnim.THROW) { // 젖혔다가 앞으로 내던진다.
			float wind = ramp(t, 0.0F, 0.15F) * (1.0F - ramp(t, 0.15F, 0.35F));
			float cast = ramp(t, 0.15F, 0.35F);
			x = -0.14F * cast;
			y = 0.22F * wind + 0.06F * cast;
			z = 0.18F * wind - 0.35F * cast;
			pitch = 40.0F * wind - 40.0F * cast;
		} else if (play != null && play.anim() == MeatHookAnim.YANK) { // 몸 쪽으로 힘껏 당긴다.
			float pull = ramp(t, 0.0F, 0.25F) * (1.0F - ramp(t, 0.65F, 1.0F));
			x = -0.10F;
			y = 0.04F - 0.12F * pull;
			z = -0.35F * (1.0F - pull) + 0.22F * pull;
			pitch = -40.0F * (1.0F - pull) + 22.0F * pull;
			roll = MathHelper.sin(t * 45.0F) * 3.0F * pull;
		} else if (play != null && play.anim() == MeatHookAnim.ULT) { // 높이 들었다가 바닥까지 당겨 내린다.
			float lift = ramp(t, 0.0F, 0.22F) * (1.0F - ramp(t, 0.34F, 0.46F));
			float slam = ramp(t, 0.34F, 0.46F) * (1.0F - ramp(t, 0.78F, 1.0F));
			x = -0.30F * lift - 0.30F * slam;
			y = 0.42F * lift - 0.34F * slam;
			z = -0.05F * lift - 0.25F * slam;
			pitch = 45.0F * lift - 62.0F * slam;
		} else if (wired(player.getId())) { // 팽팽한 사슬을 붙들고 있는 자세
			x = -0.12F;
			y = 0.05F + MathHelper.sin((player.age + tickDelta) * 2.2F) * 0.008F;
			z = -0.25F;
			pitch = -30.0F;
		}
		matrices.translate(side * (0.56F + x), -0.52F + y, -0.72F + z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
	}

	// ------------------------------------------------------------ 3D 사슬

	private static ItemStack part(int model) {
		if (PARTS[model] == null) {
			PARTS[model] = MeatHookItem.shape(model);
		}
		return PARTS[model];
	}

	private static void render(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientWorld world = context.world();
		MatrixStack matrices = context.matrixStack();
		VertexConsumerProvider consumers = context.consumers();
		if (matrices == null || consumers == null || world == null || CHAINS.isEmpty() && PLAYS.isEmpty()) {
			return;
		}
		float delta = context.tickCounter().getTickDelta(false);
		Vec3d camera = context.camera().getPos();
		for (Map.Entry<Long, Chain> entry : CHAINS.entrySet()) {
			Entity owner = world.getEntityById((int) (entry.getKey() >> 32));
			if (!(owner instanceof PlayerEntity player)) {
				continue;
			}
			Chain chain = entry.getValue();
			Entity target = chain.targetId < 0 ? null : world.getEntityById(chain.targetId);
			Vec3d end = target != null
					? target.getLerpedPos(delta).add(0.0, target.getHeight() * 0.6, 0.0)
					: chain.previous.lerp(chain.point, delta);
			Vec3d hand = hand(client, player, delta);
			// 팽팽하게 당겨진 사슬은 거의 곧고 미세하게 떨린다.
			double tremble = Math.sin((player.age + delta) * 2.7) * 0.03;
			Vec3d middle = hand.lerp(end, 0.5).add(0.0, tremble, 0.0);
			draw(client, world, matrices, consumers, camera, hand, middle, end, chain.red);
		}
		for (Map.Entry<Integer, Play> entry : PLAYS.entrySet()) {
			Play play = entry.getValue();
			float t = play.progress();
			if (play.anim() != MeatHookAnim.WHIP || t < 0.12F || t > 0.85F
					|| !(world.getEntityById(entry.getKey()) instanceof PlayerEntity player) || !holding(player)) {
				continue;
			}
			whip(client, world, matrices, consumers, camera, player, (t - 0.12F) / 0.73F, delta);
		}
	}

	/** 오른쪽에서 왼쪽으로 늘어났다 되감기는 채찍. 가운데는 끝보다 늦게 따라와 휘어진다. */
	private static void whip(MinecraftClient client, ClientWorld world, MatrixStack matrices,
			VertexConsumerProvider consumers, Vec3d camera, PlayerEntity player, float t, float delta) {
		double angle = MeatHookConfig.WHIP_ANGLE + 12.0;
		float yaw = player.getYaw(delta);
		double reach = (MeatHookConfig.WHIP_RANGE - 0.2) * Math.sqrt(Math.max(0.0, Math.sin(Math.PI * t)));
		double sweep = angle - 2.0 * angle * ramp(t, 0.05F, 0.85F);
		double lag = angle - 2.0 * angle * ramp(t - 0.2F, 0.05F, 0.85F);
		Vec3d eye = player.getLerpedPos(delta).add(0.0, player.getStandingEyeHeight() - 0.45, 0.0);
		Vec3d end = eye.add(Vec3d.fromPolar(player.getPitch(delta) * 0.5F, (float) (yaw + sweep)).multiply(reach));
		Vec3d middle = eye.add(Vec3d.fromPolar(0.0F, (float) (yaw + lag + 8.0)).multiply(reach * 0.65))
				.add(0.0, -0.2, 0.0);
		draw(client, world, matrices, consumers, camera, hand(client, player, delta), middle, end, false);
	}

	/** 사슬이 시작하는 손의 위치 */
	private static Vec3d hand(MinecraftClient client, PlayerEntity player, float delta) {
		boolean right = player.getMainArm() == net.minecraft.util.Arm.RIGHT;
		double side = right ? 1.0 : -1.0;
		if (player == client.player && client.options.getPerspective().isFirstPerson()) {
			Vec3d forward = Vec3d.fromPolar(player.getPitch(delta), player.getYaw(delta));
			Vec3d across = Vec3d.fromPolar(0.0F, player.getYaw(delta) + 90.0F);
			Vec3d up = across.crossProduct(forward);
			return player.getCameraPosVec(delta).add(forward.multiply(0.75)).add(across.multiply(0.34 * side))
					.add(up.multiply(-0.24));
		}
		float yaw = MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);
		return player.getLerpedPos(delta).add(0.0, player.getHeight() * 0.66, 0.0)
				.add(Vec3d.fromPolar(0.0F, yaw + 90.0F).multiply(0.36 * side))
				.add(Vec3d.fromPolar(0.0F, yaw).multiply(0.55));
	}

	/** 2차 곡선을 따라 고리를 하나씩 엇갈려 놓고, 끝에 갈고리를 단다. */
	private static void draw(MinecraftClient client, ClientWorld world, MatrixStack matrices,
			VertexConsumerProvider consumers, Vec3d camera, Vec3d start, Vec3d middle, Vec3d end, boolean red) {
		Vec3d control = middle.multiply(2.0).subtract(start.add(end).multiply(0.5));
		double length = start.distanceTo(middle) + middle.distanceTo(end);
		int links = MathHelper.clamp((int) Math.ceil(length / LINK_STEP), 1, 150);
		Vec3d previous = start;
		Vec3d direction = end.subtract(start);
		for (int i = 1; i <= links; i++) {
			double s = i / (double) links;
			Vec3d at = start.multiply((1 - s) * (1 - s)).add(control.multiply(2 * s * (1 - s))).add(end.multiply(s * s));
			Vec3d step = at.subtract(previous);
			if (step.lengthSquared() > 1.0E-6) {
				direction = step;
				piece(client, world, matrices, consumers, camera, part(red ? MeatHookItem.RED_LINK : MeatHookItem.LINK),
						previous.add(step.multiply(0.5)), direction, i % 2 == 0 ? 90.0F : 0.0F, LINK_SIZE, red);
			}
			previous = at;
		}
		piece(client, world, matrices, consumers, camera, part(red ? MeatHookItem.RED_HEAD : MeatHookItem.HEAD), end,
				direction, 0.0F, 0.75F, red);
	}

	private static void piece(MinecraftClient client, ClientWorld world, MatrixStack matrices,
			VertexConsumerProvider consumers, Vec3d camera, ItemStack stack, Vec3d at, Vec3d direction, float roll,
			float size, boolean bright) {
		Vec3d forward = direction.normalize();
		int light = bright ? LightmapTextureManager.MAX_LIGHT_COORDINATE
				: WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(at));
		matrices.push();
		matrices.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		matrices.multiply(new Quaternionf().rotationTo(0.0F, 0.0F, 1.0F,
				(float) forward.x, (float) forward.y, (float) forward.z));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
		matrices.scale(size, size, size);
		client.getItemRenderer().renderItem(stack, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV,
				matrices, consumers, world, 0);
		matrices.pop();
	}
}
