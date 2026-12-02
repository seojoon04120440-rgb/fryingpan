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

/** 반죽 양, 와플 아이언 후려치기, 끓는 반죽 화상, 반죽 뿌리기와 웅덩이 */
public final class WaffleSkills {
	static final RegistryKey<DamageType> BATTER =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hot_iron"));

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

	/** 끓는 반죽 화상: 겹칠수록 아프다. */
	private static final class Grid {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int stacks;
		int endAt;
		int nextAt;
	}

	/** 바닥에 고인 끓는 반죽 */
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

	private WaffleSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WaffleSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					WaffleIronItem.setLook(state.swingStack, WaffleIronItem.EMPTY);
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
				&& player.getMainHandStack().isOf(FryingPanMod.WAFFLE_IRON);
	}

	// ------------------------------------------------------------ 반죽 양

	public static int batter(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.batter : 0;
	}

	static int maxBatter(ItemStack stack) {
		return WaffleConfig.MAX_BATTER + WaffleConfig.DEEP_BATTER * KitchenEnchants.level(stack, KitchenEnchants.DEEP_POCKET);
	}

	static void fill(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		setBatter(state, MathHelper.clamp(state.batter + amount, 0, maxBatter(stack)), maxBatter(stack));
		state.expires = player.getServer().getTicks() + WaffleConfig.HOLD_TICKS;
		state.nextCool = state.expires + WaffleConfig.COOL_EVERY;
	}

	static void setBatter(State state, int value, int max) {
		state.batter = value;
		if (state.batter != state.sentBatter || max != state.sentMax) {
			state.sentBatter = state.batter;
			state.sentMax = max;
			toSelf(state.player, new WaffleStatePayload(state.batter, max));
		}
	}

	static void spendAll(PlayerEntity player, ItemStack stack) {
		setBatter(state(player), 0, maxBatter(stack));
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return WaffleIronItem.EMPTY;
		}
		return batter(player) > 0 ? WaffleIronItem.FILLED : WaffleIronItem.EMPTY;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.WAFFLE_IRON)) {
			WaffleIronItem.setLook(held, lookOf(player, held));
		}
	}

	/** 방어구를 무시하고 밀치지 않는 끓는 반죽 피해 */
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
			grid.nextAt = now + WaffleConfig.GRID_EVERY;
			GRIDS.put(target.getUuid(), grid);
		}
		grid.owner = owner;
		grid.stack = stack;
		grid.stacks = Math.min(WaffleConfig.MAX_GRID, grid.stacks + amount);
		grid.endAt = now + WaffleConfig.GRID_TICKS;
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

	// ------------------------------------------------------------ 좌클릭: 와플 아이언 후려치기

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| WafflePress.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + WaffleConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + WaffleConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.overhead = !state.overhead;
		send(player, state.overhead ? WaffleAnim.SWING_OVERHEAD : WaffleAnim.SWING_SIDE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.9F);
	}

	private static void swing(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean hit = false;
		boolean rich = state.batter >= WaffleConfig.RICH_BATTER;
		for (LivingEntity target : ShearSkills.front(world, player, WaffleConfig.RANGE, WaffleConfig.ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, WaffleConfig.DAMAGE)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, WaffleConfig.KNOCKBACK, away.x, away.z);
				addGrid(world, player, stack, target, rich ? 2 : 1);
				stagger(world, target, WaffleConfig.STAGGER);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 5, 0.25, 0.3, 0.25, 0.06);
			world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y + 0.3, at.z, 8, 0.3, 0.3, 0.3, 0.0);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(WaffleConfig.RANGE - 1.0));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.4, 0.2, 0.4, 0.0);
		if (hit) {
			fill(player, stack, 1); // 때릴 때마다 와플 아이언에 반죽이 담긴다.
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_ANVIL_LAND, 0.35F, 1.9F);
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

	// ------------------------------------------------------------ 우클릭: 반죽 뿌리기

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
		if (!usable(player) || WafflePress.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		ItemStack stack = player.getMainHandStack();
		int now = world.getServer().getTicks();
		if (now < state.splashReadyAt) {
			return false;
		}
		if (state.batter < WaffleConfig.SPLASH_COST) {
			player.sendMessage(Text.translatable("message.fryingpan.waffle_empty").formatted(Formatting.RED), true);
			return false;
		}
		state.splashReadyAt = now + WaffleConfig.SPLASH_COOLDOWN;
		setBatter(state, state.batter - WaffleConfig.SPLASH_COST, maxBatter(stack));
		int throwLevel = KitchenEnchants.level(stack, KitchenEnchants.SYRUP_FLING);
		double range = WaffleConfig.SPLASH_RANGE + WaffleConfig.THROW_RANGE * throwLevel;
		double radius = WaffleConfig.SPLASH_RADIUS + WaffleConfig.THROW_RADIUS * throwLevel;
		Vec3d center = aimPoint(world, player, range);
		for (LivingEntity target : around(world, player, center, radius)) {
			if (gridDamage(world, player, stack, target, WaffleConfig.SPLASH_DAMAGE) && target.isAlive()) {
				addGrid(world, player, stack, target, 1);
			}
		}
		addPool(world, player, stack, center, radius, WaffleConfig.POOL_TICKS);
		Vec3d from = player.getEyePos().add(0.0, -0.3, 0.0);
		Vec3d way = center.subtract(from);
		for (int i = 1; i <= 8; i++) { // 포물선으로 날아가는 반죽
			Vec3d at = from.add(way.multiply(i / 8.0)).add(0.0, Math.sin(Math.PI * i / 8.0) * 1.2, 0.0);
			world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.0);
		}
		world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.3, center.z, 20, radius * 0.4, 0.2, radius * 0.4, 0.05);
		ShearSkills.play(world, from, SoundEvents.ENTITY_PLAYER_SPLASH, 0.8F, 1.3F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.0F, 0.9F);
		HitFeel.shake(player, 0.4F);
		send(player, WaffleAnim.SPLASH);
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
		pool.nextAt = world.getServer().getTicks() + WaffleConfig.POOL_EVERY;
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
				toSelf(player, new WaffleStatePayload(0, WaffleConfig.MAX_BATTER));
				continue;
			}
			if (state.batter > 0 && now >= state.expires && now >= state.nextCool) { // 천천히 식는다.
				state.nextCool = now + WaffleConfig.COOL_EVERY;
				setBatter(state, state.batter - 1, state.sentMax < 0 ? WaffleConfig.MAX_BATTER : state.sentMax);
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
				grid.nextAt = now + WaffleConfig.GRID_EVERY;
				float amount = grid.stacks * (WaffleConfig.GRID_DAMAGE
						+ WaffleConfig.THICK_GRID * KitchenEnchants.level(grid.stack, KitchenEnchants.CRISP_GRID));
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
				pool.nextAt = now + WaffleConfig.POOL_EVERY;
				float amount = WaffleConfig.POOL_DAMAGE
						+ WaffleConfig.THICK_POOL * KitchenEnchants.level(pool.stack, KitchenEnchants.CRISP_GRID);
				for (LivingEntity target : around(world, pool.owner, pool.center, pool.radius)) {
					gridDamage(world, pool.owner, pool.stack, target, amount);
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14,
							WaffleConfig.POOL_SLOW_AMP, false, true, false));
				}
			}
			return false;
		});
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new WaffleAnimPayload(player.getId(), anim);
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
