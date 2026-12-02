package kr.fryingpan;

import java.util.HashMap;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 압력 게이지, 뚜껑 배시, 압력 모으기와 증기 분출 */
public final class PressureSkills {
	static final RegistryKey<DamageType> STEAM =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("pressure_steam"));

	private static final class State {
		PlayerEntity player;
		int pressure;
		int expires;
		int nextCool;
		int swingReadyAt;
		int releaseReadyAt;
		int hitAt = -1;
		boolean overhead;
		ItemStack swingStack;
		int sentPressure = -1;
		int sentMax = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 경직을 다시 줄 수 있는 때 */
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private PressureSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PressureSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					PressureCookerItem.setLook(state.swingStack, PressureCookerItem.COLD);
				}
			});
			STATES.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.PRESSURE_COOKER);
	}

	static boolean canCharge(PlayerEntity player) {
		if (!usable(player) || PressureOverdrive.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = STATES.get(player.getUuid());
		return state == null || player.getServer() == null || player.getServer().getTicks() >= state.releaseReadyAt;
	}

	// ------------------------------------------------------------ 압력 게이지

	public static int pressure(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.pressure : 0;
	}

	static int maxPressure(ItemStack stack) {
		return PressureConfig.MAX_PRESSURE
				+ PressureConfig.GAUGE_MAX * KitchenEnchants.level(stack, KitchenEnchants.HIGH_GAUGE);
	}

	static void raise(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		state.pressure = MathHelper.clamp(state.pressure + amount, 0, maxPressure(stack));
		int now = player.getServer().getTicks();
		state.expires = now + PressureConfig.HOLD_TICKS;
		state.nextCool = state.expires + PressureConfig.COOL_EVERY;
		sync(state, maxPressure(stack));
	}

	static void setPressure(PlayerEntity player, ItemStack stack, int value) {
		State state = state(player);
		state.pressure = MathHelper.clamp(value, 0, maxPressure(stack));
		sync(state, maxPressure(stack));
	}

	private static void sync(State state, int max) {
		if (state.pressure != state.sentPressure || max != state.sentMax) {
			state.sentPressure = state.pressure;
			state.sentMax = max;
			toSelf(state.player, new PressureStatePayload(state.pressure, max));
		}
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return PressureCookerItem.COLD;
		}
		State state = STATES.get(player.getUuid());
		boolean hot = PressureOverdrive.isActive(player)
				|| (state != null && state.player == player && state.pressure >= PressureConfig.HOT_PRESSURE);
		return hot ? PressureCookerItem.HOT : PressureCookerItem.COLD;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.PRESSURE_COOKER)) {
			PressureCookerItem.setLook(held, lookOf(player, held));
		}
	}

	/** 방어구를 무시하고 밀치지 않는 증기 피해 */
	static boolean steam(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, STEAM, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static void stagger(ServerWorld world, LivingEntity target, int ticks) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + 30);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	static Vec3d vent(PlayerEntity player) {
		return player.getEyePos().add(0.0, -0.1, 0.0).add(player.getRotationVector().multiply(0.9));
	}

	// ------------------------------------------------------------ 좌클릭: 뚜껑 배시

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| PressureOverdrive.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + PressureConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + PressureConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.overhead = !state.overhead;
		send(player, state.overhead ? PressureAnim.BASH_OVERHEAD : PressureAnim.BASH_SIDE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.6F);
	}

	private static void bash(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int pressure = state.pressure;
		boolean hit = false;
		float damage = PressureConfig.DAMAGE
				+ PressureConfig.LID_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_LID);
		for (LivingEntity target : ShearSkills.front(world, player, PressureConfig.RANGE, PressureConfig.ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, damage)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			if (pressure > 0 && target.isAlive()) { // 솥에 찬 증기가 뚜껑 틈으로 새어 데인다.
				steam(world, player, stack, target, pressure * PressureConfig.SCALD_PIERCE);
			}
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, PressureConfig.KNOCKBACK, away.x, away.z);
				if (pressure >= PressureConfig.HOT_PRESSURE) {
					target.setOnFireFor(2.0F);
				}
				stagger(world, target, PressureConfig.BASH_STAGGER);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.08);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(PressureConfig.RANGE - 1.2));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.5, 0.2, 0.5, 0.0);
		if (hit) {
			raise(player, stack, 1);
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_ANVIL_LAND, 0.5F, 1.6F);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.7F);
			HitFeel.shake(player, 0.9F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 압력 모으기, 떼면 증기 분출

	/** 우클릭을 누르고 있는 매 틱. false 면 그만 모아야 한다. */
	static boolean charge(ServerWorld world, PlayerEntity player, ItemStack stack, int elapsed) {
		if (!canCharge(player) || player.getMainHandStack() != stack) {
			return false;
		}
		State state = state(player);
		state.hitAt = -1;
		if (elapsed % 10 == 0) { // 솥을 앞에 세워 두고 버틴다.
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 14, 0, false, false, false));
		}
		Vec3d vent = vent(player);
		if (elapsed % 2 == 0) {
			world.spawnParticles(ParticleTypes.CLOUD, vent.x, vent.y + 0.25, vent.z, 1, 0.08, 0.05, 0.08, 0.02);
		}
		if (elapsed > 0 && elapsed % PressureConfig.CHARGE_EVERY == 0) {
			raise(player, stack, 1);
			refresh(player);
			ShearSkills.play(world, vent, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5F,
					0.9F + 0.08F * state.pressure);
		}
		return true;
	}

	static void chargeEnd(ServerWorld world, PlayerEntity player, ItemStack stack, int elapsed) {
		if (elapsed >= PressureConfig.MIN_CHARGE && pressure(player) > 0 && canCharge(player)) {
			release(world, player, stack);
		}
		refresh(player);
	}

	/** 모은 압력을 앞으로 한꺼번에 분출한다. */
	static void release(ServerWorld world, PlayerEntity player, ItemStack stack) {
		State state = state(player);
		int pressure = state.pressure;
		int whistle = KitchenEnchants.level(stack, KitchenEnchants.STEAM_WHISTLE);
		double range = PressureConfig.RELEASE_RANGE + PressureConfig.RELEASE_RANGE_STEP * pressure
				+ PressureConfig.WHISTLE_RANGE * whistle;
		float damage = PressureConfig.RELEASE_DAMAGE + (PressureConfig.RELEASE_STEP
				+ PressureConfig.WHISTLE_STEP * whistle) * pressure;
		double push = PressureConfig.RELEASE_PUSH + PressureConfig.RELEASE_PUSH_STEP * pressure;
		for (LivingEntity target : ShearSkills.front(world, player, range, PressureConfig.RELEASE_ANGLE)) {
			if (!steam(world, player, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			Vec3d away = target.getPos().subtract(player.getPos());
			Strikes.knockback(world, player, stack, target, push, away.x, away.z);
			if (pressure >= PressureConfig.HOT_PRESSURE) {
				target.setOnFireFor(3.0F);
			}
			if (pressure >= PressureConfig.RELEASE_STUN_AT) {
				Stuns.stunOnLanding(world, target, 1, PressureConfig.RELEASE_STUN);
			}
		}
		Vec3d look = player.getRotationVector();
		Vec3d from = vent(player);
		for (int i = 1; i <= 6 + pressure; i++) {
			double d = i * range / (6 + pressure);
			Vec3d at = from.add(look.multiply(d));
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 3, 0.15 + d * 0.06, 0.12 + d * 0.04,
					0.15 + d * 0.06, 0.05);
		}
		ShearSkills.play(world, from, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.2F, 0.7F);
		ShearSkills.play(world, from, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.25F, 2.0F);
		HitFeel.shake(player, 0.5F + pressure * 0.08F);
		setPressure(player, stack, 0);
		state.releaseReadyAt = world.getServer().getTicks() + PressureConfig.RELEASE_COOLDOWN;
		send(player, PressureAnim.RELEASE);
		refresh(player);
	}

	/** 예약된 배시를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		STAGGERED.values().removeIf(ready -> now >= ready);
		for (State state : java.util.List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new PressureStatePayload(0, PressureConfig.MAX_PRESSURE));
				continue;
			}
			if (state.pressure > 0 && now >= state.expires && now >= state.nextCool) { // 천천히 식는다.
				state.nextCool = now + PressureConfig.COOL_EVERY;
				state.pressure--;
				sync(state, state.sentMax < 0 ? PressureConfig.MAX_PRESSURE : state.sentMax);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					bash(world, state);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new PressureAnimPayload(player.getId(), anim);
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
