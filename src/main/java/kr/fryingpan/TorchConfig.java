package kr.fryingpan;

/** 주방 토치 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class TorchConfig {
	// 좌클릭: 둔기처럼 툭
	public static final double ATTACK_DAMAGE = 3.0;
	public static final double ATTACK_SPEED = 1.8;
	public static final float MELEE_BURN_SECONDS = 2.0F;

	// 우클릭 꾹: 화염 방사
	public static final double FLAME_RANGE = 4.0;
	public static final double FLAME_ANGLE = 25.0;     // 원뿔의 절반 각도(도)
	public static final float FLAME_DAMAGE = 3.0F;
	public static final int FLAME_INTERVAL = 10;       // 0.5초마다 피해
	public static final float FLAME_BURN_SECONDS = 3.0F;
	public static final int COOK_TICKS = 20;           // 떨어진 생고기가 익는 시간

	// F: 가스통 투척
	public static final float BOMB_DAMAGE = 18.0F;
	public static final double BOMB_RADIUS = 4.5;
	public static final float BOMB_BURN_SECONDS = 5.0F;
	public static final int BOMB_FUSE = 30;            // 안 부딪히면 1.5초 뒤 폭발
	public static final double BOMB_THROW_SPEED = 1.0;
	public static final int RELOAD_TICKS = 120;        // 장전 6초

	// 전용 인챈트 (레벨당 수치)
	public static final float HEAT_DAMAGE = 1.0F;      // 고화력
	public static final float HEAT_BURN_SECONDS = 1.0F;
	public static final double NOZZLE_RANGE = 1.0;     // 긴 노즐
	public static final double BLAST_RADIUS = 1.0;     // 대폭발
	public static final float BLAST_DAMAGE = 4.0F;
	public static final int QUICK_RELOAD_TICKS = 20;   // 빠른 장전

	private TorchConfig() {
	}
}
