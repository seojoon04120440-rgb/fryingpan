package com.forearm_saw_gauntlet.item;

/**
 * 건틀릿 상태. RETRACTED → (우클릭) DEPLOYED → (Shift+우클릭) OVERLOADING → RETRACTED.
 * 유지 시간이 끝나거나 손에서 놓아도 RETRACTED 로 돌아가고, 그때마다 재사용 대기가 걸린다.
 */
public enum GauntletPhase {
	RETRACTED, DEPLOYED, OVERLOADING;

	private static final GauntletPhase[] VALUES = values();

	public boolean open() {
		return this != RETRACTED;
	}

	public static GauntletPhase byId(int id) {
		return VALUES[Math.floorMod(id, VALUES.length)];
	}
}
