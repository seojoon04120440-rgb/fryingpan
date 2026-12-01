package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 회전 토크, 찌르기·긁어베기, 휠 돌진 */
public final class PizzaSkills {
	static final RegistryKey<DamageType> SLICE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("pizza_slice"));

	private static final class State {
		PlayerEntity player;
		int torque;
		int decayAt;
		double walked;
		Vec3d walkedFrom;
		int swingReadyAt;
		int hitAt = -1;
		boolean thrust;
		ItemStack swingStack;
		int dashReadyAt;
		int dashTicks;
		ItemStack dashStack;
		ServerWorld dashWorld;
		Vec3d dashDirection;
		Vec3d dashLast;
		final Set<UUID> dashed = new HashSet<>();
		int sentTorque = -1;
		int sentMax = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private PizzaSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PizzaSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.dashStack != null) {
					PizzaCutterItem.setLook(state.dashStack, PizzaCutterItem.NORMAL);
				}
			});
			STATES.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.PIZZA_CUTTER);
	}

	// ------------------------------------------------------------ 회전 토크

	public static int torque(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.torque : 0;
	}

	static int maxTorque(ItemStack stack) {
		return PizzaConfig.TORQUE_MAX
				+ PizzaConfig.HIGH_TORQUE * KitchenEnchants.level(stack, KitchenEnchants.HIGH_TORQUE_MOTOR);
	}

	static void charge(PlayerEntity player, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		ItemStack held = player.getMainHandStack();
		int max = held.isOf(FryingPanMod.PIZZA_CUTTER) ? maxTorque(held) : PizzaConfig.TORQUE_MAX;
		state.torque = MathHelper.clamp(state.torque + amount, 0, max);
		if (amount > 0) {
			state.decayAt = player.getServer().getTicks() + PizzaConfig.DECAY_AFTER;
		}
		sync(state, max);
		refresh(player);
	}

	/** 들고 걸은 거리만큼 토크가 쌓인다. */
	static void walk(PlayerEntity player) {
		State state = state(player);
		Vec3d now = player.getPos();
		if (state.walkedFrom != null && !player.hasVehicle()) {
			double step = Math.hypot(now.x - state.walkedFrom.x, now.z - state.walkedFrom.z);
			if (step < 3.0) { // 순간이동은 세지 않는다.
				state.walked += step;
			}
		}
		state.walkedFrom = now;
		if (state.walked >= PizzaConfig.WALK_STEP) {
			state.walked -= PizzaConfig.WALK_STEP;
			charge(player, 1);
		}
	}

	private static void sync(State state, int max) {
		if (state.torque != state.sentTorque || max != state.sentMax) {
			state.sentTorque = state.torque;
			state.sentMax = max;
			toSelf(state.player, new PizzaTorquePayload(state.torque, max));
		}
	}

	/** 손에 든 커터의 모양을 지금 상태에 맞춘다. */
	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.PIZZA_CUTTER)) {
			PizzaCutterItem.setLook(held, lookOf(player, held));
		}
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (PizzaBoomerang.isThrown(player, stack)) {
			return PizzaCutterItem.HANDLE;
		}
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && player.getMainHandStack() == stack
				&& (state.dashTicks > 0 || state.torque >= PizzaConfig.TURBO_TORQUE)
				? PizzaCutterItem.TURBO : PizzaCutterItem.NORMAL;
	}

	/**
	 * 회전 날로 한 번 벤다: 근접 피해 + 토크만큼의 절단 피해와 밀치기, 토크가 높으면 출혈과 경직.
	 * 방패에 막히면 false.
	 */
	static boolean cut(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float damage,
			float pierce, double knockback, int torque) {
		target.timeUntilRegen = 0;
		if (!Strikes.hit(world, player, stack, target, damage)) {
			return false;
		}
		float extra = pierce + PizzaConfig.TORQUE_PIERCE * torque;
		if (torque > 0) {
			extra += PizzaConfig.SHARP_PIERCE * KitchenEnchants.level(stack, KitchenEnchants.SHARP_TEETH);
		}
		if (extra > 0.0F && target.isAlive()) {
			Strikes.weapon = stack;
			ShearSkills.pierce(world, player, target, SLICE, extra);
			Strikes.weapon = null;
		}
		if (target.isAlive()) {
			Vec3d away = target.getPos().subtract(player.getPos());
			Strikes.knockback(world, player, stack, target,
					knockback + PizzaConfig.TORQUE_KNOCKBACK * torque, away.x, away.z);
			if (torque >= PizzaConfig.BLEED_TORQUE) {
				bleed(world, player, target, 1);
				Stuns.stunOnLanding(world, target, 3, PizzaConfig.STAGGER); // 밀려난 뒤 땅에서 잠깐 멈춘다.
			}
		}
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6 + torque, 0.2, 0.25, 0.2, 0.5);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.0);
		return true;
	}

	static void bleed(ServerWorld world, PlayerEntity player, LivingEntity target, int amount) {
		CleaverBleed.add(world, player, new CleaverBleed.ItemStackLevel(0), target, amount);
	}

	// ------------------------------------------------------------ 좌클릭

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| PizzaBoomerang.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.dashTicks > 0 || now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + PizzaConfig.SLASH_INTERVAL - 2; // 통신 지연을 조금 봐준다.
		state.hitAt = now + PizzaConfig.SLASH_HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.thrust = !state.thrust; // 찌르기와 긁어베기를 번갈아
		send(player, state.thrust ? PizzaAnim.THRUST : PizzaAnim.SLASH);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.6F, 1.8F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 1.1F);
	}

	private static void slash(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		double range = (state.thrust ? PizzaConfig.THRUST_RANGE : PizzaConfig.SLASH_RANGE)
				+ PizzaConfig.LONG_REACH * KitchenEnchants.level(stack, KitchenEnchants.LONG_SHAFT);
		int torque = state.torque;
		float spent = torque >= PizzaConfig.SPEND ? PizzaConfig.SPEND_PIERCE : 0.0F;
		int hits = 0;
		for (LivingEntity target : ShearSkills.front(world, player, range,
				state.thrust ? PizzaConfig.THRUST_ANGLE : PizzaConfig.SLASH_ANGLE)) {
			if (!cut(world, player, stack, target, PizzaConfig.SLASH_DAMAGE, spent, PizzaConfig.KNOCKBACK, torque)) {
				continue;
			}
			hits++;
			if (spent > 0.0F && torque < PizzaConfig.BLEED_TORQUE) {
				bleed(world, player, target, 1); // 높은 토크에서는 cut 이 이미 출혈을 남긴다.
			}
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(range - 0.8));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (hits > 0) {
			charge(player, PizzaConfig.HIT_GAIN - (spent > 0.0F ? PizzaConfig.SPEND : 0));
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.3F);
			HitFeel.shake(player, 0.6F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 휠 돌진

	static boolean dash(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| PizzaBoomerang.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.dashTicks > 0) {
			return false;
		}
		if (now < state.dashReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.pizza_dash_wait",
					(state.dashReadyAt - now + 19) / 20).formatted(Formatting.GRAY), true);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		state.dashReadyAt = now + PizzaConfig.DASH_COOLDOWN
				- PizzaConfig.LONG_DASH_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.LONG_SHAFT);
		state.hitAt = -1;
		state.dashTicks = PizzaConfig.DASH_TICKS;
		state.dashStack = stack;
		state.dashWorld = world;
		state.dashDirection = Vec3d.fromPolar(0.0F, player.getYaw());
		state.dashLast = player.getPos();
		state.dashed.clear();
		PizzaCutterItem.setLook(stack, PizzaCutterItem.TURBO);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, PizzaConfig.DASH_TICKS + 4, 1,
				false, false, true));
		toSelf(player, new PizzaDashPayload(PizzaConfig.DASH_TICKS, state.dashDirection.x, state.dashDirection.z));
		send(player, PizzaAnim.DASH);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.8F, 1.4F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 1.2F, 1.4F);
		return true;
	}

	private static void rush(State state) {
		PlayerEntity player = state.player;
		ServerWorld world = state.dashWorld;
		player.onLanding();
		Vec3d from = state.dashLast;
		Vec3d to = player.getPos().add(state.dashDirection.multiply(PizzaConfig.DASH_AHEAD));
		state.dashLast = player.getPos();
		for (LivingEntity target : Targets.find(world, player,
				new Box(from, to).expand(PizzaConfig.DASH_WIDTH + 1.0, 1.5, PizzaConfig.DASH_WIDTH + 1.0), true)) {
			if (state.dashed.contains(target.getUuid()) || !ShearSkills.mayHit(player, target)
					|| flatDistance(target.getPos(), from, to) > PizzaConfig.DASH_WIDTH + target.getWidth() / 2.0
					|| target.getBoundingBox().maxY < player.getY() - 0.5
					|| target.getBoundingBox().minY > player.getY() + 2.5) {
				continue;
			}
			state.dashed.add(target.getUuid());
			if (cut(world, player, state.dashStack, target, PizzaConfig.DASH_DAMAGE, 0.0F,
					PizzaConfig.KNOCKBACK + PizzaConfig.DASH_KNOCKBACK, state.torque)) {
				charge(player, 1);
				ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 1.2F);
				HitFeel.shake(player, 0.8F);
			}
		}
		// 바닥을 긁는 불꽃과 금속 궤적
		Vec3d wheel = player.getPos().add(state.dashDirection.multiply(1.4)).add(0.0, 0.5, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, wheel.x, wheel.y - 0.35, wheel.z, 5, 0.15, 0.05, 0.15, 0.4);
		if (state.dashTicks % 2 == 0) {
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, wheel.x, wheel.y, wheel.z, 1, 0.1, 0.1, 0.1, 0.0);
		}
		if (--state.dashTicks <= 0) {
			endDash(state);
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, PizzaConfig.DASH_SPEED_EFFECT, 1));
		}
	}

	/** 점 p 와 선분 a-b 의 수평 거리 */
	static double flatDistance(Vec3d p, Vec3d a, Vec3d b) {
		double x = b.x - a.x;
		double z = b.z - a.z;
		double length = x * x + z * z;
		double s = length < 1.0E-6 ? 0.0 : MathHelper.clamp(((p.x - a.x) * x + (p.z - a.z) * z) / length, 0.0, 1.0);
		return Math.hypot(p.x - a.x - x * s, p.z - a.z - z * s);
	}

	private static void endDash(State state) {
		state.dashTicks = 0;
		if (state.dashStack != null) {
			PizzaCutterItem.setLook(state.dashStack, state.torque >= PizzaConfig.TURBO_TORQUE
					&& state.player.getMainHandStack() == state.dashStack
					? PizzaCutterItem.TURBO : PizzaCutterItem.NORMAL);
			state.dashStack = null;
		}
		toSelf(state.player, new PizzaDashPayload(0, 0.0, 0.0));
	}

	/** 돌진과 예약된 참격을 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
			if (state.dashTicks > 0) {
				endDash(state);
			}
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				cancel(player);
				STATES.remove(player.getUuid(), state);
				toSelf(player, new PizzaTorquePayload(0, PizzaConfig.TORQUE_MAX));
				continue;
			}
			if (state.torque > 0 && now >= state.decayAt) {
				state.decayAt = now + PizzaConfig.DECAY_INTERVAL;
				state.torque--;
				sync(state, state.sentMax < 0 ? PizzaConfig.TORQUE_MAX : state.sentMax);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					slash(world, state);
				}
			}
			if (state.dashTicks > 0) {
				if (!usable(player) || player.getMainHandStack() != state.dashStack || world != state.dashWorld
						|| player.hasVehicle()) {
					endDash(state);
				} else {
					rush(state);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new PizzaAnimPayload(player.getId(), anim);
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
