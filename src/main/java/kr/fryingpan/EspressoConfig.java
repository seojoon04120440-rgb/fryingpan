package kr.fryingpan;

/** 에스프레소 머신의 수치. 20틱 = 1초 */
public interface EspressoConfig {
	int MAX_CAFFEINE = 8;
	int HOLD_TICKS = 120;            // 6초 안에 못 올리면 식기 시작
	int COOL_EVERY = 15;             // 식을 때 0.75초에 1씩
	int BUFF_FAST = 3;               // 이 카페인부터 신속
	int BUFF_RUSH = 6;               // 이 카페인부터 신속 II + 성급함
	// 좌클릭: 에스프레소 샷 (직선, 누르고 있으면 연사)
	int INTERVAL = 8;                // 카페인 4마다 1틱 빨라짐
	int INTERVAL_STEP = 4;
	double SHOT_RANGE = 18.0;
	float SHOT_DAMAGE = 5.0F;
	float SHOT_PIERCE = 0.25F;       // 카페인 1당 방어구 무시 피해
	double SHOT_KNOCKBACK = 0.15;
	int SHOT_GLOW = 60;              // 맞은 적이 각성해 빛남
	// 우클릭 꾹: 스팀 완드
	double WAND_RANGE = 4.0;
	double WAND_ANGLE = 40.0;
	int WAND_EVERY = 4;
	float WAND_DAMAGE = 1.5F;
	int WAND_SLOW_AMP = 1;
	int WAND_BUILD_EVERY = 10;       // 0.5초마다 카페인 +1
	float WAND_HEAL = 0.5F;          // 0.5초마다 내 체력 회복
	// F: 카페인 과다 섭취
	int OVERDOSE_TICKS = 160;        // 8초
	double OVERDOSE_RADIUS = 8.0;
	int OVERDOSE_COOLDOWN = 600;     // 30초
	int CRASH_TICKS = 100;           // 끝난 뒤 카페인 크래시
	// 인챈트
	float DOUBLE_SHOT = 1.0F;        // 더블 샷: 샷 피해
	int BOILER_MAX = 2;              // 대용량 보일러: 최대 카페인
	float STEAM_DAMAGE = 0.5F;       // 스팀 압력: 완드 피해
	float STEAM_HEAL = 0.25F;        // 스팀 압력: 완드 회복
	int BARISTA_TICKS = 40;          // 바리스타의 정석: F 지속
	int BARISTA_COOLDOWN_CUT = 40;
}
