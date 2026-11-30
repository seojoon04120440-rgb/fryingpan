package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** 출혈 중첩. 0.5초마다 방어구를 무시하는 피해를 준다. */
public final class CleaverBleed {
	static final RegistryKey<DamageType> BLEEDING =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("bleeding"));

	private static final class Wound {
		LivingEntity target;
		PlayerEntity owner;
		int stacks;
		float perStack;
		int nextTick;
		int expires;
	}

	private static final Map<UUID, Wound> WOUNDS = new HashMap<>();

	private CleaverBleed() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CleaverBleed::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> WOUNDS.clear());
	}

	public static int stacks(LivingEntity target) {
		Wound wound = WOUNDS.get(target.getUuid());
		return wound != null && wound.target == target ? wound.stacks : 0;
	}

	static void clear(LivingEntity target) {
		WOUNDS.remove(target.getUuid());
	}

	/** 중첩을 더하고 지속 시간을 새로 센다. */
	static void add(ServerWorld world, PlayerEntity owner, ItemStackLevel level, LivingEntity target, int amount) {
		if (!target.isAlive()) {
			return;
		}
		int now = world.getServer().getTicks();
		Wound wound = WOUNDS.get(target.getUuid());
		if (wound == null || wound.target != target) {
			wound = new Wound();
			wound.target = target;
			wound.nextTick = now + CleaverConfig.BLEED_INTERVAL;
			WOUNDS.put(target.getUuid(), wound);
		}
		wound.owner = owner;
		wound.stacks = Math.min(CleaverConfig.BLEED_MAX, wound.stacks + amount);
		wound.perStack = CleaverConfig.BLEED_DAMAGE + CleaverConfig.DEEP_CUT_DAMAGE * level.deepCut();
		wound.expires = now + CleaverConfig.BLEED_TICKS;
	}

	/** 출혈을 준 무기의 인챈트 레벨 */
	record ItemStackLevel(int deepCut) {
	}

	/** 방어구를 무시하는 피해. 무적 시간을 건드리지 않아 다음 칼질이 씹히지 않는다. */
	static void damage(ServerWorld world, PlayerEntity owner, LivingEntity target, float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(BLEEDING), owner);
		int regen = target.timeUntilRegen;
		target.timeUntilRegen = 0;
		target.damage(world, source, amount);
		target.timeUntilRegen = regen;
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		List<Wound> due = new ArrayList<>();
		WOUNDS.values().removeIf(wound -> {
			if (wound.target.isRemoved() || !wound.target.isAlive() || now > wound.expires) {
				return true;
			}
			if (now >= wound.nextTick) {
				wound.nextTick = now + CleaverConfig.BLEED_INTERVAL;
				due.add(wound);
			}
			return false;
		});
		// 피해를 주다가 다른 처리가 목록을 건드릴 수 있으므로 따로 돌린다.
		for (Wound wound : due) {
			if (wound.target.getWorld() instanceof ServerWorld world) {
				damage(world, wound.owner, wound.target, wound.perStack * wound.stacks);
				Vec3d at = wound.target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 2 + wound.stacks, 0.25, 0.35, 0.25, 0.0);
			}
		}
	}
}
