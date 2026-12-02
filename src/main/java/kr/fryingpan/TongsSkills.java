package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import kr.fryingpan.mixin.FloatingTicksAccessor;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 집게의 집기, 뒤집기(웰던), 포획과 패대기·던지기·탈출 */
public final class TongsSkills {
	public static final Identifier HOLD_ID = FryingPanMod.id("tongs_held");

	/** 붙잡는 한 번의 상황 */
	private static final class Grab {
		PlayerEntity caster;
		LivingEntity target;
		ServerWorld world;
		ItemStack tongs;
		int start;
		int end;
		float escape;
		int lastStruggle = -100;
		boolean burning;   // 잡을 때 불이 붙어 있었는지 (던질 때 웰던)
	}

	private static final class Timers {
		PlayerEntity player;
		int closedUntil;
		int flipReadyAt;
		int grabReadyAt;
	}

	/** 잡은 플레이어의 UUID → 상황 */
	private static final Map<UUID, Grab> GRABS = new HashMap<>();
	private static final Map<UUID, Timers> TIMERS = new HashMap<>();
	/** 방금 풀려나서 잠시 잡히지 않는 대상 */
	private static final Map<UUID, Integer> IMMUNE = new HashMap<>();

	private enum End { TIMEOUT, DROP, ESCAPE, SLAM, THROW }

	private TongsSkills() {
	}

	/** 잡힌 대상의 행동을 막아야 하므로, 다른 무기보다 먼저 등록한다. */
	static void register() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClient) {
				return ActionResult.PASS;
			}
			if (isHeld(player)) {
				return ActionResult.FAIL;
			}
			if (isHolding(player)) {
				slam(player);
				return ActionResult.FAIL;
			}
			return ActionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, world, hand) ->
				!world.isClient && isHeld(player) ? ActionResult.FAIL : ActionResult.PASS);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
				world.isClient ? ActionResult.PASS : interact(player, hand));
		UseBlockCallback.EVENT.register((player, world, hand, hit) ->
				world.isClient ? ActionResult.PASS : interact(player, hand));
		// 잡힌 대상은 누구에게도 피해를 줄 수 없다. (화살 같은 것도)
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.getAttacker() instanceof LivingEntity attacker && isHeld(attacker)));
		ServerTickEvents.END_SERVER_TICK.register(TongsSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Grab grab : new ArrayList<>(GRABS.values())) {
				release(grab, End.DROP);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			GRABS.clear();
			TIMERS.clear();
			IMMUNE.clear();
		});
	}

	private static ActionResult interact(PlayerEntity player, Hand hand) {
		if (isHeld(player)) {
			return ActionResult.FAIL;
		}
		if (hand == Hand.MAIN_HAND && isHolding(player) && player.getWorld() instanceof ServerWorld world) {
			rightClick(world, player);
			return ActionResult.SUCCESS;
		}
		return ActionResult.PASS;
	}

	public static boolean isHeld(LivingEntity entity) {
		return grabOn(entity) != null;
	}

	static boolean isHolding(PlayerEntity player) {
		Grab grab = GRABS.get(player.getUuid());
		return grab != null && grab.caster == player;
	}

	private static Grab grabOn(LivingEntity target) {
		for (Grab grab : GRABS.values()) {
			if (grab.target == target) {
				return grab;
			}
		}
		return null;
	}

	private static Timers timers(PlayerEntity player) {
		Timers timers = TIMERS.get(player.getUuid());
		if (timers == null || timers.player != player) {
			timers = new Timers();
			timers.player = player;
			timers.grabReadyAt = SkillCooldowns.readyAt(player, FryingPanMod.KITCHEN_TONGS);
			TIMERS.put(player.getUuid(), timers);
		}
		return timers;
	}

	static boolean wantsClosed(PlayerEntity player) {
		Timers timers = TIMERS.get(player.getUuid());
		return isHolding(player) || (timers != null && timers.player == player && player.getServer() != null
				&& player.getServer().getTicks() < timers.closedUntil);
	}

	// ---- 좌클릭 ----

	static void pinch(ServerWorld world, PlayerEntity player, LivingEntity target) {
		timers(player).closedUntil = world.getServer().getTicks() + TongsConfig.CLOSE_LINGER;
		if (target.isAlive()) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, TongsConfig.STUN_TICKS, 6));
		}
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.25, 0.3, 0.25, 0.3);
		clang(world, player, 1.0F);
	}

	// ---- 우클릭 ----

	static void rightClick(ServerWorld world, PlayerEntity player) {
		if (isHeld(player)) {
			return;
		}
		if (isHolding(player)) {
			throwHeld(player);
			return;
		}
		ItemStack tongs = player.getMainHandStack();
		Timers timers = timers(player);
		int now = world.getServer().getTicks();
		if (!tongs.isOf(FryingPanMod.KITCHEN_TONGS) || now < timers.flipReadyAt) {
			return;
		}
		double range = TongsConfig.FLIP_RANGE
				+ TongsConfig.LONG_REACH * KitchenEnchants.level(tongs, KitchenEnchants.LONG_TONGS);
		LivingEntity target = pick(world, player, range, false);
		animate(player, TongsAnimPayload.FLIP);
		play(world, player, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 1.4F);
		if (target == null) {
			timers.flipReadyAt = now + 10;
			return;
		}
		timers.flipReadyAt = now + TongsConfig.FLIP_COOLDOWN;
		player.getItemCooldownManager().set(tongs, TongsConfig.FLIP_COOLDOWN);

		boolean wellDone = target.isOnFire();
		if (!target.isFireImmune()) {
			target.setOnFireFor(TongsConfig.FLIP_BURN_SECONDS); // 잡히는 순간 구워지도록 피해보다 먼저
		}
		Vec3d away = horizontal(target.getPos().subtract(player.getPos()), player.getYaw());
		target.timeUntilRegen = 0;
		if (Strikes.hit(world, player, tongs, target, TongsConfig.FLIP_DAMAGE)) {
			double weight = 1.0 - target.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE);
			target.setVelocity(away.x * TongsConfig.FLIP_BACK * weight, TongsConfig.FLIP_UP * weight,
					away.z * TongsConfig.FLIP_BACK * weight);
			target.velocityModified = true;
		}
		clang(world, player, 0.8F);
		if (wellDone) {
			wellDone(world, player, tongs, target);
		}
	}

	/** 불붙은 대상이 "웰던" 으로 터진다. 블록은 부서지지 않는다. */
	private static void wellDone(ServerWorld world, PlayerEntity player, ItemStack tongs, LivingEntity main) {
		int level = KitchenEnchants.level(tongs, KitchenEnchants.WELL_DONE);
		double radius = TongsConfig.WELL_DONE_RADIUS + TongsConfig.MASTER_RADIUS * level;
		float bonus = TongsConfig.MASTER_DAMAGE * level;
		Vec3d at = main.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 70, 0.2, 0.2, 0.2, 0.25);
		world.spawnParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 14, 0.4, 0.4, 0.4, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.8);
		world.playSound(null, at.x, at.y, at.z,
				SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.9F, 1.4F);
		player.sendMessage(Text.translatable("message.fryingpan.well_done")
				.formatted(Formatting.GOLD, Formatting.BOLD), true);

		if (main.isAlive()) {
			main.timeUntilRegen = 0;
			Vec3d velocity = main.getVelocity();
			if (Strikes.hit(world, player, tongs, main, TongsConfig.WELL_DONE_DAMAGE + bonus)) {
				main.setVelocity(velocity); // 날아가던 방향은 그대로
				main.velocityModified = true;
			}
		}
		Box area = new Box(at, at).expand(radius);
		for (LivingEntity other : Targets.find(world, player, area, false)) {
			if (other == main || other.getBoundingBox().getCenter().distanceTo(at) > radius + other.getWidth() / 2.0
					|| !main.canSee(other) || (other instanceof PlayerEntity p && !player.shouldDamagePlayer(p))) {
				continue;
			}
			if (!other.isFireImmune()) {
				other.setOnFireFor(TongsConfig.FLIP_BURN_SECONDS);
			}
			Strikes.hit(world, player, tongs, other, TongsConfig.WELL_DONE_SPLASH + bonus);
		}
	}

	/** 바라보는 방향에서 가장 알맞은 대상 하나 */
	private static LivingEntity pick(ServerWorld world, PlayerEntity player, double range, boolean forGrab) {
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity target : Targets.find(world, player, new Box(eye, eye).expand(range + 2.0), true)) {
			Box box = target.getBoundingBox();
			Vec3d closest = new Vec3d(Math.max(box.minX, Math.min(eye.x, box.maxX)),
					Math.max(box.minY, Math.min(eye.y, box.maxY)), Math.max(box.minZ, Math.min(eye.z, box.maxZ)));
			if (closest.distanceTo(eye) > range
					|| (target instanceof PlayerEntity other && !player.shouldDamagePlayer(other))
					|| (forGrab && !canGrab(world, target))) {
				continue;
			}
			boolean aimed = box.expand(0.3).raycast(eye, eye.add(look.multiply(range + 1.0))).isPresent();
			Vec3d to = box.getCenter().subtract(eye).normalize();
			double dot = to.dotProduct(look);
			if (!aimed && dot < Math.cos(Math.toRadians(45.0))) {
				continue;
			}
			double score = (aimed ? 0.0 : 10.0 + (1.0 - dot) * 10.0) + closest.distanceTo(eye);
			if (score < bestScore) {
				best = target;
				bestScore = score;
			}
		}
		return best;
	}

	private static boolean canGrab(ServerWorld world, LivingEntity target) {
		EntityType<?> type = target.getType();
		return type != EntityType.WITHER && type != EntityType.ENDER_DRAGON && type != EntityType.WARDEN
				&& type != EntityType.ELDER_GUARDIAN && type != KitchenBoss.MAD_CHEF && !isHeld(target)
				&& IMMUNE.getOrDefault(target.getUuid(), 0) <= world.getServer().getTicks();
	}

	// ---- F ----

	static void tryGrab(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| isHeld(player)) {
			return;
		}
		if (isHolding(player)) {
			release(GRABS.get(player.getUuid()), End.DROP); // 한 번 더 누르면 내려놓기
			return;
		}
		ItemStack tongs = player.getMainHandStack();
		if (!tongs.isOf(FryingPanMod.KITCHEN_TONGS)) {
			return;
		}
		Timers timers = timers(player);
		int now = world.getServer().getTicks();
		if (now < timers.grabReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.grab_wait",
					(timers.grabReadyAt - now + 19) / 20).formatted(Formatting.RED), true);
			return;
		}
		double range = TongsConfig.GRAB_RANGE
				+ TongsConfig.LONG_REACH * KitchenEnchants.level(tongs, KitchenEnchants.LONG_TONGS);
		LivingEntity target = pick(world, player, range, true);
		if (target == null) {
			player.sendMessage(Text.translatable("message.fryingpan.grab_none").formatted(Formatting.GRAY), true);
			return;
		}
		// 잡힌 쪽이 누군가를 잡고 있었다면 놓치게 한다.
		if (target instanceof PlayerEntity other && isHolding(other)) {
			release(GRABS.get(other.getUuid()), End.DROP);
		}
		Grab grab = new Grab();
		grab.caster = player;
		grab.target = target;
		grab.world = world;
		grab.tongs = tongs;
		grab.start = now;
		grab.end = now + TongsConfig.GRAB_TICKS
				+ TongsConfig.GRIP_TICKS * KitchenEnchants.level(tongs, KitchenEnchants.FIRM_GRIP);
		grab.burning = target.isOnFire();
		GRABS.put(player.getUuid(), grab);

		target.stopRiding();
		target.stopUsingItem();
		hold(target, EntityAttributes.MOVEMENT_SPEED, true);
		hold(target, EntityAttributes.JUMP_STRENGTH, true);
		hold(target, EntityAttributes.GRAVITY, true);
		// 잡는 동안 오른쪽 클릭(던지기)이 막히지 않게 뒤집기 쿨타임 표시는 잠시 치운다.
		player.getItemCooldownManager().remove(player.getItemCooldownManager().getGroup(tongs));
		ModelFlag.set(tongs, true);
		drag(grab);
		sendState(grab, now);
		KitchenMotion.send(player, KitchenMotion.TONGS_GRAB);
		clang(world, player, 0.7F);
		play(world, player, SoundEvents.BLOCK_CHAIN_PLACE, 1.0F, 0.8F);
		player.sendMessage(Text.translatable("message.fryingpan.grabbed", target.getDisplayName())
				.formatted(Formatting.GREEN), true);
	}

	private static void hold(LivingEntity target, RegistryEntry<EntityAttribute> attribute, boolean on) {
		EntityAttributeInstance instance = target.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		instance.removeModifier(HOLD_ID);
		if (on) {
			instance.addTemporaryModifier(new EntityAttributeModifier(HOLD_ID, -1.0,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** 대상을 시선 앞으로 옮긴다. 벽 속에는 넣지 않는다. */
	private static void drag(Grab grab) {
		LivingEntity target = grab.target;
		Vec3d spot = holdSpot(grab);
		target.fallDistance = 0.0F;
		target.setVelocity(Vec3d.ZERO);
		if (target instanceof CreeperEntity creeper) {
			creeper.setFuseSpeed(-1);
		}
		if (target instanceof ServerPlayerEntity player) {
			((FloatingTicksAccessor) player.networkHandler).fryingpan$setFloatingTicks(0);
			if (spot != null && player.getPos().squaredDistanceTo(spot) > 0.0025) {
				// 보는 방향은 본인 것을 그대로 두고 위치만 옮긴다.
				player.networkHandler.requestTeleport(
						new net.minecraft.entity.player.PlayerPosition(spot, Vec3d.ZERO, 0.0F, 0.0F), PositionFlag.ROT);
			}
		} else if (spot != null) {
			target.requestTeleport(spot.x, spot.y, spot.z);
		}
	}

	private static Vec3d holdSpot(Grab grab) {
		LivingEntity target = grab.target;
		Vec3d eye = grab.caster.getEyePos();
		Vec3d look = grab.caster.getRotationVector();
		for (double distance = TongsConfig.GRAB_DISTANCE; distance > 0.7; distance -= 0.3) {
			Vec3d point = eye.add(look.multiply(distance));
			for (double lift = 0.0; lift <= 1.5; lift += 0.25) {
				Vec3d feet = point.add(0.0, lift - target.getHeight() * 0.5, 0.0);
				Box box = target.getDimensions(target.getPose()).getBoxAt(feet).contract(1.0E-4);
				if (grab.world.isSpaceEmpty(target, box)
						&& grab.world.raycast(new RaycastContext(eye, box.getCenter(),
								RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, grab.caster))
								.getType() == HitResult.Type.MISS) {
					return feet;
				}
			}
		}
		return null; // 자리가 없으면 그대로 둔다
	}

	/** 잡힌 쪽이 점프 키를 눌렀다. */
	static void struggle(LivingEntity held) {
		Grab grab = grabOn(held);
		if (grab == null) {
			return;
		}
		int now = grab.world.getServer().getTicks();
		if (now - grab.lastStruggle < TongsConfig.STRUGGLE_INTERVAL) {
			return;
		}
		grab.lastStruggle = now;
		grab.escape += TongsConfig.STRUGGLE_GAIN
				- TongsConfig.GRIP_RESIST * KitchenEnchants.level(grab.tongs, KitchenEnchants.FIRM_GRIP);
		if (grab.escape >= 100.0F) {
			release(grab, End.ESCAPE);
		} else {
			sendState(grab, now);
		}
	}

	/** 잡은 채 좌클릭: 바닥에 패대기 */
	static void slam(PlayerEntity player) {
		if (!isHolding(player)) {
			return;
		}
		Grab grab = GRABS.get(player.getUuid());
		LivingEntity target = grab.target;
		ServerWorld world = grab.world;
		release(grab, End.SLAM);
		animate(player, TongsAnimPayload.SLAM);

		Vec3d from = target.getPos().add(0.0, 0.2, 0.0);
		BlockHitResult ground = world.raycast(new RaycastContext(from, from.add(0.0, -8.0, 0.0),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, target));
		if (ground.getType() != HitResult.Type.MISS) {
			target.requestTeleport(target.getX(), ground.getPos().y, target.getZ());
		}
		float damage = TongsConfig.SLAM_DAMAGE
				+ TongsConfig.POWER_DAMAGE * KitchenEnchants.level(grab.tongs, KitchenEnchants.POWER_THROW);
		target.timeUntilRegen = 0;
		Strikes.hit(world, player, grab.tongs, target, damage);
		target.setVelocity(0.0, -0.1, 0.0);
		target.velocityModified = true;
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 3));

		BlockPos below = BlockPos.ofFloored(target.getX(), target.getY() - 0.2, target.getZ());
		BlockState state = world.getBlockState(below);
		if (!state.isAir()) {
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
					target.getX(), target.getY() + 0.1, target.getZ(), 40, 0.5, 0.1, 0.5, 0.15);
		}
		world.spawnParticles(ParticleTypes.CRIT,
				target.getX(), target.getY() + 0.5, target.getZ(), 20, 0.4, 0.3, 0.4, 0.4);
		play(world, player, SoundEvents.BLOCK_ANVIL_LAND, 0.7F, 0.8F);
	}

	/** 잡은 채 우클릭: 보는 방향으로 던지기 */
	private static void throwHeld(PlayerEntity player) {
		Grab grab = GRABS.get(player.getUuid());
		LivingEntity target = grab.target;
		ServerWorld world = grab.world;
		boolean wellDone = grab.burning || target.isOnFire();
		release(grab, End.THROW);
		animate(player, TongsAnimPayload.THROW);

		int power = KitchenEnchants.level(grab.tongs, KitchenEnchants.POWER_THROW);
		target.timeUntilRegen = 0;
		Strikes.hit(world, player, grab.tongs, target,
				TongsConfig.THROW_DAMAGE + TongsConfig.POWER_DAMAGE * power);
		double speed = TongsConfig.THROW_SPEED * (1.0 + TongsConfig.POWER_SPEED * power);
		double weight = Math.max(0.35, 1.0 - target.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE));
		target.setVelocity(player.getRotationVector().multiply(speed * weight).add(0.0, 0.25, 0.0));
		target.velocityModified = true;
		play(world, player, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.7F);
		if (wellDone) {
			if (!target.isFireImmune()) {
				target.setOnFireFor(TongsConfig.FLIP_BURN_SECONDS);
			}
			wellDone(world, player, grab.tongs, target);
		}
	}

	private static void release(Grab grab, End reason) {
		if (!GRABS.remove(grab.caster.getUuid(), grab)) {
			return;
		}
		LivingEntity target = grab.target;
		PlayerEntity caster = grab.caster;
		int now = grab.world.getServer().getTicks();
		hold(target, EntityAttributes.MOVEMENT_SPEED, false);
		hold(target, EntityAttributes.JUMP_STRENGTH, false);
		hold(target, EntityAttributes.GRAVITY, false);
		target.fallDistance = 0.0F;
		IMMUNE.put(target.getUuid(), now + TongsConfig.IMMUNE_TICKS);
		ModelFlag.set(grab.tongs, false);

		Timers timers = timers(caster);
		timers.grabReadyAt = now + TongsConfig.GRAB_COOLDOWN;
		SkillCooldowns.start(caster, FryingPanMod.KITCHEN_TONGS, TongsConfig.GRAB_COOLDOWN);
		if (reason == End.THROW) {
			timers.flipReadyAt = now + TongsConfig.FLIP_COOLDOWN; // 누르고 있어도 바로 뒤집지 않게
		} else {
			timers.flipReadyAt = Math.max(timers.flipReadyAt, now + 10);
		}
		caster.getItemCooldownManager().set(new ItemStack(FryingPanMod.KITCHEN_TONGS), timers.flipReadyAt - now);

		send(caster, new GrabStatePayload(GrabStatePayload.NONE, 0.0F, 0, 0));
		if (target instanceof PlayerEntity player) {
			send(player, new GrabStatePayload(GrabStatePayload.NONE, 0.0F, 0, 0));
		}
		if (reason == End.ESCAPE) {
			Vec3d away = horizontal(target.getPos().subtract(caster.getPos()), caster.getYaw());
			target.setVelocity(away.x * TongsConfig.ESCAPE_PUSH, 0.35, away.z * TongsConfig.ESCAPE_PUSH);
			target.velocityModified = true;
			caster.sendMessage(Text.translatable("message.fryingpan.escaped_caster").formatted(Formatting.RED), true);
			if (target instanceof PlayerEntity player) {
				player.sendMessage(Text.translatable("message.fryingpan.escaped").formatted(Formatting.GREEN), true);
			}
			play(grab.world, caster, SoundEvents.ENTITY_ITEM_BREAK, 0.8F, 1.3F);
		}
	}

	// ---- 매 틱 ----

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		List<Grab> grabs = new ArrayList<>(GRABS.values());
		for (Grab grab : grabs) {
			PlayerEntity caster = grab.caster;
			LivingEntity target = grab.target;
			if (caster.isRemoved() || !caster.isAlive() || target.isRemoved() || !target.isAlive()
					|| caster.getWorld() != grab.world || target.getWorld() != grab.world
					|| caster.getMainHandStack() != grab.tongs || target.isSpectator()
					|| caster.squaredDistanceTo(target) > 100.0 || now >= grab.end) {
				release(grab, End.TIMEOUT);
				continue;
			}
			drag(grab);
			grab.escape = Math.max(0.0F, grab.escape - TongsConfig.STRUGGLE_DECAY);
			if ((now - grab.start) % 2 == 0) {
				sendState(grab, now);
			}
		}
		TIMERS.values().removeIf(timers -> {
			PlayerEntity player = timers.player;
			if (player.isRemoved() || !player.isAlive()) {
				return true;
			}
			ItemStack held = player.getMainHandStack();
			if (held.isOf(FryingPanMod.KITCHEN_TONGS)) {
				boolean closed = wantsClosed(player);
				if (ModelFlag.isSet(held) != closed) {
					ModelFlag.set(held, closed);
				}
			}
			return !isHolding(player) && now >= timers.closedUntil + 1
					&& now >= timers.flipReadyAt && now >= timers.grabReadyAt;
		});
		IMMUNE.values().removeIf(until -> until <= now);
	}

	private static void sendState(Grab grab, int now) {
		int left = Math.max(0, grab.end - now);
		int total = grab.end - grab.start;
		send(grab.caster, new GrabStatePayload(GrabStatePayload.HOLDING, grab.escape, left, total));
		if (grab.target instanceof PlayerEntity player) {
			send(player, new GrabStatePayload(GrabStatePayload.HELD, grab.escape, left, total));
		}
	}

	private static void send(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity serverPlayer
				&& ServerPlayNetworking.canSend(serverPlayer, payload.getId())) {
			ServerPlayNetworking.send(serverPlayer, payload);
		}
	}

	/** 본인과 주변 플레이어 화면에서 집게 모션을 재생한다. */
	private static void animate(PlayerEntity player, int anim) {
		if (player instanceof ServerPlayerEntity serverPlayer) {
			TongsAnimPayload payload = new TongsAnimPayload(player.getId(), anim);
			send(serverPlayer, payload);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(serverPlayer)) {
				if (viewer != serverPlayer) {
					send(viewer, payload);
				}
			}
		}
	}

	private static Vec3d horizontal(Vec3d direction, float fallbackYaw) {
		Vec3d flat = new Vec3d(direction.x, 0.0, direction.z);
		return flat.lengthSquared() < 1.0E-4 ? Vec3d.fromPolar(0.0F, fallbackYaw) : flat.normalize();
	}

	private static void clang(ServerWorld world, PlayerEntity player, float pitch) {
		play(world, player, SoundEvents.BLOCK_ANVIL_PLACE, 0.25F, 1.5F + pitch * 0.4F);
		play(world, player, SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 0.9F, pitch);
	}

	private static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
