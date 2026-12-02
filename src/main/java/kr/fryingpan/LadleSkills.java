package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 국물 양, 국자 후려치기, 끓는 국물 화상, 국물 뿌리기와 웅덩이 */
public final class LadleSkills {
	static final RegistryKey<DamageType> BROTH =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("boiling_broth"));

	private static final class State {
		PlayerEntity player;
		int broth;
		int expires;
		int nextCool;
		int swingReadyAt;
		int splashReadyAt;
		int hitAt = -1;
		boolean overhead;
		ItemStack swingStack;
		int sentBroth = -1;
		int sentMax = -1;
	}

	/** 끓는 국물 화상: 겹칠수록 아프다. */
	private static final class Scald {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	/** 바닥에 고인 끓는 국물 */
	private static final class Pool {
		ServerWorld world;
		PlayerEntity owner;
		ItemStack stack;
		Vec3d center;
		double radius;
		int endAt;
		int nextAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Scald> SCALDS = new HashMap<>();
	private static final List<Pool> POOLS = new ArrayList<>();
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private LadleSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(LadleSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					BoneLadleItem.setLook(state.swingStack, BoneLadleItem.EMPTY);
				}
			});
			STATES.clear();
			SCALDS.clear();
			POOLS.clear();
			STAGGERED.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.BONE_LADLE);
	}

	// ------------------------------------------------------------ 국물 양

	public static int broth(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.broth : 0;
	}

	static int maxBroth(ItemStack stack) {
		return LadleConfig.MAX_BROTH + LadleConfig.DEEP_BROTH * KitchenEnchants.level(stack, KitchenEnchants.DEEP_BOWL);
	}

	static void fill(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		setBroth(state, MathHelper.clamp(state.broth + amount, 0, maxBroth(stack)), maxBroth(stack));
		state.expires = player.getServer().getTicks() + LadleConfig.HOLD_TICKS;
		state.nextCool = state.expires + LadleConfig.COOL_EVERY;
	}

	static void setBroth(State state, int value, int max) {
		state.broth = value;
		if (state.broth != state.sentBroth || max != state.sentMax) {
			state.sentBroth = state.broth;
			state.sentMax = max;
			toSelf(state.player, new LadleStatePayload(state.broth, max));
		}
	}

	static void spendAll(PlayerEntity player, ItemStack stack) {
		setBroth(state(player), 0, maxBroth(stack));
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return BoneLadleItem.EMPTY;
		}
		return broth(player) > 0 ? BoneLadleItem.FILLED : BoneLadleItem.EMPTY;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.BONE_LADLE)) {
			BoneLadleItem.setLook(held, lookOf(player, held));
		}
	}

	/** 방어구를 무시하고 밀치지 않는 끓는 국물 피해 */
	static boolean scaldDamage(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, BROTH, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static void addScald(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Scald scald = SCALDS.get(target.getUuid());
		if (scald == null || scald.target != target) {
			scald = new Scald();
			scald.target = target;
			scald.nextAt = now + LadleConfig.SCALD_EVERY;
			SCALDS.put(target.getUuid(), scald);
		}
		scald.owner = owner;
		scald.stack = stack;
		scald.stacks = Math.min(LadleConfig.MAX_SCALD, scald.stacks + amount);
		scald.endAt = now + LadleConfig.SCALD_TICKS;
	}

	public static int scalds(LivingEntity target) {
		Scald scald = SCALDS.get(target.getUuid());
		return scald != null && scald.target == target ? scald.stacks : 0;
	}

	static void stagger(ServerWorld world, LivingEntity target, int ticks) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + 30);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	// ------------------------------------------------------------ 좌클릭: 국자 후려치기

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| LadleGeyser.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + LadleConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + LadleConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.overhead = !state.overhead;
		send(player, state.overhead ? LadleAnim.SWING_OVERHEAD : LadleAnim.SWING_SIDE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.9F);
	}

	private static void swing(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean hit = false;
		boolean rich = state.broth >= LadleConfig.RICH_BROTH;
		for (LivingEntity target : ShearSkills.front(world, player, LadleConfig.RANGE, LadleConfig.ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, LadleConfig.DAMAGE)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, LadleConfig.KNOCKBACK, away.x, away.z);
				addScald(world, player, stack, target, rich ? 2 : 1);
				stagger(world, target, LadleConfig.STAGGER);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 5, 0.25, 0.3, 0.25, 0.06);
			world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y + 0.3, at.z, 8, 0.3, 0.3, 0.3, 0.0);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(LadleConfig.RANGE - 1.0));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.4, 0.2, 0.4, 0.0);
		if (hit) {
			fill(player, stack, 1); // 때릴 때마다 국자에 국물이 담긴다.
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_ANVIL_LAND, 0.35F, 1.9F);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.9F);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_BREWING_STAND_BREW, 0.8F, 1.2F);
			HitFeel.shake(player, 0.7F);
		}
	}

	/** 남은 웅덩이와 화상을 모두 치운다. (시험이 끝날 때 다음 시험으로 번지지 않게) */
	public static String zones() {
		return POOLS.size() + " pools " + SCALDS.size() + " scalds";
	}

	static void clearZones() {
		POOLS.clear();
		SCALDS.clear();
	}

	/** 예약된 후려치기를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	// ------------------------------------------------------------ 우클릭: 국물 뿌리기

	/** 조준한 곳(없으면 사거리 끝)을 바닥으로 내린 자리 */
	static Vec3d aimPoint(ServerWorld world, PlayerEntity player, double range) {
		HitResult hit = player.raycast(range, 1.0F, false);
		Vec3d at = hit.getType() == HitResult.Type.MISS
				? player.getEyePos().add(player.getRotationVector().multiply(range)) : hit.getPos();
		BlockPos pos = BlockPos.ofFloored(at);
		for (int i = 0; i < 10; i++) { // 허공이면 바닥까지 내린다.
			BlockPos below = pos.down();
			if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()) {
				break;
			}
			pos = below;
		}
		return new Vec3d(at.x, pos.getY(), at.z);
	}

	static boolean splash(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || LadleGeyser.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.splashReadyAt) {
			return false;
		}
		if (state.broth < LadleConfig.SPLASH_COST) {
			player.sendMessage(Text.translatable("message.fryingpan.ladle_empty").formatted(Formatting.RED), true);
			return false;
		}
		state.splashReadyAt = now + LadleConfig.SPLASH_COOLDOWN;
		setBroth(state, state.broth - LadleConfig.SPLASH_COST, maxBroth(stack));
		int throwLevel = KitchenEnchants.level(stack, KitchenEnchants.LONG_THROW);
		double range = LadleConfig.SPLASH_RANGE + LadleConfig.THROW_RANGE * throwLevel;
		double radius = LadleConfig.SPLASH_RADIUS + LadleConfig.THROW_RADIUS * throwLevel;
		Vec3d center = aimPoint(world, player, range);
		for (LivingEntity target : around(world, player, center, radius)) {
			if (scaldDamage(world, player, stack, target, LadleConfig.SPLASH_DAMAGE) && target.isAlive()) {
				addScald(world, player, stack, target, 1);
			}
		}
		addPool(world, player, stack, center, radius, LadleConfig.POOL_TICKS);
		Vec3d from = player.getEyePos().add(0.0, -0.3, 0.0);
		Vec3d way = center.subtract(from);
		for (int i = 1; i <= 8; i++) { // 포물선으로 날아가는 국물
			Vec3d at = from.add(way.multiply(i / 8.0)).add(0.0, Math.sin(Math.PI * i / 8.0) * 1.2, 0.0);
			world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.0);
		}
		world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.3, center.z, 20, radius * 0.4, 0.2, radius * 0.4, 0.05);
		ShearSkills.play(world, from, SoundEvents.ENTITY_PLAYER_SPLASH, 0.8F, 1.3F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.0F, 0.9F);
		HitFeel.shake(player, 0.4F);
		send(player, LadleAnim.SPLASH);
		refresh(player);
		return true;
	}

	static List<LivingEntity> around(ServerWorld world, PlayerEntity owner, Vec3d center, double radius) {
		Box area = new Box(center, center).expand(radius, 1.6, radius).offset(0.0, 1.0, 0.0);
		return Targets.find(world, owner, area, false).stream()
				.filter(target -> ShearSkills.mayHit(owner, target)
						&& Math.hypot(target.getX() - center.x, target.getZ() - center.z) <= radius).toList();
	}

	static void addPool(ServerWorld world, PlayerEntity owner, ItemStack stack, Vec3d center, double radius, int ticks) {
		Pool pool = new Pool();
		pool.world = world;
		pool.owner = owner;
		pool.stack = stack;
		pool.center = center;
		pool.radius = radius;
		pool.endAt = world.getServer().getTicks() + ticks;
		pool.nextAt = world.getServer().getTicks() + LadleConfig.POOL_EVERY;
		POOLS.add(pool);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		STAGGERED.values().removeIf(ready -> now >= ready);
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new LadleStatePayload(0, LadleConfig.MAX_BROTH));
				continue;
			}
			if (state.broth > 0 && now >= state.expires && now >= state.nextCool) { // 천천히 식는다.
				state.nextCool = now + LadleConfig.COOL_EVERY;
				setBroth(state, state.broth - 1, state.sentMax < 0 ? LadleConfig.MAX_BROTH : state.sentMax);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					swing(world, state);
				}
			}
		}
		for (Scald scald : List.copyOf(SCALDS.values())) {
			LivingEntity target = scald.target;
			if (target.isRemoved() || !target.isAlive() || now >= scald.endAt
					|| !(target.getWorld() instanceof ServerWorld world)) {
				SCALDS.remove(target.getUuid(), scald);
				continue;
			}
			if (now >= scald.nextAt) {
				scald.nextAt = now + LadleConfig.SCALD_EVERY;
				float amount = scald.stacks * (LadleConfig.SCALD_DAMAGE
						+ LadleConfig.THICK_SCALD * KitchenEnchants.level(scald.stack, KitchenEnchants.THICK_STOCK));
				scaldDamage(world, scald.owner, scald.stack, target, amount);
				world.spawnParticles(ParticleTypes.CLOUD, target.getX(), target.getBodyY(0.8), target.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
			}
		}
		POOLS.removeIf(pool -> {
			if (now >= pool.endAt || pool.world.getServer() != server) {
				return true;
			}
			ServerWorld world = pool.world;
			if (now % 4 == 0) {
				double a = world.random.nextDouble() * Math.PI * 2.0;
				double d = Math.sqrt(world.random.nextDouble()) * pool.radius;
				world.spawnParticles(ParticleTypes.BUBBLE_POP, pool.center.x + Math.cos(a) * d, pool.center.y + 0.1,
						pool.center.z + Math.sin(a) * d, 1, 0.0, 0.0, 0.0, 0.0);
				world.spawnParticles(ParticleTypes.CLOUD, pool.center.x + Math.cos(a) * d, pool.center.y + 0.2,
						pool.center.z + Math.sin(a) * d, 1, 0.0, 0.0, 0.0, 0.01);
			}
			if (now >= pool.nextAt) {
				pool.nextAt = now + LadleConfig.POOL_EVERY;
				float amount = LadleConfig.POOL_DAMAGE
						+ LadleConfig.THICK_POOL * KitchenEnchants.level(pool.stack, KitchenEnchants.THICK_STOCK);
				for (LivingEntity target : around(world, pool.owner, pool.center, pool.radius)) {
					scaldDamage(world, pool.owner, pool.stack, target, amount);
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14,
							LadleConfig.POOL_SLOW_AMP, false, true, false));
				}
			}
			return false;
		});
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new LadleAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
