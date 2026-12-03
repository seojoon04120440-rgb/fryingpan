package kr.soundwave;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * 베이스 패시브 "서브 진동": 베이스에 맞은 적은 땅을 울리는 중력 진동에 휘말려 느려지고(구속),
 * 공격이 둔해지고(공격 속도·채굴 피로), 방어력이 약해진다. 슬랩·서브 드롭은 더 강하게 방어를 깨뜨린다.
 * 속성 변경은 저장되지 않는 임시 값이라 서버를 다시 켜도 남지 않는다.
 */
public final class Vibration {
	static final Identifier ARMOR = SoundwaveMod.id("sub_vibration_armor");
	static final Identifier ATTACK_SPEED = SoundwaveMod.id("sub_vibration_attack_speed");

	private static final class Mark {
		final LivingEntity entity;
		int left;
		boolean strong;

		Mark(LivingEntity entity) {
			this.entity = entity;
		}
	}

	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private Vibration() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
	}

	public static boolean active(LivingEntity entity) {
		Mark mark = MARKS.get(entity.getUuid());
		return mark != null && mark.entity == entity;
	}

	public static boolean strong(LivingEntity entity) {
		Mark mark = MARKS.get(entity.getUuid());
		return mark != null && mark.entity == entity && mark.strong;
	}

	public static void apply(LivingEntity entity, int ticks, boolean strong) {
		if (!entity.isAlive()) {
			return;
		}
		Mark mark = MARKS.get(entity.getUuid());
		if (mark == null || mark.entity != entity) {
			mark = new Mark(entity);
			MARKS.put(entity.getUuid(), mark);
		}
		mark.left = Math.max(mark.left, ticks);
		mark.strong |= strong;
		modify(entity, EntityAttributes.ARMOR, ARMOR, mark.strong ? BassConfig.ARMOR_DOWN_STRONG : BassConfig.ARMOR_DOWN);
		modify(entity, EntityAttributes.ATTACK_SPEED, ATTACK_SPEED,
				mark.strong ? BassConfig.ATTACK_SPEED_DOWN_STRONG : BassConfig.ATTACK_SPEED_DOWN);
		entity.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, mark.left, mark.strong ? 2 : 1, true, true));
		entity.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, mark.left, 0, true, false));
		entity.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, mark.left, 0, true, false));
	}

	private static void modify(LivingEntity entity, RegistryEntry<EntityAttribute> attribute, Identifier id, double value) {
		EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
		if (instance == null) {
			return;
		}
		instance.removeModifier(id);
		instance.addTemporaryModifier(new EntityAttributeModifier(id, value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void release(LivingEntity entity) {
		unmodify(entity, EntityAttributes.ARMOR, ARMOR);
		unmodify(entity, EntityAttributes.ATTACK_SPEED, ATTACK_SPEED);
	}

	private static void unmodify(LivingEntity entity, RegistryEntry<EntityAttribute> attribute, Identifier id) {
		EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
		if (instance != null) {
			instance.removeModifier(id);
		}
	}

	public static void clear() {
		MARKS.values().forEach(mark -> release(mark.entity));
		MARKS.clear();
	}

	private static void tick() {
		Iterator<Mark> it = MARKS.values().iterator();
		while (it.hasNext()) {
			Mark mark = it.next();
			LivingEntity e = mark.entity;
			if (!e.isAlive() || e.isRemoved() || --mark.left <= 0) {
				release(e);
				it.remove();
				continue;
			}
			if (e.getWorld() instanceof ServerWorld world && mark.left % 5 == 0) {
				// 발밑에서 떨리는 하얀 저주파 고리
				Vec3d c = e.getPos().add(0.0, 0.08, 0.0);
				double r = e.getWidth() * 0.8 + 0.3 + (mark.left % 10 == 0 ? 0.15 : 0.0);
				int points = mark.strong ? 10 : 7;
				for (int i = 0; i < points; i++) {
					double a = mark.left * 0.3 + i * Math.PI * 2 / points;
					world.spawnParticles(i % 2 == 0 ? WaveFx.PALE : WaveFx.WHITE, c.x + Math.cos(a) * r, c.y,
							c.z + Math.sin(a) * r, 1, 0.0, 0.02, 0.0, 0.0);
				}
			}
		}
	}
}
