package kr.relic.skill;

import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * 여러 틱에 걸쳐 진행되는 기술 하나 (대시, 궁극기). 한 사람에 하나씩만.
 * 새 기술: 이 클래스를 상속해 step 을 채우고 {@link Skills} 에서 시작한다.
 */
public abstract class SkillSession {
	/** 검이 있던 칸 (바꿔 들면 끝난다) */
	protected final int slot;
	protected int tick;

	protected SkillSession(int slot) {
		this.slot = slot;
	}

	/** 한 틱 진행. false 를 돌려주면 끝 */
	protected abstract boolean step(ServerPlayerEntity player, ItemStack blade);

	/** 끝날 때 (정상 종료든 취소든) */
	protected void end(ServerPlayerEntity player, boolean cancelled) {
	}

	/** 이 기술 동안 피해를 받지 않는가 */
	public boolean invulnerable() {
		return false;
	}

	/**
	 * 피해가 들어오려 할 때. false 면 피해 취소 (자동 받아치기 등).
	 * 무적이면 이 메서드까지 오지 않는다.
	 */
	public boolean allowDamage(ServerPlayerEntity player, DamageSource source, float amount) {
		return true;
	}

	/** 바꿔 들어도 계속되는가 (블랙홀처럼 던져 놓은 기술) */
	public boolean survivesSwap() {
		return false;
	}
}
