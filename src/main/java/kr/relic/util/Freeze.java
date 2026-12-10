package kr.relic.util;

import kr.relic.RelicMod;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.Identifier;

/** 컷신·진화 연출 동안 걷기·점프를 막는다 (속성 보정이라 저장되지 않고, 풀기만 하면 원래대로) */
public final class Freeze {
	private static final Identifier ID = RelicMod.id("cutscene_freeze");

	private Freeze() {
	}

	/** amount 1 이면 완전히 멈춤, 0.5 면 절반 속도 */
	public static void apply(LivingEntity entity, double amount) {
		set(entity.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED), -amount);
		set(entity.getAttributeInstance(EntityAttributes.JUMP_STRENGTH), -1.0);
	}

	public static void release(LivingEntity entity) {
		remove(entity.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED));
		remove(entity.getAttributeInstance(EntityAttributes.JUMP_STRENGTH));
	}

	private static void set(EntityAttributeInstance instance, double value) {
		if (instance == null) {
			return;
		}
		instance.removeModifier(ID);
		instance.addTemporaryModifier(new EntityAttributeModifier(ID, value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void remove(EntityAttributeInstance instance) {
		if (instance != null) {
			instance.removeModifier(ID);
		}
	}
}
