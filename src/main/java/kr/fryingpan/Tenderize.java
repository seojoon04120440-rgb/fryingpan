package kr.fryingpan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/** 연육(방어구 파쇄): 중첩마다 방어력이 줄고 받는 피해가 늘어난다. */
public final class Tenderize {
	private static final Identifier ID = FryingPanMod.id("tenderized");

	private static final class State {
		LivingEntity target;
		int stacks;
		int until;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private Tenderize() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int now = server.getTicks();
			STATES.values().removeIf(state -> {
				LivingEntity target = state.target;
				if (target.isRemoved() || !target.isAlive() || now >= state.until) {
					apply(target, 0);
					return true;
				}
				if (now % 8 == 0 && target.getWorld() instanceof ServerWorld world) {
					world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getBodyY(1.0) + 0.2,
							target.getZ(), state.stacks, 0.25, 0.05, 0.25, 0.0);
				}
				return false;
			});
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(state -> apply(state.target, 0));
			STATES.clear();
		});
	}

	public static int stacks(LivingEntity target) {
		State state = STATES.get(target.getUuid());
		return state != null && state.target == target ? state.stacks : 0;
	}

	static void add(ServerWorld world, LivingEntity target, int amount, int duration) {
		if (!target.isAlive()) {
			return;
		}
		State state = STATES.get(target.getUuid());
		if (state == null || state.target != target) {
			state = new State();
			state.target = target;
			STATES.put(target.getUuid(), state);
		}
		state.stacks = Math.min(HammerConfig.MAX_STACKS, state.stacks + amount);
		state.until = world.getServer().getTicks() + duration;
		apply(target, state.stacks);
	}

	private static void apply(LivingEntity target, int stacks) {
		modifier(target, EntityAttributes.ARMOR, stacks);
		modifier(target, EntityAttributes.ARMOR_TOUGHNESS, stacks);
	}

	private static void modifier(LivingEntity target, RegistryEntry<EntityAttribute> attribute, int stacks) {
		EntityAttributeInstance instance = target.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		instance.removeModifier(ID);
		if (stacks > 0) {
			instance.addTemporaryModifier(new EntityAttributeModifier(ID, -HammerConfig.ARMOR_PER_STACK * stacks,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
