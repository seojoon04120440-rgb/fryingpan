package kr.telekinesis.power;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;

/**
 * 플레이어별 염력 숙련도. XP 는 플레이어 NBT 에 저장되고 사망 후에도 복사된다.
 * 과부하·쿨타임은 접속 중에만 쓰는 일시 상태.
 */
public final class MasteryData {
	private static final String KEY_XP = "Xp";

	private int xp;

	// ---- 일시 상태 (서버) ----
	public float strain;
	public int overloadTicks;
	public int cooldownTicks;

	public static MasteryData of(PlayerEntity player) {
		return ((MasteryHolder) player).telekinesis$getMastery();
	}

	public int xp() {
		return xp;
	}

	public int level() {
		return TelekinesisBalance.levelForXp(xp);
	}

	public TelekinesisBalance.LevelStats stats() {
		return TelekinesisBalance.stats(level());
	}

	/** @return 레벨이 오르면 새 레벨, 아니면 0 */
	public int addXp(int amount) {
		int before = level();
		xp = Math.max(0, xp + amount);
		int after = level();
		return after > before ? after : 0;
	}

	public void setXp(int xp) {
		this.xp = Math.max(0, xp);
	}

	public void reset() {
		xp = 0;
		strain = 0;
		overloadTicks = 0;
		cooldownTicks = 0;
	}

	public void writeNbt(NbtCompound nbt) {
		nbt.putInt(KEY_XP, xp);
	}

	public void readNbt(NbtCompound nbt) {
		xp = Math.max(0, nbt.getInt(KEY_XP));
	}

	/** 리스폰·차원 이동 시 새 플레이어 객체로 옮김 (XP 만). */
	public void copyFrom(MasteryData other) {
		this.xp = other.xp;
	}
}
