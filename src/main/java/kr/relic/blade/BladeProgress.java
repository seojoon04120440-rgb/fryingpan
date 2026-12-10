package kr.relic.blade;

import kr.relic.registry.RelicComponents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * XP 누적과 진화 계산. 대부분 순수 함수라 게임 테스트에서 바로 확인한다.
 */
public final class BladeProgress {
	private BladeProgress() {
	}

	/** XP 를 더한 결과. becameReady 는 이번에 처음 진화 가능해졌는가 */
	public record Gain(BladeData data, int gained, boolean becameReady) {
	}

	public static BladeData get(ItemStack stack) {
		BladeData data = stack.get(RelicComponents.BLADE);
		return data == null ? BladeData.DEFAULT : data;
	}

	public static void set(ItemStack stack, BladeData data) {
		BladeData old = stack.get(RelicComponents.BLADE);
		stack.set(RelicComponents.BLADE, data);
		if (old == null || old.level() != data.level()) {
			applyStageAttributes(stack, data.stage());
		}
	}

	/** XP 더하기. 데이터 흡수 능력이 없거나 진화 대기 중이면 게이지 위로는 쌓이지 않는다 */
	public static Gain addXp(BladeData data, int amount) {
		BladeStage stage = data.stage();
		if (amount <= 0 || !stage.has(BladeStage.Ability.DATA_ABSORB) || stage.xpToNext <= 0) {
			return new Gain(data, 0, false);
		}
		boolean wasReady = data.evolutionReady();
		// 진화 가능한 단계는 게이지 100% 에서 멈춰 주인이 진화를 결정하게 한다.
		// 다음 단계가 아직 닫혀 있으면(프로토타입) 그래도 100% 에서 멈춘다.
		int cap = stage.xpToNext;
		int newXp = Math.min(cap, data.xp() + amount);
		BladeData next = data.withXp(newXp);
		boolean ready = next.evolutionReady();
		return new Gain(next, newXp - data.xp(), ready && !wasReady);
	}

	/** 처치 XP (적대적 몹 1.5배) */
	public static int killXp(boolean hostile) {
		return hostile ? Math.round(BladeConfig.XP_KILL * 1.5F) : BladeConfig.XP_KILL;
	}

	/**
	 * 진화: 다음 단계로, 남는 XP 는 버린다(새 단계는 0 부터). 진화할 수 없으면 그대로.
	 * Lv.3 → Lv.4 로 갈 때는 이 순간의 전투 로그로 분기를 정한다.
	 */
	public static BladeData evolve(BladeData data) {
		if (!data.evolutionReady()) {
			return data;
		}
		BladeStage next = data.stage().next();
		BladeData evolved = new BladeData(next.level, 0, data.log(), false, data.path(), 0, data.bond(), data.name());
		if (next == BladeStage.ASCENDED && data.path().isEmpty()) {
			evolved = evolved.withPath(EvolutionPath.decide(data.log()));
		}
		return evolved;
	}

	/** 단계에 맞는 공격력·공격 속도를 아이템에 붙인다 (진화하면 다시 부른다) */
	public static void applyStageAttributes(ItemStack stack, BladeStage stage) {
		stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, attributesFor(stage));
	}

	public static AttributeModifiersComponent attributesFor(BladeStage stage) {
		return AttributeModifiersComponent.builder()
				.add(EntityAttributes.ATTACK_DAMAGE, new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
						stage.attackDamage - 1.0, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ATTACK_SPEED, new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
						stage.attackSpeed, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
				.build();
	}
}
