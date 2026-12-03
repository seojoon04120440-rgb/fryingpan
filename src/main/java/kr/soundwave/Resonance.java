package kr.soundwave;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * 패시브 "그루브 & 공명": 음파 구슬에 맞은 대상에게 백색 진동·감전 디버프인 공명 스택이 쌓인다 (최대 5, 6초).
 * 3스택부터 몸이 떨려 느려지고, 초크 벤딩이나 솔로 피날레에 한꺼번에 터진다.
 */
public final class Resonance {
	private static final class Mark {
		final LivingEntity entity;
		int stacks;
		int left;

		Mark(LivingEntity entity) {
			this.entity = entity;
		}
	}

	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private Resonance() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> MARKS.clear());
	}

	public static int stacks(LivingEntity entity) {
		Mark mark = MARKS.get(entity.getUuid());
		return mark == null || mark.entity != entity ? 0 : mark.stacks;
	}

	public static void add(LivingEntity entity, int amount) {
		if (!entity.isAlive()) {
			return;
		}
		Mark mark = MARKS.computeIfAbsent(entity.getUuid(), id -> new Mark(entity));
		mark.stacks = Math.min(GuitarConfig.MAX_RESONANCE, mark.stacks + amount);
		mark.left = GuitarConfig.RESONANCE_TIME;
	}

	/** 스택을 모두 꺼내 지운다. */
	public static int consume(LivingEntity entity) {
		Mark mark = MARKS.remove(entity.getUuid());
		return mark == null ? 0 : mark.stacks;
	}

	public static void clear() {
		MARKS.clear();
	}

	private static void tick() {
		Iterator<Mark> it = MARKS.values().iterator();
		while (it.hasNext()) {
			Mark mark = it.next();
			LivingEntity e = mark.entity;
			if (!e.isAlive() || e.isRemoved() || --mark.left <= 0) {
				it.remove();
				continue;
			}
			if (mark.stacks >= GuitarConfig.RESONANCE_SLOW_AT) {
				e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10,
						mark.stacks >= GuitarConfig.MAX_RESONANCE ? 1 : 0, true, false));
			}
			if (e.getWorld() instanceof ServerWorld world && mark.left % 4 == 0) {
				// 몸을 감싸고 떨리는 하얀 진동 고리 + 잔전기
				Vec3d c = e.getPos().add(0.0, e.getHeight() * 0.5, 0.0);
				double r = e.getWidth() * 0.75 + 0.2;
				int points = 4 + mark.stacks * 2;
				double spin = mark.left * 0.5;
				for (int i = 0; i < points; i++) {
					double a = spin + i * Math.PI * 2 / points;
					double y = (i % 2 == 0 ? 0.3 : -0.3) * e.getHeight() * 0.5;
					world.spawnParticles(i % 2 == 0 ? WaveFx.WHITE : WaveFx.PALE, c.x + Math.cos(a) * r, c.y + y,
							c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
				}
				if (mark.stacks >= GuitarConfig.RESONANCE_SLOW_AT) {
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, mark.stacks, r * 0.6,
							e.getHeight() * 0.35, r * 0.6, 0.05);
				}
			}
		}
	}
}
