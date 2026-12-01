package kr.fryingpan;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import kr.fryingpan.mixin.CreeperFuseAccessor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

/** EMP 의 마비(느려짐)와 완전 기절(AI 정지, 행동 불가) */
public final class Stuns {
	private static final String TAG = "fryingpan_stunned";
	private static final Identifier SPEED = FryingPanMod.id("emp_stun_speed");
	private static final Identifier JUMP = FryingPanMod.id("emp_stun_jump");

	private static final class State {
		LivingEntity target;
		int paralyzedUntil;
		int stunnedUntil;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 착지를 기다렸다가 거는 기절 */
	private record Landing(LivingEntity target, int from, int latest, int ticks) {
	}

	private static final List<Landing> LANDINGS = new ArrayList<>();
	private static final int LANDING_WAIT = 20;

	private Stuns() {
	}

	static void register() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> block(player));
		UseItemCallback.EVENT.register((player, world, hand) -> block(player));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> block(player));
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> block(player));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.getAttacker() instanceof LivingEntity attacker && isStunned(attacker)));
		// 비정상 종료로 AI 가 꺼진 채 저장된 몹은 불러올 때 되살린다.
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof MobEntity mob && mob.getCommandTags().contains(TAG) && !STATES.containsKey(mob.getUuid())) {
				mob.setAiDisabled(false);
				mob.removeCommandTag(TAG);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int now = server.getTicks();
			STATES.values().removeIf(state -> !update(state, now));
			land(now);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(Stuns::release);
			STATES.clear();
			LANDINGS.clear();
		});
	}

	private static ActionResult block(PlayerEntity player) {
		return !player.getWorld().isClient && isStunned(player) ? ActionResult.FAIL : ActionResult.PASS;
	}

	public static boolean isStunned(LivingEntity entity) {
		State state = STATES.get(entity.getUuid());
		return state != null && state.target == entity && entity.getServer() != null
				&& entity.getServer().getTicks() < state.stunnedUntil;
	}

	static boolean isParalyzed(LivingEntity entity) {
		State state = STATES.get(entity.getUuid());
		return state != null && state.target == entity && entity.getServer() != null
				&& entity.getServer().getTicks() < state.paralyzedUntil;
	}

	private static State state(LivingEntity target) {
		State state = STATES.get(target.getUuid());
		if (state == null || state.target != target) {
			state = new State();
			state.target = target;
			STATES.put(target.getUuid(), state);
		}
		return state;
	}

	/** 이동·공격 속도가 크게 느려진다. */
	static void paralyze(ServerWorld world, LivingEntity target, int ticks) {
		State state = state(target);
		state.paralyzedUntil = Math.max(state.paralyzedUntil, world.getServer().getTicks() + ticks);
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 3));
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, ticks, 2));
	}

	/** 완전 기절. 보스는 마비만 걸린다. */
	static void stun(ServerWorld world, LivingEntity target, int ticks) {
		EntityType<?> type = target.getType();
		if (!target.isAlive()) {
			return;
		}
		if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN
				|| type == EntityType.ELDER_GUARDIAN || type == KitchenBoss.MAD_CHEF) {
			paralyze(world, target, ticks);
			return;
		}
		State state = state(target);
		state.stunnedUntil = Math.max(state.stunnedUntil, world.getServer().getTicks() + ticks);
		target.stopUsingItem();
		modifier(target, EntityAttributes.MOVEMENT_SPEED, SPEED, true);
		modifier(target, EntityAttributes.JUMP_STRENGTH, JUMP, true);
		if (target instanceof MobEntity mob && !mob.isAiDisabled()) {
			mob.addCommandTag(TAG);
			mob.setAiDisabled(true);
		}
		calm(target);
	}

	/**
	 * delay 틱이 지나고 대상이 땅에 닿으면 기절시킨다. (최대 1초 더 기다린다)
	 * 밀치거나 띄운 직후에 기절시키면 AI 가 꺼져 공중에 멈추기 때문이다.
	 */
	static void stunOnLanding(ServerWorld world, LivingEntity target, int delay, int ticks) {
		int now = world.getServer().getTicks();
		LANDINGS.add(new Landing(target, now + delay, now + delay + LANDING_WAIT, ticks));
	}

	private static void land(int now) {
		for (Landing landing : List.copyOf(LANDINGS)) {
			if (now >= landing.from() && (landing.target().isOnGround() || now >= landing.latest())) {
				LANDINGS.remove(landing);
				if (landing.target().isAlive() && landing.target().getWorld() instanceof ServerWorld world) {
					stun(world, landing.target(), landing.ticks());
				}
			}
		}
	}

	/** 기절을 바로 푼다. */
	static void free(LivingEntity target) {
		State state = STATES.get(target.getUuid());
		if (state != null && state.target == target) {
			release(state);
			STATES.remove(target.getUuid());
		}
	}

	/** 크리퍼의 폭발 카운트다운을 처음으로 되돌린다. */
	static void calm(LivingEntity target) {
		if (target instanceof CreeperEntity creeper) {
			creeper.setFuseSpeed(-1);
			((CreeperFuseAccessor) creeper).fryingpan$setCurrentFuseTime(0);
		}
	}

	private static void modifier(LivingEntity target, RegistryEntry<EntityAttribute> attribute, Identifier id, boolean on) {
		EntityAttributeInstance instance = target.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		if (!on) {
			instance.removeModifier(id);
		} else if (!instance.hasModifier(id)) {
			instance.addTemporaryModifier(new EntityAttributeModifier(id, -1.0,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static boolean update(State state, int now) {
		LivingEntity target = state.target;
		if (target.isRemoved() || !target.isAlive()) {
			release(state);
			return false;
		}
		if (state.stunnedUntil > 0) {
			if (now < state.stunnedUntil) {
				calm(target);
				if (now % 4 == 0 && target.getWorld() instanceof ServerWorld world) {
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getBodyY(0.7),
							target.getZ(), 4, 0.3, 0.4, 0.3, 0.1);
				}
			} else {
				release(state);
				state.stunnedUntil = 0;
			}
		}
		return now < state.stunnedUntil || now < state.paralyzedUntil;
	}

	private static void release(State state) {
		LivingEntity target = state.target;
		modifier(target, EntityAttributes.MOVEMENT_SPEED, SPEED, false);
		modifier(target, EntityAttributes.JUMP_STRENGTH, JUMP, false);
		if (target instanceof MobEntity mob && mob.getCommandTags().contains(TAG)) {
			mob.setAiDisabled(false);
			mob.removeCommandTag(TAG);
		}
	}
}
