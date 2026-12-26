package kr.hwando.combat;

/** 손맛을 바꾸고 싶으면 여기 숫자만 고치면 된다. 시간은 모두 틱(1초 = 20틱). */
public final class HwandoConfig {
	public static final float MAX_STAMINA = 100.0F;

	/** 공격 한 번. */
	public static final float ATTACK_COST = 18.0F;
	/** 방어를 유지하는 동안 매 틱 (초당 8). */
	public static final float GUARD_COST_PER_TICK = 0.4F;
	/** 막아 낸 공격 한 번: 기본값 + 피해량 x 배수. */
	public static final float BLOCK_COST = 8.0F;
	public static final float BLOCK_COST_PER_DAMAGE = 2.0F;

	/** 싸우지 않을 때 매 틱 회복 (초당 25). */
	public static final float REGEN_PER_TICK = 25.0F / 20.0F;
	/** 마지막으로 쓴 뒤 회복이 시작될 때까지. */
	public static final int REGEN_DELAY = 15;
	/** 탈진이 풀리는 스태미나. */
	public static final float RECOVER_AT = 35.0F;

	/** 비전투로 이만큼 지나면 저절로 납도. */
	public static final int SHEATHE_AFTER = 60;

	/** 클라이언트가 다음 베기를 허락하는 간격. */
	public static final int ATTACK_INTERVAL = 9;
	/** 서버가 받아들이는 최소 간격. 지연으로 패킷이 몰리는 것을 감안해 느슨하게 둔다. */
	public static final int SERVER_ATTACK_INTERVAL = 4;

	/** 공격력 8, 공격 속도 1.6 (네더라이트 검과 같은 급). 닳지 않는다. */
	public static final float MATERIAL_DAMAGE = 4.0F;
	public static final int WEAPON_DAMAGE = 3;
	public static final float WEAPON_SPEED = -2.4F;

	private HwandoConfig() {
	}
}
