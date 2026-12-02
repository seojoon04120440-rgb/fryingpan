package kr.fryingpan;

/** 파스타 제면기의 수치. 20틱 = 1초 */
public interface NoodleConfig {
	int MAX_FLOUR = 8;
	int HOLD_TICKS = 120;            // 6초 안에 못 올리면 식기 시작
	int COOL_EVERY = 15;             // 식을 때 0.75초에 1씩
	int BUFF_FAST = 3;               // 이 밀가루부터 신속
	int BUFF_RUSH = 6;               // 이 밀가루부터 신속 II + 성급함
	// 좌클릭: 에스프레소 샷 (직선, 누르고 있으면 연사)
	int INTERVAL = 8;                // 밀가루 4마다 1틱 빨라짐
	int INTERVAL_STEP = 4;
	double SHOT_RANGE = 18.0;
	float SHOT_DAMAGE = 5.0F;
	float SHOT_PIERCE = 0.25F;       // 밀가루 1당 방어구 무시 피해
	double SHOT_KNOCKBACK = 0.15;
	int SHOT_GLOW = 60;              // 맞은 적이 각성해 빛남
	// 우클릭 꾹: 스팀 완드
	double EXTRUDER_RANGE = 4.0;
	double EXTRUDER_ANGLE = 40.0;
	int EXTRUDER_EVERY = 4;
	float EXTRUDER_DAMAGE = 1.5F;
	int EXTRUDER_SLOW_AMP = 1;
	int EXTRUDER_BUILD_EVERY = 10;       // 0.5초마다 밀가루 +1
	float EXTRUDER_HEAL = 0.5F;          // 0.5초마다 내 체력 회복
	// F: 밀가루 과다 섭취
	int FEAST_TICKS = 160;        // 8초
	double FEAST_RADIUS = 8.0;
	int FEAST_COOLDOWN = 600;     // 30초
	int CRASH_TICKS = 100;           // 끝난 뒤 밀가루 크래시
	// 인챈트
	float THICK_NOODLE = 1.0F;        // 더블 샷: 샷 피해
	int DOUGH_MAX = 2;              // 대용량 보일러: 최대 밀가루
	float SAUCE_DAMAGE = 0.5F;       // 스팀 압력: 완드 피해
	float SAUCE_HEAL = 0.25F;        // 스팀 압력: 완드 회복
	int PASTA_TICKS = 40;          // 바리스타의 정석: F 지속
	int PASTA_COOLDOWN_CUT = 40;
}
