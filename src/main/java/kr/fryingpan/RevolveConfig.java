package kr.fryingpan;

/** 심연의 연회 윤회낫: 적월의 쌍륜의 모든 수치 */
public interface RevolveConfig {
	int MAX_STACK = 10;            // 윤회 가속 스택 최대
	int STACK_HOLD = 160;          // 마지막으로 쌓은 뒤 이만큼 지나면 줄기 시작
	int STACK_DECAY = 24;
	float STACK_POWER = 0.04F;     // 스택 1당 피해 +4%
	double RANGE_PER_STACK = 0.12;
	float LEECH = 0.05F;           // 입힌 피해의 일부가 체력으로 (기본)
	float LEECH_PER_STACK = 0.01F;
	float LEECH_CAP = 4.0F;        // 한 번에 돌려받는 최대치

	int INTERVAL = 9;              // 좌클릭 간격(틱). 스택 3마다 1틱씩 빨라진다.
	int MIN_INTERVAL = 5;
	int TRANCE_INTERVAL = 4;
	int HIT_DELAY = 3;
	double SWEEP_RANGE = 4.8;
	double SWEEP_ANGLE = 80.0;
	float NIGHT_DAMAGE = 5.0F;     // 숨통을 베는 날: 방어구 관통과 출혈
	float NIGHT_PIERCE = 3.0F;
	float DAWN_DAMAGE = 6.5F;      // 영혼을 되감는 날: 흡혈이 두 배
	float DAWN_PIERCE = 2.0F;
	float DAWN_LEECH = 2.0F;
	int ECHO_EVERY = 5;            // 이만큼 벨 때마다 잔상 회전타가 겹쳐 발동
	float ECHO_PIERCE = 5.0F;
	int SPEED_FROM = 3;            // 이 스택부터 이동 속도가 오른다 (3, 6, 9 에서 한 단계씩)

	int BLEED_TICKS = 80;
	int BLEED_EVERY = 20;
	float BLEED_DAMAGE = 1.4F;
	float BLEED_BONUS = 0.4F;      // 굶주린 쌍륜 레벨당 출혈 피해

	// 우클릭: 윤회 낫 투척
	int CROSS_COOLDOWN = 100;
	int THROW_OUT = 9;
	int THROW_BACK = 9;
	double THROW_RANGE = 10.0;
	double THROW_RADIUS = 2.0;
	float THROW_DAMAGE = 4.0F;
	float THROW_PIERCE = 3.0F;
	int THROW_CATCH_STACK = 1;

	int[] COOLDOWN = { 260, 240, 340, 300, 520 }; // Z X V G B

	// Z 적월의 단절
	double MARK_RANGE = 14.0;
	double MARK_AIM = 9.0;
	double MARK_SPLASH = 4.0;
	int MARK_TICKS = 220;
	float MARK_BOOST = 0.35F;
	float MARK_CUT = 2.0F;         // 표식 대상을 벨 때마다 더해지는 방어구 무시 절단

	// X 월륜 질주
	double STEP_SPEED = 1.7;
	int STEP_TICKS = 7;
	double STEP_WIDTH = 2.6;
	float STEP_DAMAGE = 4.5F;
	float STEP_PIERCE = 3.5F;

	// V 영혼의 소용돌이
	double WHIRL_RADIUS = 5.6;
	int WHIRL_PULSES = 8;
	int WHIRL_EVERY = 5;
	float WHIRL_DAMAGE = 2.5F;
	float WHIRL_PIERCE = 2.4F;
	double WHIRL_PULL = 0.42;

	// G 쌍날의 심판
	double RAIN_DISTANCE = 7.0;
	double RAIN_RADIUS = 5.0;
	int[] RAIN_WAVES = { 10, 17 };
	float RAIN_DAMAGE = 6.0F;
	float RAIN_PIERCE = 5.0F;
	int RAIN_STUN = 30;
	int RAIN_SLOW = 100;

	// B 끝없는 윤회
	int TRANCE_TICKS = 200;

	// F 월식: 만찬의 대윤회
	int FINALE_CHARGE = 24;
	int FLURRY_FROM = 6;
	int FLURRY_EVERY = 3;
	double FLURRY_RADIUS = 8.5;
	float FLURRY_DAMAGE = 2.0F;
	float FLURRY_PIERCE = 2.4F;
	double FLURRY_PULL = 0.16;
	int FINALE_FALL = 12;
	double FINALE_LENGTH = 14.0;
	double FINALE_WIDTH = 8.0;
	float FINALE_DAMAGE = 22.0F;
	float FINALE_PER_STACK = 2.5F;
	float FINALE_PER_BLEED = 1.2F;
	float FINALE_HEAL = 0.3F;
	float FINALE_HEAL_CAP = 24.0F;
	int FINALE_COOLDOWN = 1100;

	// 전용 인챈트
	float EDGE_PER_LEVEL = 0.9F;
	int TEMPO_STACK = 1;
	int TEMPO_HOLD = 40;
	float RING_LEECH = 0.02F;
	float FEAST_BONUS = 5.0F;
	int FEAST_CUT = 60;
}
