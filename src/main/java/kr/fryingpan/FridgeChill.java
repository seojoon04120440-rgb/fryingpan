package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 냉기 중첩과 결빙. 쌓일수록 이동·공격이 느려지고, 가득 차면 잠깐 얼어붙는다. */
public final class FridgeChill {
	private static final Identifier SPEED = FryingPanMod.id("fridge_chill_speed");
	private static final Identifier SWING = FryingPanMod.id("fridge_chill_swing");
	static final ParticleEffect ICE =
			new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());

	private static final class State {
		LivingEntity target;
		int stacks;
		int expiresAt;
		int frozenUntil;
		int freezeAgainAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private FridgeChill() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FridgeChill::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> slow(state.target, 0));
			STATES.clear();
		});
	}

	private static State find(LivingEntity target) {
		State state = STATES.get(target.getUuid());
		return state != null && state.target == target ? state : null;
	}

	/** 지금 쌓인 냉기 중첩 */
	public static int stacks(LivingEntity target) {
		State state = find(target);
		return state == null ? 0 : state.stacks;
	}

	public static boolean isFrozen(LivingEntity target) {
		State state = find(target);
		return state != null && target.getServer() != null && target.getServer().getTicks() < state.frozenUntil;
	}

	/** 냉기를 맞기 전 상태에 따른 추가 피해 */
	static float bonus(int deepFreeze, LivingEntity target) {
		int stacks = stacks(target);
		float bonus = FridgeConfig.CHILL_DAMAGE * stacks;
		if (isFrozen(target) || stacks >= FridgeConfig.HIGH_CHILL) {
			bonus += FridgeConfig.FROZEN_DAMAGE + FridgeConfig.DEEP_FREEZE_DAMAGE * deepFreeze;
		}
		return bonus;
	}

	private static State state(LivingEntity target) {
		State state = find(target);
		if (state == null) {
			state = new State();
			state.target = target;
			STATES.put(target.getUuid(), state);
		}
		return state;
	}

	/** 중첩을 더한다. 가득 차면 얼린다. */
	static void add(ServerWorld world, LivingEntity target, int amount, int deepFreeze) {
		if (!target.isAlive()) {
			return;
		}
		State state = state(target);
		int now = world.getServer().getTicks();
		if (now < state.frozenUntil) {
			return; // 얼어 있는 동안은 더 쌓이지 않는다.
		}
		state.stacks = Math.min(FridgeConfig.MAX_CHILL, state.stacks + amount);
		state.expiresAt = now + FridgeConfig.CHILL_TICKS;
		if (state.stacks >= FridgeConfig.MAX_CHILL) {
			if (now >= state.freezeAgainAt) {
				freeze(world, target, FridgeConfig.FREEZE_TICKS + FridgeConfig.DEEP_FREEZE_TICKS * deepFreeze,
						FridgeConfig.FREEZE_DELAY);
				return;
			}
			state.stacks = FridgeConfig.MAX_CHILL - 1;
		}
		slow(target, state.stacks);
	}

	/** delay 틱 뒤(착지하면) ticks 동안 얼린다. 보스는 느려지기만 한다. */
	static void freeze(ServerWorld world, LivingEntity target, int ticks, int delay) {
		if (!target.isAlive()) {
			return;
		}
		State state = state(target);
		int now = world.getServer().getTicks();
		state.stacks = FridgeConfig.MAX_CHILL;
		state.frozenUntil = Math.max(state.frozenUntil, now + delay + ticks);
		state.freezeAgainAt = state.frozenUntil + FridgeConfig.FREEZE_AGAIN;
		state.expiresAt = state.frozenUntil + FridgeConfig.CHILL_TICKS;
		slow(target, state.stacks);
		Stuns.stunOnLanding(world, target, delay, ticks);
		target.setFrozenTicks(Math.max(target.getFrozenTicks(), target.getMinFreezeDamageTicks()));
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ICE, at.x, at.y, at.z, 24, 0.35, 0.5, 0.35, 0.1);
		ShearSkills.play(world, at, SoundEvents.BLOCK_GLASS_PLACE, 1.2F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 0.8F, 0.8F);
	}

	private static void slow(LivingEntity target, int stacks) {
		modifier(target, EntityAttributes.MOVEMENT_SPEED, SPEED, stacks);
		modifier(target, EntityAttributes.ATTACK_SPEED, SWING, stacks);
	}

	private static void modifier(LivingEntity target, RegistryEntry<EntityAttribute> attribute, Identifier id,
			int stacks) {
		EntityAttributeInstance instance = target.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		instance.removeModifier(id);
		if (stacks > 0) {
			instance.addTemporaryModifier(new EntityAttributeModifier(id, -FridgeConfig.CHILL_SLOW * stacks,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			LivingEntity target = state.target;
			boolean thawed = state.frozenUntil > 0 && now >= state.frozenUntil;
			if (thawed) { // 녹으면 조금만 남는다.
				state.frozenUntil = 0;
				state.stacks = FridgeConfig.CHILL_AFTER_FREEZE;
				state.expiresAt = now + FridgeConfig.CHILL_TICKS;
				slow(target, state.stacks);
			}
			if (target.isRemoved() || !target.isAlive() || (state.stacks > 0 && now >= state.expiresAt)) {
				slow(target, 0);
				state.stacks = 0;
			}
			// 중첩이 없어도 다시 얼지 않는 시간은 기억해 둔다.
			if (target.isRemoved() || !target.isAlive() || (state.stacks == 0 && now >= state.freezeAgainAt)) {
				STATES.remove(target.getUuid(), state);
				continue;
			}
			if (target.getWorld() instanceof ServerWorld world) {
				if (now < state.frozenUntil && now % 4 == 0) {
					world.spawnParticles(ICE, target.getX(), target.getBodyY(0.5), target.getZ(), 8,
							target.getWidth() * 0.5, target.getHeight() * 0.35, target.getWidth() * 0.5, 0.0);
				} else if (state.stacks > 0 && now % 8 == 0) {
					world.spawnParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getBodyY(0.7), target.getZ(),
							state.stacks, 0.3, 0.4, 0.3, 0.01);
				}
			}
		}
	}
}
