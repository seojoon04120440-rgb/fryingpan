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

/** 기름 열기, 건져 올리기, 튀김 화상, 기름 튀기기와 웅덩이 */
public final class BasketSkills {
	static final RegistryKey<DamageType> BATTER =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hot_oil"));

	private static final class State {
		PlayerEntity player;
		int batter;
		int expires;
		int nextCool;
		int swingReadyAt;
		int splashReadyAt;
		int hitAt = -1;
		boolean overhead;
		ItemStack swingStack;
		int sentBatter = -1;
		int sentMax = -1;
	}

	/** 튀김 화상: 겹칠수록 아프다. */
	private static final class Grid {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	/** 바닥에 고인 뜨거운 기름 */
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
	private static final Map<UUID, Grid> GRIDS = new HashMap<>();
	private static final List<Pool> POOLS = new ArrayList<>();
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private BasketSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BasketSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					FryBasketItem.setLook(state.swingStack, FryBasketItem.EMPTY);
				}
			});
			STATES.clear();
			GRIDS.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.FRY_BASKET);
	}

	// ------------------------------------------------------------ 기름 열기

	public static int batter(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.batter : 0;
	}

	static int maxBatter(ItemStack stack) {
		return BasketConfig.MAX_BATTER + BasketConfig.DEEP_BATTER * KitchenEnchants.level(stack, KitchenEnchants.BIG_BASKET);
	}

	static void fill(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		setBatter(state, MathHelper.clamp(state.batter + amount, 0, maxBatter(stack)), maxBatter(stack));
		state.expires = player.getServer().getTicks() + BasketConfig.HOLD_TICKS;
		state.nextCool = state.expires + BasketConfig.COOL_EVERY;
	}

	static void setBatter(State state, int value, int max) {
		state.batter = value;
		if (state.batter != state.sentBatter || max != state.sentMax) {
			state.sentBatter = state.batter;
			state.sentMax = max;
			toSelf(state.player, new BasketStatePayload(state.batter, max));
		}
	}

	static void spendAll(PlayerEntity player, ItemStack stack) {
		setBatter(state(player), 0, maxBatter(stack));
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return FryBasketItem.EMPTY;
		}
		return batter(player) > 0 ? FryBasketItem.FILLED : FryBasketItem.EMPTY;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.FRY_BASKET)) {
			FryBasketItem.setLook(held, lookOf(player, held));
		}
	}

	/** 방어구를 무시하고 밀치지 않는 뜨거운 기름 피해 */
	static boolean gridDamage(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, BATTER, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static void addGrid(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Grid grid = GRIDS.get(target.getUuid());
		if (grid == null || grid.target != target) {
			grid = new Grid();
			grid.target = target;
			grid.nextAt = now + BasketConfig.GRID_EVERY;
			GRIDS.put(target.getUuid(), grid);
		}
		grid.owner = owner;
		grid.stack = stack;
		grid.stacks = Math.min(BasketConfig.MAX_GRID, grid.stacks + amount);
		grid.endAt = now + BasketConfig.GRID_TICKS;
	}

	public static int grids(LivingEntity target) {
		Grid grid = GRIDS.get(target.getUuid());
		return grid != null && grid.target == target ? grid.stacks : 0;
	}

	static void stagger(ServerWorld world, LivingEntity target, int ticks) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + 30);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	// ------------------------------------------------------------ 좌클릭: 건져 올리기

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| BasketHaul.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + BasketConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + BasketConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.overhead = !state.overhead;
		send(player, state.overhead ? BasketAnim.DIP : BasketAnim.SCOOP);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.9F);
	}

	private static void swing(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean hit = false;
		boolean rich = state.batter >= BasketConfig.RICH_BATTER;
		for (LivingEntity target : ShearSkills.front(world, player, BasketConfig.RANGE, BasketConfig.ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, BasketConfig.DAMAGE)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			if (target.isAlive()) {
				Vec3d v = target.getVelocity(); // 밀치지 않고 위로 건져 올린다.
				target.setVelocity(v.x * 0.3, Math.max(v.y, BasketConfig.LIFT), v.z * 0.3);
				target.velocityModified = true;
				addGrid(world, player, stack, target, rich ? 2 : 1);
				stagger(world, target, BasketConfig.STAGGER);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 5, 0.25, 0.3, 0.25, 0.06);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y + 0.3, at.z, 6, 0.3, 0.3, 0.3, 0.02);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(BasketConfig.RANGE - 1.0));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.4, 0.2, 0.4, 0.0);
		if (hit) {
			fill(player, stack, 1); // 건져 올릴 때마다 기름 열기가 오른다.
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5F, 1.6F);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.9F);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_BREWING_STAND_BREW, 0.8F, 1.2F);
			HitFeel.shake(player, 0.7F);
		}
	}

	/** 남은 웅덩이와 화상을 모두 치운다. (시험이 끝날 때 다음 시험으로 번지지 않게) */
	public static String zones() {
		return POOLS.size() + " pools " + GRIDS.size() + " grids";
	}

	static void clearZones() {
		POOLS.clear();
		GRIDS.clear();
	}

	/** 예약된 후려치기를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	// ------------------------------------------------------------ 우클릭: 기름 튀기기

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
		if (!usable(player) || BasketHaul.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.splashReadyAt) {
			return false;
		}
		if (state.batter < BasketConfig.SPLASH_COST) {
			player.sendMessage(Text.translatable("message.fryingpan.basket_empty").formatted(Formatting.RED), true);
			return false;
		}
		state.splashReadyAt = now + BasketConfig.SPLASH_COOLDOWN;
		setBatter(state, state.batter - BasketConfig.SPLASH_COST, maxBatter(stack));
		int throwLevel = KitchenEnchants.level(stack, KitchenEnchants.OIL_SPLATTER);
		double range = BasketConfig.SPLASH_RANGE + BasketConfig.THROW_RANGE * throwLevel;
		double radius = BasketConfig.SPLASH_RADIUS + BasketConfig.THROW_RADIUS * throwLevel;
		Vec3d center = aimPoint(world, player, range);
		for (LivingEntity target : around(world, player, center, radius)) {
			if (gridDamage(world, player, stack, target, BasketConfig.SPLASH_DAMAGE) && target.isAlive()) {
				addGrid(world, player, stack, target, 1);
				target.setOnFireFor(2);
			}
		}
		addPool(world, player, stack, center, radius, BasketConfig.POOL_TICKS);
		Vec3d from = player.getEyePos().add(0.0, -0.3, 0.0);
		Vec3d way = center.subtract(from);
		for (int i = 1; i <= 8; i++) { // 포물선으로 튀는 기름
			Vec3d at = from.add(way.multiply(i / 8.0)).add(0.0, Math.sin(Math.PI * i / 8.0) * 1.2, 0.0);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
		world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.3, center.z, 20, radius * 0.4, 0.2, radius * 0.4, 0.05);
		ShearSkills.play(world, from, SoundEvents.ENTITY_PLAYER_SPLASH, 0.8F, 1.3F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.0F, 0.9F);
		HitFeel.shake(player, 0.4F);
		send(player, BasketAnim.SPLATTER);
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
		pool.nextAt = world.getServer().getTicks() + BasketConfig.POOL_EVERY;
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
				toSelf(player, new BasketStatePayload(0, BasketConfig.MAX_BATTER));
				continue;
			}
			if (state.batter > 0 && now >= state.expires && now >= state.nextCool) { // 천천히 식는다.
				state.nextCool = now + BasketConfig.COOL_EVERY;
				setBatter(state, state.batter - 1, state.sentMax < 0 ? BasketConfig.MAX_BATTER : state.sentMax);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					swing(world, state);
				}
			}
		}
		for (Grid grid : List.copyOf(GRIDS.values())) {
			LivingEntity target = grid.target;
			if (target.isRemoved() || !target.isAlive() || now >= grid.endAt
					|| !(target.getWorld() instanceof ServerWorld world)) {
				GRIDS.remove(target.getUuid(), grid);
				continue;
			}
			if (now >= grid.nextAt) {
				grid.nextAt = now + BasketConfig.GRID_EVERY;
				float amount = grid.stacks * (BasketConfig.GRID_DAMAGE
						+ BasketConfig.THICK_GRID * KitchenEnchants.level(grid.stack, KitchenEnchants.CRISP_FRY));
				gridDamage(world, grid.owner, grid.stack, target, amount);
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
				pool.nextAt = now + BasketConfig.POOL_EVERY;
				float amount = BasketConfig.POOL_DAMAGE
						+ BasketConfig.THICK_POOL * KitchenEnchants.level(pool.stack, KitchenEnchants.CRISP_FRY);
				for (LivingEntity target : around(world, pool.owner, pool.center, pool.radius)) {
					gridDamage(world, pool.owner, pool.stack, target, amount);
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14,
							BasketConfig.POOL_SLOW_AMP, false, true, false));
				}
			}
			return false;
		});
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new BasketAnimPayload(player.getId(), anim);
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
