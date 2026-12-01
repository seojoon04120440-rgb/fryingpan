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

/** 휠 가속, 퀵 휠 슬래시, 휠 대시 컷 */
public final class WheelSkills {
	static final RegistryKey<DamageType> CUT =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("wheel_cut"));

	private static final class State {
		PlayerEntity player;
		int stacks;
		int expires;
		int swingReadyAt;
		int hitAt = -1;
		boolean left;
		ItemStack swingStack;
		/** 방금 휘둘러 휠이 도는 동안 */
		int spinUntil;
		int dashReadyAt;
		int dashTicks;
		boolean dashHit;
		ItemStack dashStack;
		ServerWorld dashWorld;
		Vec3d dashDirection;
		Vec3d dashLast;
		final Set<UUID> dashed = new HashSet<>();
		int sentStacks = -1;
		int sentMax = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 경직을 다시 줄 수 있는 때 */
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private WheelSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WheelSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					PizzaWheelItem.setLook(state.swingStack, PizzaWheelItem.IDLE);
				}
				if (state.dashStack != null) {
					PizzaWheelItem.setLook(state.dashStack, PizzaWheelItem.IDLE);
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
				&& player.getMainHandStack().isOf(FryingPanMod.PIZZA_WHEEL);
	}

	// ------------------------------------------------------------ 휠 가속

	public static int stacks(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.stacks : 0;
	}

	static int maxStacks(ItemStack stack) {
		return WheelConfig.MAX_STACKS
				+ WheelConfig.BEARING_STACKS * KitchenEnchants.level(stack, KitchenEnchants.BALL_BEARING);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int interval(int stacks) {
		return WheelConfig.INTERVAL - Math.min(stacks, WheelConfig.MAX_STACKS) / WheelConfig.STACKS_PER_STEP;
	}

	static void accelerate(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		state.stacks = MathHelper.clamp(state.stacks + amount, 0, maxStacks(stack));
		state.expires = player.getServer().getTicks() + WheelConfig.STACK_TICKS
				+ WheelConfig.BEARING_TICKS * KitchenEnchants.level(stack, KitchenEnchants.BALL_BEARING);
		sync(state, maxStacks(stack));
	}

	private static void sync(State state, int max) {
		if (state.stacks != state.sentStacks || max != state.sentMax) {
			state.sentStacks = state.stacks;
			state.sentMax = max;
			toSelf(state.player, new WheelStatePayload(state.stacks, max));
		}
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player || player.getMainHandStack() != stack
				|| player.getServer() == null) {
			return PizzaWheelItem.IDLE;
		}
		if (state.dashTicks > 0 || WheelShredder.isActive(player)) {
			return PizzaWheelItem.TURBO;
		}
		if (state.stacks >= WheelConfig.HOT_STACKS) {
			return PizzaWheelItem.TURBO;
		}
		return state.stacks > 0 || player.getServer().getTicks() < state.spinUntil
				? PizzaWheelItem.SPIN : PizzaWheelItem.IDLE;
	}

	/** 손에 든 휠의 모양을 지금 상태에 맞춘다. */
	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.PIZZA_WHEEL)) {
			PizzaWheelItem.setLook(held, lookOf(player, held));
		}
	}

	/** 짧게 멈칫하게 한다. 연속으로 묶이지 않게 같은 적은 잠깐 쉰다. */
	private static void stagger(ServerWorld world, LivingEntity target, int ticks) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + WheelConfig.STAGGER_EVERY);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	/** 휠로 한 번 긁는다: 근접 피해 + 가속만큼의 절단 피해, 출혈과 경직. 방패에 막히면 false */
	private static boolean cut(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target,
			float damage, int stacks) {
		target.timeUntilRegen = 0;
		if (!Strikes.hit(world, player, stack, target, damage)) {
			return false;
		}
		float extra = WheelConfig.STACK_PIERCE * stacks;
		if (stacks > 0) {
			extra += WheelConfig.HONE_PIERCE * KitchenEnchants.level(stack, KitchenEnchants.WHEEL_HONE);
		}
		if (extra > 0.0F && target.isAlive()) {
			slice(world, player, stack, target, extra);
		}
		if (target.isAlive()) {
			boolean hot = stacks >= WheelConfig.HOT_STACKS;
			Vec3d away = target.getPos().subtract(player.getPos());
			Strikes.knockback(world, player, stack, target, WheelConfig.KNOCKBACK, away.x, away.z);
			PizzaSkills.bleed(world, player, target, hot ? 2 : 1);
			stagger(world, target, hot ? WheelConfig.HOT_STAGGER : WheelConfig.STAGGER);
		}
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 + stacks, 0.2, 0.25, 0.2, 0.4);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.0);
		return true;
	}

	/** 방어구를 무시하고 밀치지 않는 절단 피해 */
	static boolean slice(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, CUT, amount);
		Strikes.weapon = null;
		return damaged;
	}

	// ------------------------------------------------------------ 좌클릭

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| WheelShredder.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.dashTicks > 0 || now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + interval(state.stacks) - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + WheelConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.spinUntil = now + 14;
		state.left = !state.left; // 좌우로 번갈아 긁는다.
		refresh(player);
		send(player, state.left ? WheelAnim.SLASH_LEFT : WheelAnim.SLASH_RIGHT);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.4F,
				1.6F + 0.06F * state.stacks);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, 1.5F);
	}

	private static void slash(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int stacks = state.stacks;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, WheelConfig.RANGE, WheelConfig.ANGLE)) {
			hit |= cut(world, player, stack, target, WheelConfig.DAMAGE, stacks);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(WheelConfig.RANGE - 1.0));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (hit) {
			accelerate(player, stack, 1);
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.8F, 1.6F);
			HitFeel.shake(player, 0.45F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 휠 대시 컷

	static boolean dash(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| WheelShredder.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.dashTicks > 0) {
			return false;
		}
		if (now < state.dashReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.wheel_dash_wait",
					(state.dashReadyAt - now + 19) / 20).formatted(Formatting.GRAY), true);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		state.dashReadyAt = now + WheelConfig.DASH_COOLDOWN
				- WheelConfig.STEP_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.QUICK_STEP);
		state.hitAt = -1;
		state.dashTicks = WheelConfig.DASH_TICKS;
		state.dashHit = false;
		state.dashStack = stack;
		state.dashWorld = world;
		state.dashDirection = Vec3d.fromPolar(0.0F, player.getYaw());
		state.dashLast = player.getPos();
		state.dashed.clear();
		PizzaWheelItem.setLook(stack, PizzaWheelItem.TURBO);
		toSelf(player, new WheelDashPayload(WheelConfig.DASH_TICKS, state.dashDirection.x, state.dashDirection.z));
		send(player, WheelAnim.DASH);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.6F, 1.8F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.9F, 1.7F);
		return true;
	}

	private static void rush(State state) {
		PlayerEntity player = state.player;
		ServerWorld world = state.dashWorld;
		player.onLanding();
		Vec3d from = state.dashLast;
		Vec3d to = player.getPos().add(state.dashDirection.multiply(WheelConfig.DASH_AHEAD));
		state.dashLast = player.getPos();
		float damage = WheelConfig.DASH_DAMAGE
				+ WheelConfig.STEP_DAMAGE * KitchenEnchants.level(state.dashStack, KitchenEnchants.QUICK_STEP);
		for (LivingEntity target : Targets.find(world, player,
				new Box(from, to).expand(WheelConfig.DASH_WIDTH + 1.0, 1.5, WheelConfig.DASH_WIDTH + 1.0), true)) {
			if (state.dashed.contains(target.getUuid()) || !ShearSkills.mayHit(player, target)
					|| PizzaSkills.flatDistance(target.getPos(), from, to)
							> WheelConfig.DASH_WIDTH + target.getWidth() / 2.0
					|| target.getBoundingBox().maxY < player.getY() - 0.5
					|| target.getBoundingBox().minY > player.getY() + 2.5) {
				continue;
			}
			state.dashed.add(target.getUuid());
			if (cut(world, player, state.dashStack, target, damage, state.stacks)) {
				accelerate(player, state.dashStack, 1);
				state.dashHit = true;
				ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.9F, 1.5F);
				HitFeel.shake(player, 0.7F);
			}
		}
		Vec3d wheel = player.getPos().add(state.dashDirection.multiply(1.0)).add(0.0, 0.6, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, wheel.x, wheel.y - 0.4, wheel.z, 4, 0.15, 0.05, 0.15, 0.35);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, wheel.x, wheel.y, wheel.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (--state.dashTicks <= 0) {
			boolean hit = state.dashHit;
			endDash(state);
			if (hit) { // 치고 빠지기: 바로 다음 베기가 나가고 발이 빨라진다.
				state.swingReadyAt = 0;
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, WheelConfig.DASH_SPEED_EFFECT, 0));
			}
		}
	}

	private static void endDash(State state) {
		state.dashTicks = 0;
		if (state.dashStack != null) {
			ItemStack stack = state.dashStack;
			state.dashStack = null;
			PizzaWheelItem.setLook(stack, lookOf(state.player, stack));
		}
		toSelf(state.player, new WheelDashPayload(0, 0.0, 0.0));
	}

	/** 돌진과 예약된 베기를 바로 멈춘다. */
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
		STAGGERED.values().removeIf(ready -> now >= ready);
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				cancel(player);
				STATES.remove(player.getUuid(), state);
				toSelf(player, new WheelStatePayload(0, WheelConfig.MAX_STACKS));
				continue;
			}
			if (state.stacks > 0 && now >= state.expires) {
				state.stacks = 0;
				sync(state, state.sentMax < 0 ? WheelConfig.MAX_STACKS : state.sentMax);
				refresh(player);
			}
			if (state.spinUntil != 0 && now >= state.spinUntil) {
				state.spinUntil = 0;
				if (state.swingStack != null) { // 휘두른 휠이 손을 떠났어도 멈춘다.
					PizzaWheelItem.setLook(state.swingStack, lookOf(player, state.swingStack));
				}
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
		CustomPayload payload = new WheelAnimPayload(player.getId(), anim);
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
