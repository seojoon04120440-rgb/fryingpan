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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 모터 RPM, 헤비 슬래시, 풀 스로틀 그라인드 */
public final class ChainsawSkills {
	static final RegistryKey<DamageType> CUT =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("chainsaw_cut"));

	private static final class State {
		PlayerEntity player;
		int stacks;
		int expires;
		int swingReadyAt;
		int hitAt = -1;
		boolean vertical;
		ItemStack swingStack;
		/** 방금 휘둘러 체인이 도는 동안 */
		int spinUntil;
		/** 마지막으로 그라인드를 한 틱 */
		int grindAt = -10;
		int grindHits;
		int sentStacks = -1;
		int sentMax = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 경직을 다시 줄 수 있는 때 */
	private static final Map<UUID, Integer> STAGGERED = new HashMap<>();

	private ChainsawSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ChainsawSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> {
				if (state.swingStack != null) {
					ElectricChainsawItem.setLook(state.swingStack, ElectricChainsawItem.IDLE);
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
				&& player.getMainHandStack().isOf(FryingPanMod.ELECTRIC_CHAINSAW);
	}

	static boolean canGrind(PlayerEntity player) {
		return usable(player) && !ChainsawReaper.isActive(player) && !player.hasVehicle();
	}

	// ------------------------------------------------------------ 모터 RPM

	public static int stacks(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.stacks : 0;
	}

	static int maxStacks(ItemStack stack) {
		return ChainsawConfig.MAX_STACKS
				+ ChainsawConfig.OVERHEAT_STACKS * KitchenEnchants.level(stack, KitchenEnchants.OVERHEATED_MOTOR);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int interval(int stacks) {
		return ChainsawConfig.INTERVAL - Math.min(stacks, ChainsawConfig.MAX_STACKS) / ChainsawConfig.STACKS_PER_STEP;
	}

	static void accelerate(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		state.stacks = MathHelper.clamp(state.stacks + amount, 0, maxStacks(stack));
		state.expires = player.getServer().getTicks() + ChainsawConfig.STACK_TICKS
				+ ChainsawConfig.OVERHEAT_TICKS * KitchenEnchants.level(stack, KitchenEnchants.OVERHEATED_MOTOR);
		sync(state, maxStacks(stack));
	}

	private static void sync(State state, int max) {
		if (state.stacks != state.sentStacks || max != state.sentMax) {
			state.sentStacks = state.stacks;
			state.sentMax = max;
			toSelf(state.player, new ChainsawStatePayload(state.stacks, max));
		}
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		State state = STATES.get(player.getUuid());
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return ElectricChainsawItem.IDLE;
		}
		if (ChainsawReaper.isActive(player)) {
			return ElectricChainsawItem.TURBO;
		}
		if (state == null || state.player != player) {
			return ElectricChainsawItem.IDLE;
		}
		int now = player.getServer().getTicks();
		if (now - state.grindAt <= 2 || state.stacks >= ChainsawConfig.HOT_STACKS) {
			return ElectricChainsawItem.TURBO;
		}
		return state.stacks > 0 || now < state.spinUntil ? ElectricChainsawItem.SPIN : ElectricChainsawItem.IDLE;
	}

	/** 손에 든 전기톱의 모양을 지금 상태에 맞춘다. */
	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.ELECTRIC_CHAINSAW)) {
			ElectricChainsawItem.setLook(held, lookOf(player, held));
		}
	}

	/** 짧게 멈칫하게 한다. 연속으로 묶이지 않게 같은 적은 잠깐 쉰다. */
	static void stagger(ServerWorld world, LivingEntity target, int ticks, int every) {
		int now = world.getServer().getTicks();
		Integer ready = STAGGERED.get(target.getUuid());
		if (ready == null || now >= ready) {
			STAGGERED.put(target.getUuid(), now + every);
			Stuns.stunOnLanding(world, target, 1, ticks);
		}
	}

	/** 방어구를 무시하고 밀치지 않는 절단 피해 */
	static boolean slice(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, CUT, amount);
		Strikes.weapon = null;
		return damaged;
	}

	/** RPM 에 비례하는 절단 피해 (면도날 체인이 있으면 더) */
	static float rpmPierce(ItemStack stack, int stacks) {
		return stacks * (ChainsawConfig.STACK_PIERCE
				+ ChainsawConfig.RAZOR_PIERCE * KitchenEnchants.level(stack, KitchenEnchants.RAZOR_CHAIN));
	}

	private static void sparks(ServerWorld world, LivingEntity target, int stacks) {
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 5 + stacks, 0.2, 0.25, 0.2, 0.45);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 7, 0.2, 0.3, 0.2, 0.0);
	}

	// ------------------------------------------------------------ 좌클릭: 헤비 슬래시

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| ChainsawReaper.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + interval(state.stacks) - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + ChainsawConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.spinUntil = now + 20;
		state.vertical = !state.vertical; // 가로 베기와 세로 내려베기를 번갈아 한다.
		refresh(player);
		send(player, state.vertical ? ChainsawAnim.SLASH_VERTICAL : ChainsawAnim.SLASH_HORIZONTAL);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.7F, 1.1F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.7F);
	}

	private static void slash(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int stacks = state.stacks;
		boolean hot = stacks >= ChainsawConfig.HOT_STACKS;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, ChainsawConfig.RANGE, ChainsawConfig.ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, ChainsawConfig.DAMAGE)) {
				continue; // 방패에 막혔다.
			}
			hit = true;
			float extra = rpmPierce(stack, stacks);
			if (extra > 0.0F && target.isAlive()) {
				slice(world, player, stack, target, extra);
			}
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, ChainsawConfig.KNOCKBACK, away.x, away.z);
				PizzaSkills.bleed(world, player, target, 1 + (hot ? 1 : 0)
						+ ChainsawConfig.LACERATION_BLEED * KitchenEnchants.level(stack, KitchenEnchants.DEEP_LACERATION));
				if (stacks >= ChainsawConfig.ARMOR_STACKS) {
					Tenderize.add(world, target, ChainsawConfig.ARMOR_AMOUNT, ChainsawConfig.ARMOR_TICKS);
				}
				stagger(world, target, ChainsawConfig.STAGGER, ChainsawConfig.STAGGER_EVERY);
			}
			sparks(world, target, stacks);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.4, 0.0)
				.add(player.getRotationVector().multiply(ChainsawConfig.RANGE - 1.2));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 2, 0.5, 0.2, 0.5, 0.0);
		if (hit) {
			accelerate(player, stack, 1);
			refresh(player);
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.8F);
			ShearSkills.play(world, tip, SoundEvents.BLOCK_GRINDSTONE_USE, 0.9F, 0.8F);
			HitFeel.shake(player, 0.9F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 풀 스로틀 그라인드

	/** 우클릭을 누르고 있는 매 틱. false 면 그만 갈아야 한다. */
	static boolean grind(ServerWorld world, PlayerEntity player, ItemStack stack, int elapsed) {
		if (!canGrind(player) || player.getMainHandStack() != stack) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		state.grindAt = now;
		state.hitAt = -1;
		state.spinUntil = now + 10;
		refresh(player);
		if (elapsed % ChainsawConfig.SELF_SLOW_TICKS == 0) { // 갈고 있는 동안은 걸음이 무겁다.
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
					ChainsawConfig.SELF_SLOW_TICKS + 4, 0, false, false, false));
		}
		if (elapsed % 4 == 0) {
			ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.45F,
					1.7F + 0.04F * state.stacks);
		}
		if (elapsed < 3 || elapsed % ChainsawConfig.GRIND_INTERVAL != 0) {
			return true;
		}
		int stacks = state.stacks;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, ChainsawConfig.GRIND_RANGE,
				ChainsawConfig.GRIND_ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, ChainsawConfig.GRIND_DAMAGE)) {
				continue;
			}
			hit = true;
			float extra = rpmPierce(stack, stacks);
			if (extra > 0.0F && target.isAlive()) {
				slice(world, player, stack, target, extra);
			}
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, ChainsawConfig.GRIND_PUSH, away.x, away.z);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ChainsawConfig.GRIND_SLOW_TICKS, 2));
				stagger(world, target, ChainsawConfig.GRIND_STAGGER, ChainsawConfig.STAGGER_EVERY / 2);
				if (state.grindHits % ChainsawConfig.GRIND_BLEED_EVERY == 0) {
					PizzaSkills.bleed(world, player, target, 1);
				}
				if (stacks >= ChainsawConfig.ARMOR_STACKS) {
					Tenderize.add(world, target, ChainsawConfig.ARMOR_AMOUNT, ChainsawConfig.ARMOR_TICKS);
				}
			}
			sparks(world, target, stacks);
		}
		Vec3d tip = player.getEyePos().add(0.0, -0.5, 0.0)
				.add(player.getRotationVector().multiply(ChainsawConfig.GRIND_RANGE - 0.6));
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, hit ? 4 : 1, 0.3, 0.2, 0.3, 0.3);
		if (hit) {
			state.grindHits++;
			if (state.grindHits % ChainsawConfig.GRIND_STACK_EVERY == 0) {
				accelerate(player, stack, 1);
			}
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.35F, 1.8F);
			HitFeel.shake(player, 0.25F);
		}
		return true;
	}

	static void grindEnd(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.grindAt = -10;
			state.grindHits = 0;
		}
		refresh(player);
	}

	/** 예약된 베기를 바로 멈춘다. */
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
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new ChainsawStatePayload(0, ChainsawConfig.MAX_STACKS));
				continue;
			}
			if (state.stacks > 0 && now >= state.expires) {
				state.stacks = 0;
				sync(state, state.sentMax < 0 ? ChainsawConfig.MAX_STACKS : state.sentMax);
				refresh(player);
			}
			if (state.spinUntil != 0 && now >= state.spinUntil) {
				state.spinUntil = 0;
				if (state.swingStack != null) { // 휘두른 전기톱이 손을 떠났어도 멈춘다.
					ElectricChainsawItem.setLook(state.swingStack, lookOf(player, state.swingStack));
				}
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					slash(world, state);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new ChainsawAnimPayload(player.getId(), anim);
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
