package kr.fryingpan;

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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 카페인 수치, 에스프레소 샷과 스팀 완드 */
public final class EspressoSkills {
	static final RegistryKey<DamageType> COFFEE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hot_coffee"));

	private static final class State {
		PlayerEntity player;
		int caffeine;
		int expires;
		int nextCool;
		int shotReadyAt;
		boolean alt;
		int sentCaffeine = -1;
		int sentMax = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private EspressoSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(EspressoSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
	}

	static void clear() {
		STATES.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.ESPRESSO_MACHINE);
	}

	static boolean canWand(PlayerEntity player) {
		return usable(player) && !player.hasVehicle();
	}

	// ------------------------------------------------------------ 카페인 수치

	public static int caffeine(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.caffeine : 0;
	}

	static int maxCaffeine(ItemStack stack) {
		return EspressoConfig.MAX_CAFFEINE
				+ EspressoConfig.BOILER_MAX * KitchenEnchants.level(stack, KitchenEnchants.BIG_BOILER);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int interval(int caffeine) {
		return EspressoConfig.INTERVAL - Math.min(caffeine, EspressoConfig.MAX_CAFFEINE) / EspressoConfig.INTERVAL_STEP;
	}

	static void raise(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		set(state, MathHelper.clamp(state.caffeine + amount, 0, maxCaffeine(stack)), maxCaffeine(stack));
		state.expires = player.getServer().getTicks() + EspressoConfig.HOLD_TICKS;
		state.nextCool = state.expires + EspressoConfig.COOL_EVERY;
	}

	static void set(State state, int value, int max) {
		state.caffeine = value;
		if (state.caffeine != state.sentCaffeine || max != state.sentMax) {
			state.sentCaffeine = state.caffeine;
			state.sentMax = max;
			toSelf(state.player, new EspressoStatePayload(state.caffeine, max));
		}
	}

	static void setCaffeine(PlayerEntity player, ItemStack stack, int value) {
		State state = state(player);
		set(state, MathHelper.clamp(value, 0, maxCaffeine(stack)), maxCaffeine(stack));
		if (player.getServer() != null) {
			state.expires = player.getServer().getTicks() + EspressoConfig.HOLD_TICKS;
			state.nextCool = state.expires + EspressoConfig.COOL_EVERY;
		}
	}

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return EspressoMachineItem.COLD;
		}
		return caffeine(player) > 0 ? EspressoMachineItem.BREWING : EspressoMachineItem.COLD;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.ESPRESSO_MACHINE)) {
			EspressoMachineItem.setLook(held, lookOf(player, held));
		}
	}

	/** 방어구를 무시하고 밀치지 않는 뜨거운 커피 피해 */
	static boolean hot(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, COFFEE, amount);
		Strikes.weapon = null;
		return damaged;
	}

	/** 노즐 끝 (오른쪽 앞) */
	static Vec3d nozzle(PlayerEntity player) {
		Vec3d look = player.getRotationVector();
		Vec3d right = new Vec3d(-look.z, 0.0, look.x).normalize();
		return player.getEyePos().add(0.0, -0.3, 0.0).add(look.multiply(0.9)).add(right.multiply(0.25));
	}

	// ------------------------------------------------------------ 좌클릭: 에스프레소 샷

	/** 시선 방향 직선에서 처음 만나는 대상 (벽 뒤는 못 맞힘). 거리는 outDistance[0] */
	static LivingEntity firstTarget(ServerWorld world, PlayerEntity player, double range, double[] outDistance) {
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVector().multiply(range));
		HitResult block = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		double limit = block.getType() == HitResult.Type.MISS ? range : eye.distanceTo(block.getPos());
		outDistance[0] = limit;
		LivingEntity best = null;
		double bestDistance = limit;
		Box area = new Box(eye, end).expand(1.0);
		for (LivingEntity target : Targets.find(world, player, area, false)) {
			if (!ShearSkills.mayHit(player, target)) {
				continue;
			}
			var hit = target.getBoundingBox().expand(0.2).raycast(eye, end);
			if (hit.isPresent()) {
				double distance = eye.distanceTo(hit.get());
				if (distance <= bestDistance) {
					bestDistance = distance;
					best = target;
				}
			}
		}
		if (best != null) {
			outDistance[0] = bestDistance;
		}
		return best;
	}

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.shotReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int caffeine = state.caffeine;
		state.shotReadyAt = now + interval(caffeine) - 1; // 통신 지연을 조금 봐준다.
		state.alt = !state.alt;
		double[] distance = new double[1];
		LivingEntity target = firstTarget(world, player, EspressoConfig.SHOT_RANGE, distance);
		Vec3d from = nozzle(player);
		Vec3d to = player.getEyePos().add(player.getRotationVector().multiply(distance[0]));
		int steps = Math.max(2, (int) (distance[0] * 1.5));
		for (int i = 0; i <= steps; i++) { // 가느다란 에스프레소 줄기
			Vec3d at = from.add(to.subtract(from).multiply(i / (double) steps));
			world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			if (i % 3 == 0) {
				world.spawnParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 3, 0.06, 0.06, 0.06, 0.03);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BREWING_STAND_BREW, 0.7F, 1.6F + caffeine * 0.04F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.5F, 1.8F);
		send(player, state.alt ? EspressoAnim.SHOT_B : EspressoAnim.SHOT_A);
		if (target == null) {
			return;
		}
		float damage = EspressoConfig.SHOT_DAMAGE + EspressoConfig.DOUBLE_SHOT * KitchenEnchants.level(stack, KitchenEnchants.DOUBLE_SHOT);
		target.timeUntilRegen = 0;
		if (!Strikes.hit(world, player, stack, target, damage)) {
			return; // 방패에 막혔다.
		}
		if (caffeine > 0 && target.isAlive()) {
			hot(world, player, stack, target, caffeine * EspressoConfig.SHOT_PIERCE);
		}
		if (target.isAlive()) {
			Vec3d away = target.getPos().subtract(player.getPos());
			Strikes.knockback(world, player, stack, target, EspressoConfig.SHOT_KNOCKBACK, away.x, away.z);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, EspressoConfig.SHOT_GLOW, 0, false, false, false));
		}
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.03);
		world.spawnParticles(ParticleTypes.FALLING_HONEY, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.0);
		ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6F, 1.5F);
		raise(player, stack, 1);
		refresh(player);
		HitFeel.shake(player, 0.3F);
	}

	// ------------------------------------------------------------ 우클릭 꾹: 스팀 완드

	/** 우클릭을 누르고 있는 매 틱. false 면 그만 뿜어야 한다. */
	static boolean wand(ServerWorld world, PlayerEntity player, ItemStack stack, int elapsed) {
		if (!canWand(player) || player.getMainHandStack() != stack) {
			return false;
		}
		Vec3d tip = nozzle(player).add(player.getRotationVector().multiply(0.5));
		if (elapsed % 2 == 0) {
			world.spawnParticles(ParticleTypes.CLOUD, tip.x, tip.y, tip.z, 2, 0.15, 0.1, 0.15, 0.06);
		}
		if (elapsed % 6 == 0) {
			ShearSkills.play(world, tip, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.4F, 1.5F);
		}
		int steam = KitchenEnchants.level(stack, KitchenEnchants.STEAM_PRESSURE);
		if (elapsed > 0 && elapsed % EspressoConfig.WAND_EVERY == 0) {
			float damage = EspressoConfig.WAND_DAMAGE + EspressoConfig.STEAM_DAMAGE * steam;
			for (LivingEntity target : ShearSkills.front(world, player, EspressoConfig.WAND_RANGE, EspressoConfig.WAND_ANGLE)) {
				if (hot(world, player, stack, target, damage) && target.isAlive()) {
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14, EspressoConfig.WAND_SLOW_AMP, false, true, false));
				}
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, 0.2, 0.3, 0.2, 0.03);
			}
		}
		if (elapsed > 0 && elapsed % EspressoConfig.WAND_BUILD_EVERY == 0) {
			raise(player, stack, 1);
			refresh(player);
			if (player.getHealth() < player.getMaxHealth()) { // 스팀 우유를 마시듯 조금씩 회복한다.
				player.heal(EspressoConfig.WAND_HEAL + EspressoConfig.STEAM_HEAL * steam);
			}
		}
		return true;
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive()) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new EspressoStatePayload(0, EspressoConfig.MAX_CAFFEINE));
				continue;
			}
			if (state.caffeine > 0 && now >= state.expires && now >= state.nextCool && !EspressoOverdose.isActive(player)) {
				state.nextCool = now + EspressoConfig.COOL_EVERY; // 천천히 식는다.
				set(state, state.caffeine - 1, state.sentMax < 0 ? EspressoConfig.MAX_CAFFEINE : state.sentMax);
				refresh(player);
			}
			if (now % 20 == 0 && usable(player) && state.caffeine >= EspressoConfig.BUFF_FAST) { // 카페인이 돌면 몸이 가벼워진다.
				boolean rush = state.caffeine >= EspressoConfig.BUFF_RUSH;
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, rush ? 1 : 0, false, false, true));
				if (rush) {
					player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 0, false, false, false));
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new EspressoAnimPayload(player.getId(), anim);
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
