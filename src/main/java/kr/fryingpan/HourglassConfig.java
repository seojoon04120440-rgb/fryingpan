package kr.fryingpan;

/** 멸망의 모래시계 수치 모음 */
public interface HourglassConfig {
	int MAX_CRACK = 10;          // 시간 균열 최대 중첩
	int CRACK_HOLD = 160;        // 균열 유지 시간
	float CRACK_BOOST = 0.05F;   // 균열 1당 시간 계열 피해 증가
	int RECORD_CAP = 80;         // 적에게 기록되는 누적 피해 상한

	// 좌클릭: 크로노 스트라이크
	int INTERVAL = 13;
	int HASTE_INTERVAL = 9;
	int HIT_DELAY = 3;
	double STRIKE_RANGE = 4.4;
	double STRIKE_ANGLE = 42.0;
	float STRIKE_DAMAGE = 9.0F;
	float STRIKE_PIERCE = 3.0F;

	// 우클릭: 템포럴 슬로우
	double SLOW_RANGE = 9.0;
	double SLOW_ANGLE = 38.0;
	float SLOW_DAMAGE = 3.0F;
	float SLOW_PIERCE = 2.0F;
	int SLOW_TICKS = 70;
	int SLOW_STUN = 8;
	int SLOW_COOLDOWN = 50;

	// 스킬 1~5
	int[] COOLDOWN = {320, 360, 420, 340, 520};
	// 1 쇠퇴의 모래장
	double FIELD_DISTANCE = 5.0;
	double FIELD_RADIUS = 4.4;
	int FIELD_TICKS = 110;
	int FIELD_EVERY = 10;
	float FIELD_DAMAGE = 2.2F;
	// 2 인과 정산
	double RECKON_RADIUS = 6.0;
	float RECKON_BASE = 8.0F;
	float RECKON_PER_CRACK = 2.5F;
	float RECKON_RECORD = 0.5F;
	// 3 시간 회귀
	int REWIND_TICKS = 80;
	float REWIND_RESTORE = 0.75F;
	float REWIND_FLAT = 3.0F;
	// 4 모래 폭풍 단절
	double SUNDER_LENGTH = 14.0;
	double SUNDER_WIDTH = 3.0;
	int SUNDER_DELAY = 7;
	float SUNDER_DAMAGE = 10.0F;
	float SUNDER_PER_CRACK = 2.0F;
	// 5 모래시계 반전 및 가속
	int HASTE_TICKS = 160;
	double HASTE_RADIUS = 8.0;
	float HASTE_REFUND = 0.35F;
	int HASTE_SLOW = 100;

	// F 종말의 시각
	int EPOCH_CHARGE = 24;
	double EPOCH_RADIUS = 9.0;
	int EPOCH_FREEZE = 76;
	int[] EPOCH_PULSES = {20, 40};
	int EPOCH_COLLAPSE = 58;
	float EPOCH_PULSE = 3.0F;
	float EPOCH_FINAL = 28.0F;
	float EPOCH_PER_CRACK = 3.0F;
	float EPOCH_RECORD = 0.6F;
	int EPOCH_COOLDOWN = 900;

	// 인챈트
	float EDGE_PER_LEVEL = 0.9F;
	int RIFT_PER_LEVEL = 1;
	int SAND_COOLDOWN_CUT = 25;
	int SAND_REWIND_PER_LEVEL = 10;
	float EPOCH_BONUS = 4.0F;
	int EPOCH_CUT = 60;
}
