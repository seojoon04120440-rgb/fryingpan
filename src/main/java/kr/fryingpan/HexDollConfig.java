package kr.fryingpan;

/** 심연의 저주인형 수치. 시간은 틱(20틱 = 1초), 피해는 반 칸 단위 */
public final class HexDollConfig {
	// 결속
	public static final double BIND_RANGE = 24.0;
	public static final double KEEP_RANGE = 32.0;
	public static final int IDLE_TICKS = 200; // 보지도 건드리지도 않으면 풀린다.
	public static final int SWITCH_TICKS = 30; // 다른 적을 이만큼 계속 보면 결속이 옮겨 간다.
	public static final int MAX_STACKS = 10;
	// 전이
	public static final int LINKS = 2;
	public static final double LINK_RANGE = 5.0;
	public static final float LINK_RATIO = 0.35F;
	public static final float SOUL_LINK_RATIO = 0.075F;
	public static final float LINK_DURATION = 0.6F;
	// 좌클릭: 헥스 링크 스트라이크
	public static final int INTERVAL = 16;
	public static final int HIT_DELAY = 6;
	public static final double STRIKE_RANGE = 20.0;
	public static final float STRIKE_DAMAGE = 11.0F;
	// 우클릭: 커스 레조넌스
	public static final int RESONANCE_COOLDOWN = 100;
	public static final int RESONANCE_DELAY = 10;
	public static final float RESONANCE_DAMAGE = 6.0F;
	public static final float RESONANCE_PER_STACK = 1.5F;
	public static final float RESONANCE_PER_PIN = 3.0F;
	public static final int RESONANCE_WEAKNESS = 120;
	public static final int RESONANCE_BLEED = 120;
	public static final int RESONANCE_WITHER = 80;
	// 압정 스킬 (눈, 심장, 다리, 목, 조율)
	public static final int[] COOLDOWN = { 160, 240, 200, 200, 100 };
	public static final float[] PIN_DAMAGE = { 4.0F, 6.0F, 4.0F, 4.0F };
	public static final int PIN_DELAY = 6;
	public static final int PIN_BUSY = 10;
	public static final int PIN_TICKS = 200; // 인형에 압정이 남아 있는 시간
	public static final int LONG_CURSE_TICKS = 20;
	public static final int BLIND_TICKS = 100;
	public static final int BLIND_STAGGER = 10;
	public static final double BLIND_SIGHT = -0.75; // 몹이 적을 알아채는 거리
	public static final int HEART_TICKS = 120;
	public static final int HEART_INTERVAL = 10;
	public static final float HEART_DAMAGE = 1.0F;
	public static final float HEART_AMPLIFY = 0.25F;
	public static final int ROOT_TICKS = 50;
	public static final int SLOW_TICKS = 80;
	public static final double ROOT_SPEED = -0.9;
	public static final double SLOW_SPEED = -0.5;
	public static final int THROAT_TICKS = 140;
	public static final double THROAT_DAMAGE = -0.4;
	public static final double THROAT_ATTACK_SPEED = -0.35;
	public static final double THROAT_MELEE_DELAY = 0.5;
	public static final int BLEED_INTERVAL = 20;
	public static final float BLEED_DAMAGE = 1.0F;
	public static final int RETRIEVE_STACKS = 2;
	public static final int RETRIEVE_REFUND = 60;
	// 피니시: 심연의 주술 해방
	public static final int FINISH_COOLDOWN = 600;
	public static final int FINISH_WINDUP = 20;
	public static final int FINISH_PULSES = 5;
	public static final int FINISH_PULSE_INTERVAL = 8;
	public static final int FINISH_BLAST = 60;
	public static final int FINISH_END = 70;
	public static final double FINISH_RADIUS = 6.0;
	public static final float PULSE_DAMAGE = 3.0F;
	public static final float PULSE_PER_PIN = 0.5F;
	public static final float PULSE_PER_STACK = 0.2F;
	public static final float PULSE_SPLASH = 0.6F;
	public static final float BLAST_DAMAGE = 10.0F;
	public static final float BLAST_PER_PIN = 2.0F;
	public static final float BLAST_PER_STACK = 0.8F;
	public static final int BLAST_STUN = 30;
	public static final int BLAST_WITHER = 80;
	public static final int BLAST_WEAKNESS = 120;
	public static final double BLAST_LIFT = 0.6;
	// 인챈트 (레벨당)
	public static final float GRUDGE_DAMAGE = 1.0F;
	public static final int RITUAL_PIN = 10;
	public static final int RITUAL_FINISH = 40;

	private HexDollConfig() {
	}
}
