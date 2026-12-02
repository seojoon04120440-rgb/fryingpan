package kr.fryingpan;

/** 전자레인지 캐논 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class MicrowaveConfig {
	// 좌클릭: 마이크로파 펄스 샷. 한 발에 (방어구에 깎이는 열기 + 방어구를 무시하는 열기)
	public static final float PULSE_DAMAGE = 4.5F;
	public static final float PULSE_PIERCE = 1.5F;
	public static final int PULSE_INTERVAL = 10;          // 0.5초
	public static final double PULSE_SPEED = 2.4;
	public static final double PULSE_RANGE = 24.0;

	// 우클릭: 관통 빔
	public static final double BEAM_RANGE = 14.0;
	public static final double BEAM_WIDTH = 0.45;         // 판정 여유
	public static final float BEAM_DAMAGE = 1.5F;
	public static final int BEAM_INTERVAL = 5;            // 0.25초

	// 패시브: 내부 과열
	public static final int MAX_STACKS = 5;
	public static final int STACK_TICKS = 100;            // 5초
	public static final double SLOW_PER_STACK = 0.08;
	public static final float OVERHEAT_DAMAGE = 7.0F;     // 방어구·보호 인챈트 무시
	public static final float SPARK_DAMAGE = 3.0F;
	public static final double SPARK_RADIUS = 2.5;
	public static final int SPARK_STACKS = 1;
	public static final int OVERHEAT_LOCK = 20;           // 터진 직후에는 스택이 안 쌓인다 (끝없는 연쇄 방지)
	public static final int OVERHEAT_BURN_SECONDS = 3;

	// F: 은박지 투입
	public static final int FOIL_TICKS = 14;              // 은박지를 넣는 시간
	public static final int[] BEEPS = {15, 20, 25};
	public static final int LAUNCH_TICK = 30;
	public static final int CAST_END = 38;
	public static final double ORB_SPEED = 0.75;
	public static final int ORB_LIFE = 40;                // 약 30블록
	public static final double ORB_TOUCH = 0.8;
	public static final double BLAST_RADIUS = 5.5;
	public static final float BLAST_DAMAGE = 12.0F;
	public static final int BLAST_STUN = 30;
	public static final int BLAST_SLOW = 80;
	public static final int BLAST_BLIND = 40;
	public static final int CHAIN_DELAY = 4;
	public static final int CHAIN_GAP = 2;
	public static final int STORM_TICKS = 24;
	public static final int FOIL_COOLDOWN = 500;          // 25초

	// 전용 인챈트 (레벨당 수치)
	public static final float MAGNETRON_PULSE = 1.0F;     // 고출력 마그네트론
	public static final float MAGNETRON_BEAM = 0.3F;
	public static final float MAGNETRON_BLAST = 2.0F;
	public static final double WAVEGUIDE_RANGE = 2.0;     // 도파관 연장
	public static final float CONDUCTION_DAMAGE = 2.0F;   // 열전도
	public static final double CONDUCTION_RADIUS = 0.4;
	public static final int DEFROST_INTERVAL = 1;         // 급속 해동
	public static final int DEFROST_COOLDOWN = 40;

	private MicrowaveConfig() {
	}
}
