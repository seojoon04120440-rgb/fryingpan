package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 사슬 채찍, 정육점 표식과 파열, 와이어 그랩(끌어당기기·지형 이동) */
public final class MeatHookSkills {
	static final RegistryKey<DamageType> RUPTURE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hook_rupture"));
	static final ParticleEffect BLOOD = new DustParticleEffect(0xC8141E, 1.2F);
	static final ParticleEffect IRON = new DustParticleEffect(0xB8BEC8, 0.7F);

	private enum Phase {
		NONE, FLYING, PULLING, REELING
	}

	private static final class State {
		PlayerEntity player;
		int swingReadyAt;
		int hitAt = -1;
		int shownUntil;
		ItemStack swingStack;
		int wireReadyAt;
		Phase phase = Phase.NONE;
		ItemStack stack;
		ServerWorld world;
		Vec3d pos;
		Vec3d direction;
		double traveled;
		double range;
		LivingEntity target;
		int age;
		Vec3d last;
		int stuck;
	}

	private record Mark(LivingEntity target, int until) {
	}

	/** 땅에 닿으면 기절시킬 대상 */
	private record Daze(LivingEntity target, int from, int latest, int ticks) {
	}

	/** 낙하 피해를 막아 주는 중인 사람 */
	private static final class Safe {
		PlayerEntity player;
		int until;
		int grounded;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	private static final Map<UUID, Safe> SAFE = new HashMap<>();
	private static final List<Daze> DAZES = new ArrayList<>();

	private MeatHookSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MeatHookSkills::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof PlayerEntity player && source.isIn(DamageTypeTags.IS_FALL) && isFallSafe(player)));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.stack != null) {
					ModelFlag.set(state.stack, false);
				}
				if (state.swingStack != null) {
					ModelFlag.set(state.swingStack, false);
				}
			});
			STATES.clear();
			MARKS.clear();
			SAFE.clear();
			DAZES.clear();
		});
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.MEAT_HOOK);
	}

	static boolean isOut(PlayerEntity player, ItemStack stack) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && (state.phase != Phase.NONE && state.stack == stack
				|| state.shownUntil > 0 && state.swingStack == stack);
	}

	/** 갈고리가 지형에 박혀 날아가는 중인지 */
	static boolean isReeling(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && state.phase == Phase.REELING;
	}

	static boolean isFallSafe(PlayerEntity player) {
		Safe safe = SAFE.get(player.getUuid());
		return safe != null && safe.player == player;
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int whipInterval(ItemStack stack) {
		return MeatHookConfig.WHIP_INTERVAL;
	}

	static boolean boss(LivingEntity target) {
		EntityType<?> type = target.getType();
		return type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN
				|| type == EntityType.ELDER_GUARDIAN || type == KitchenBoss.MAD_CHEF
				|| type == FoodMonsters.type(FoodMonsters.Kind.PUMPKIN);
	}

	/**
	 * delay 틱 뒤, 땅에 닿는 순간 기절시킨다.
	 * (기절한 몹은 AI 가 멈춰 떨어지지 않으므로, 공중에서 걸면 떠 있게 된다. 오래 안 떨어지면 그냥 건다.)
	 */
	static void daze(ServerWorld world, LivingEntity target, int delay, int ticks) {
		int now = world.getServer().getTicks();
		DAZES.add(new Daze(target, now + delay, now + delay + 20, ticks));
	}

	// ------------------------------------------------------------ 정육점 표식

	public static boolean isMarked(LivingEntity target) {
		Mark mark = MARKS.get(target.getUuid());
		return mark != null && mark.target() == target && target.getServer() != null
				&& target.getServer().getTicks() < mark.until();
	}

	/** 표식: 출혈 1중첩 + 둔화 */
	static void mark(ServerWorld world, PlayerEntity player, LivingEntity target) {
		if (!target.isAlive()) {
			return;
		}
		MARKS.put(target.getUuid(), new Mark(target, world.getServer().getTicks() + MeatHookConfig.MARK_TICKS));
		CleaverBleed.add(world, player, new CleaverBleed.ItemStackLevel(0), target, 1);
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, MeatHookConfig.MARK_TICKS, 0));
		world.spawnParticles(BLOOD, target.getX(), target.getY() + target.getHeight() + 0.35, target.getZ(),
				8, 0.15, 0.1, 0.15, 0.0);
	}

	/** 박힌 갈고리를 뜯어낸다: 방어구 무시 피해 + 시전자 신속 */
	private static void rupture(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target) {
		MARKS.remove(target.getUuid());
		float damage = MeatHookConfig.RUPTURE_DAMAGE
				+ MeatHookConfig.RIP_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.RIP_MASTER);
		if (target.isAlive()) {
			Strikes.weapon = stack;
			ShearSkills.pierce(world, player, target, RUPTURE, damage);
			Strikes.weapon = null;
		}
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, MeatHookConfig.RUPTURE_SPEED, 1));
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(BLOOD, at.x, at.y, at.z, 30, 0.35, 0.4, 0.35, 0.0);
		world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.3, 0.35, 0.3, 0.5);
		ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 0.7F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_BREAK, 1.0F, 0.8F);
		player.sendMessage(Text.translatable("message.fryingpan.rupture").formatted(Formatting.RED), true);
	}

	// ------------------------------------------------------------ 좌클릭: 채찍

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| MeatHookFinale.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.phase != Phase.NONE || now < state.swingReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.swingReadyAt = now + whipInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		state.hitAt = now + MeatHookConfig.WHIP_HIT_DELAY;
		state.shownUntil = now + MeatHookConfig.WHIP_SHOWN;
		state.swingStack = stack;
		ModelFlag.set(stack, true);
		send(player, MeatHookAnim.WHIP);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_CHAIN_PLACE, 1.0F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.6F);
	}

	private static void lash(ServerWorld world, PlayerEntity player, ItemStack stack) {
		double range = MeatHookConfig.WHIP_RANGE
				+ MeatHookConfig.LONG_WHIP * KitchenEnchants.level(stack, KitchenEnchants.LONG_CHAIN);
		int hits = 0;
		for (LivingEntity target : ShearSkills.front(world, player, range, MeatHookConfig.WHIP_ANGLE)) {
			boolean marked = isMarked(target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, MeatHookConfig.WHIP_DAMAGE)) {
				continue;
			}
			hits++;
			if (marked) {
				rupture(world, player, stack, target);
			} else {
				mark(world, player, target);
			}
			if (target.isAlive()) {
				Stuns.stun(world, target, MeatHookConfig.WHIP_STAGGER);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.2, 0.25, 0.2, 0.4);
		}
		for (int i = -5; i <= 5; i++) { // 사슬 끝이 지나간 자리
			Vec3d at = player.getEyePos().add(0.0, -0.5, 0.0)
					.add(Vec3d.fromPolar(0.0F, player.getYaw() + i * 10.0F).multiply(range - 0.5));
			world.spawnParticles(IRON, at.x, at.y, at.z, 3, 0.08, 0.08, 0.08, 0.0);
		}
		if (hits > 0) {
			ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_CHAIN_HIT, 1.2F, 0.7F);
			HitFeel.shake(player, 0.9F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 와이어

	static boolean throwHook(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| MeatHookFinale.isActive(player)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.phase != Phase.NONE) {
			return false;
		}
		if (now < state.wireReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.wire_wait", (state.wireReadyAt - now + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		state.wireReadyAt = now + MeatHookConfig.WIRE_COOLDOWN
				- MeatHookConfig.WINCH_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.FAST_WINCH);
		endSwing(state);
		state.hitAt = -1;
		state.phase = Phase.FLYING;
		state.stack = stack;
		state.world = world;
		state.pos = player.getEyePos();
		state.direction = player.getRotationVector();
		state.traveled = 0.0;
		state.range = MeatHookConfig.WIRE_RANGE
				+ MeatHookConfig.LONG_WIRE * KitchenEnchants.level(stack, KitchenEnchants.LONG_CHAIN);
		state.age = 0;
		ModelFlag.set(stack, true);
		send(player, MeatHookAnim.THROW);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 1.0F, 1.3F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_CHAIN_PLACE, 1.2F, 1.2F);
		return true;
	}

	private static void fly(State state) {
		ServerWorld world = state.world;
		PlayerEntity player = state.player;
		double step = Math.min(MeatHookConfig.WIRE_SPEED, state.range - state.traveled);
		Vec3d from = state.pos;
		Vec3d next = from.add(state.direction.multiply(step));
		BlockHitResult block = world.raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		Vec3d limit = block.getType() == HitResult.Type.MISS ? next : block.getPos();
		LivingEntity hit = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity target : Targets.find(world, player, new Box(from, limit).expand(1.0), false)) {
			Box box = target.getBoundingBox().expand(0.35);
			Vec3d at = box.contains(from) ? from : box.raycast(from, limit).orElse(null);
			if (at != null && ShearSkills.mayHit(player, target) && at.squaredDistanceTo(from) < best) {
				best = at.squaredDistanceTo(from);
				hit = target;
			}
		}
		if (hit != null) {
			grab(state, hit);
		} else if (block.getType() != HitResult.Type.MISS) {
			anchor(state, block);
		} else {
			state.pos = next;
			state.traveled += step;
			chain(player, 0, -1, next, 6, false);
			world.spawnParticles(IRON, next.x, next.y, next.z, 2, 0.05, 0.05, 0.05, 0.0);
			if (state.traveled >= state.range - 0.001) {
				state.wireReadyAt = world.getServer().getTicks() + MeatHookConfig.WIRE_MISS_COOLDOWN;
				finish(state);
			}
		}
	}

	/** 적에게 꽂혔다: 표식을 남기고 눈앞까지 끌고 온다. */
	private static void grab(State state, LivingEntity target) {
		ServerWorld world = state.world;
		PlayerEntity player = state.player;
		Vec3d at = target.getBoundingBox().getCenter();
		target.timeUntilRegen = 0;
		boolean hit = Strikes.hit(world, player, state.stack, target, MeatHookConfig.WIRE_DAMAGE);
		ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_HIT, 1.2F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 0.6F);
		if (!hit) { // 방패에 튕김
			finish(state);
			return;
		}
		world.spawnParticles(BLOOD, at.x, at.y, at.z, 14, 0.2, 0.3, 0.2, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.15, 0.2, 0.15, 0.5);
		mark(world, player, target);
		HitFeel.shake(player, 1.2F);
		if (!target.isAlive() || boss(target)) { // 거대한 적은 끌려오지 않고 잠깐 묶이기만 한다.
			Stuns.stun(world, target, MeatHookConfig.WIRE_STUN);
			finish(state);
			return;
		}
		target.stopRiding();
		Stuns.free(target); // 기절해서 AI 가 멈춘 몹은 움직이지 않으므로 먼저 풀어 준다.
		state.phase = Phase.PULLING;
		state.target = target;
		state.age = 0;
		send(player, MeatHookAnim.YANK);
		chain(player, 0, target.getId(), at, 6, false);
	}

	private static void pull(State state) {
		PlayerEntity player = state.player;
		LivingEntity target = state.target;
		if (!target.isAlive() || target.getWorld() != state.world) {
			finish(state);
			return;
		}
		Vec3d goal = player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(MeatHookConfig.PULL_STOP));
		Vec3d to = goal.subtract(target.getPos());
		double flat = Math.hypot(to.x, to.z);
		if (flat < 0.7 && Math.abs(to.y) < 1.5 || target.distanceTo(player) < MeatHookConfig.PULL_STOP + 0.3
				|| ++state.age > MeatHookConfig.PULL_LIMIT) {
			target.setVelocity(0.0, Math.min(target.getVelocity().y, 0.0), 0.0);
			target.velocityModified = true;
			daze(state.world, target, 1, MeatHookConfig.WIRE_STUN);
			finish(state);
			return;
		}
		Vec3d velocity = to.normalize().multiply(Math.min(MeatHookConfig.PULL_SPEED, to.length()));
		velocity = velocity.add(0.0, target.horizontalCollision ? 0.5 : 0.08, 0.0);
		target.setVelocity(velocity);
		target.velocityModified = true;
		target.onLanding();
		chain(player, 0, target.getId(), target.getBoundingBox().getCenter(), 6, false);
	}

	/** 지형에 박혔다: 쏜 사람이 그 지점으로 날아간다. */
	private static void anchor(State state, BlockHitResult block) {
		ServerWorld world = state.world;
		PlayerEntity player = state.player;
		Vec3d at = block.getPos().add(Vec3d.of(block.getSide().getVector()).multiply(0.35));
		state.phase = Phase.REELING;
		state.pos = at;
		state.age = 0;
		state.stuck = 0;
		state.last = player.getPos();
		Safe safe = new Safe();
		safe.player = player;
		safe.until = world.getServer().getTicks() + MeatHookConfig.REEL_LIMIT + MeatHookConfig.FALL_GRACE;
		SAFE.put(player.getUuid(), safe);
		player.stopRiding();
		player.onLanding();
		toSelf(player, new MeatHookReelPayload(true, at.x, at.y, at.z));
		chain(player, 0, -1, at, 6, false);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 18, 0.1, 0.1, 0.1, 0.6);
		ShearSkills.play(world, at, SoundEvents.ITEM_TRIDENT_HIT_GROUND, 1.2F, 0.7F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_HIT, 1.2F, 0.6F);
		send(player, MeatHookAnim.YANK);
	}

	private static void reel(State state) {
		PlayerEntity player = state.player;
		player.onLanding();
		state.stuck = player.getPos().squaredDistanceTo(state.last) < 0.01 ? state.stuck + 1 : 0;
		state.last = player.getPos();
		double distance = player.getPos().add(0.0, 0.9, 0.0).distanceTo(state.pos);
		if (distance < MeatHookConfig.REEL_STOP || ++state.age >= MeatHookConfig.REEL_LIMIT || state.stuck >= 10) {
			finish(state);
			return;
		}
		chain(player, 0, -1, state.pos, 6, false);
		if (state.age % 2 == 0) {
			Vec3d at = player.getPos().add(0.0, 0.6, 0.0);
			state.world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, 0.15, 0.15, 0.15, 0.01);
		}
	}

	private static void finish(State state) {
		PlayerEntity player = state.player;
		if (state.phase == Phase.REELING) {
			toSelf(player, new MeatHookReelPayload(false, 0.0, 0.0, 0.0));
			Safe safe = SAFE.get(player.getUuid());
			if (safe != null) {
				safe.until = state.world.getServer().getTicks() + MeatHookConfig.FALL_GRACE;
			}
		}
		if (state.stack != null) {
			ModelFlag.set(state.stack, false);
		}
		state.phase = Phase.NONE;
		state.stack = null;
		state.target = null;
		chain(player, 0, -1, player.getPos(), 0, false);
	}

	/** 날아가 있는 갈고리를 바로 거둔다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			if (state.phase != Phase.NONE) {
				finish(state);
			}
			state.hitAt = -1;
			endSwing(state);
		}
	}

	private static void endSwing(State state) {
		if (state.shownUntil > 0) {
			state.shownUntil = 0;
			ModelFlag.set(state.swingStack, false);
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		MARKS.values().removeIf(mark -> now >= mark.until() || !mark.target().isAlive());
		if (now % 8 == 0) {
			for (Mark mark : MARKS.values()) {
				LivingEntity target = mark.target();
				if (target.getWorld() instanceof ServerWorld world) {
					world.spawnParticles(BLOOD, target.getX(), target.getY() + target.getHeight() + 0.35, target.getZ(),
							2, 0.08, 0.05, 0.08, 0.0);
				}
			}
		}
		SAFE.values().removeIf(safe -> {
			boolean landed = !isReeling(safe.player) && safe.player.isOnGround();
			safe.grounded = landed ? safe.grounded + 1 : 0;
			return now >= safe.until || safe.grounded > 5 || safe.player.isRemoved() || !safe.player.isAlive();
		});
		for (Daze daze : List.copyOf(DAZES)) {
			if (now >= daze.from() && (daze.target().isOnGround() || now >= daze.latest())) {
				DAZES.remove(daze);
				if (daze.target().isAlive() && daze.target().getWorld() instanceof ServerWorld world) {
					Stuns.stun(world, daze.target(), daze.ticks());
				}
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				cancel(player);
				STATES.remove(player.getUuid(), state);
				continue;
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					lash(world, player, state.swingStack);
				}
			}
			if (state.shownUntil > 0 && (now >= state.shownUntil || player.getMainHandStack() != state.swingStack)) {
				endSwing(state);
			}
			if (state.phase == Phase.NONE) {
				continue;
			}
			if (!usable(player) || player.getMainHandStack() != state.stack || world != state.world) {
				finish(state);
			} else if (state.phase == Phase.FLYING) {
				fly(state);
			} else if (state.phase == Phase.PULLING) {
				pull(state);
			} else {
				reel(state);
			}
		}
	}

	static void chain(PlayerEntity owner, int slot, int targetId, Vec3d at, int life, boolean red) {
		broadcast(owner, new MeatHookChainPayload(owner.getId(), slot, targetId, at.x, at.y, at.z, life, red));
	}

	static void send(PlayerEntity player, int anim) {
		broadcast(player, new MeatHookAnimPayload(player.getId(), anim));
	}

	private static void broadcast(PlayerEntity player, CustomPayload payload) {
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	private static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
