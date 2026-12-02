package kr.fryingpan;

/** 만찬의 쌍카빙의 모든 수치 */
public interface TwinConfig {
	int MAX_STACK = 10;            // 교차 스택 최대
	int STACK_HOLD = 160;          // 마지막으로 쌓은 뒤 이만큼 지나면 줄기 시작
	int STACK_DECAY = 24;
	float STACK_POWER = 0.035F;    // 스택 1당 피해 +3.5%
	double RANGE_PER_STACK = 0.1;

	int INTERVAL = 8;              // 좌클릭 간격(틱). 스택 3마다 1틱씩 빨라진다.
	int MIN_INTERVAL = 5;
	int TRANCE_INTERVAL = 4;
	int HIT_DELAY = 3;
	double SWEEP_RANGE = 4.4;
	double SWEEP_ANGLE = 75.0;
	float NIGHT_DAMAGE = 4.5F;     // 밤의 절단기: 방어구 관통과 출혈
	float NIGHT_PIERCE = 3.0F;
	float DAWN_DAMAGE = 7.0F;      // 새벽의 절단기: 묵직한 한 번
	float DAWN_PIERCE = 1.5F;
	int ECHO_EVERY = 5;            // 이만큼 벨 때마다 쌍검 환영이 교차 연타를 더한다.
	float ECHO_PIERCE = 5.0F;

	int BLEED_TICKS = 80;
	int BLEED_EVERY = 20;
	float BLEED_DAMAGE = 1.3F;

	// 우클릭: 밤과 새벽의 교차 일섬
	int CROSS_COOLDOWN = 90;
	double CROSS_SPEED = 1.1;
	int CROSS_DELAY = 3;
	double CROSS_LENGTH = 5.5;
	double CROSS_WIDTH = 3.4;
	float CROSS_DAMAGE = 5.0F;
	float CROSS_PIERCE = 8.0F;

	int[] COOLDOWN = { 260, 240, 340, 300, 520 }; // Z X V G B

	// Z 자정의 틈새 표식
	double MARK_RANGE = 14.0;
	double MARK_AIM = 9.0;
	double MARK_SPLASH = 4.0;
	int MARK_TICKS = 220;
	float MARK_BOOST = 0.35F;
	float MARK_CUT = 2.0F;         // 표식 대상을 벨 때마다 더해지는 방어구 무시 절단

	// X 여명의 그림자 순보
	double STEP_SPEED = 1.7;
	int STEP_TICKS = 6;
	double STEP_WIDTH = 2.4;
	float STEP_DAMAGE = 4.5F;
	float STEP_PIERCE = 3.0F;

	// V 쌍날 칼날 폭풍
	double WHIRL_RADIUS = 5.4;
	int WHIRL_PULSES = 8;
	int WHIRL_EVERY = 5;
	float WHIRL_DAMAGE = 2.5F;
	float WHIRL_PIERCE = 2.2F;
	double WHIRL_PULL = 0.4;

	// G 새벽의 검우 강하
	double RAIN_DISTANCE = 7.0;
	double RAIN_RADIUS = 4.6;
	int[] RAIN_WAVES = { 8, 14, 20 };
	float RAIN_DAMAGE = 4.0F;
	float RAIN_PIERCE = 4.0F;
	int RAIN_STUN = 30;
	int RAIN_SLOW = 100;

	// B 무아의 연회 각성
	int TRANCE_TICKS = 200;

	// F 종막의 카빙: 천 개의 밤과 새벽
	int FINALE_CHARGE = 24;
	int FLURRY_FROM = 6;
	int FLURRY_EVERY = 3;
	double FLURRY_RADIUS = 8.5;
	float FLURRY_DAMAGE = 2.0F;
	float FLURRY_PIERCE = 2.4F;
	int FINALE_FALL = 12;
	double FINALE_LENGTH = 14.0;
	double FINALE_WIDTH = 8.0;
	float FINALE_DAMAGE = 20.0F;
	float FINALE_PER_STACK = 2.5F;
	float FINALE_PER_BLEED = 1.2F;
	float EXEC_BELOW = 0.35F;      // 체력이 이 비율 아래면 처형 피해
	float EXEC_MULT = 1.5F;
	int FINALE_COOLDOWN = 1060;

	// 전용 인챈트
	float EDGE_PER_LEVEL = 0.9F;
	int TEMPO_STACK = 1;
	int TEMPO_HOLD = 40;
	float CARVING_BLEED = 0.4F;
	float NIGHTS_BONUS = 5.0F;
	int NIGHTS_CUT = 60;
}
