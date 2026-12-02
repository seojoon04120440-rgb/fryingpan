package kr.fryingpan;

/** 연옥의 식칼의 수치. 20틱 = 1초 */
public interface PurgatoryConfig {
	// 담금질 온도 (0 ~ 100)
	int MAX_HEAT = 100;
	int HOT_HEAT = 30;               // 이 온도부터 칼날이 달아오른 모양
	int BLAZE_HEAT = 70;             // 이 온도부터 칼날이 백열한 모양
	int RICH_HEAT = 50;              // 이 온도부터 흑염 화상이 한 겹 더
	int HEAT_HOLD_TICKS = 100;       // 5초 동안 못 올리면 식기 시작
	int HEAT_COOL_EVERY = 4;         // 식을 때 4틱에 1씩 (초당 5)
	double HEAT_DAMAGE = 0.004;      // 온도 1당 모든 피해 +0.4%
	double HEAT_RANGE = 0.02;        // 온도 1당 검기 사거리 +0.02블록
	float CRITICAL_SPARK = 4.0F;     // 온도 100: 타격마다 방어 관통 스파크
	// 좌클릭: 연옥 대참격
	int INTERVAL = 18;
	int HIT_DELAY = 7;
	double RANGE = 4.6;
	double ANGLE = 75.0;
	float DAMAGE = 14.0F;
	double KNOCKBACK = 0.7;
	int HEAT_PER_HIT = 5;
	int HEAT_PER_SWING = 15;
	// 흑염 화상 (지속 피해, 겹침, 방어구 무시)
	int SCORCH_TICKS = 80;
	int SCORCH_EVERY = 10;
	float SCORCH_DAMAGE = 1.0F;      // 겹침당
	int MAX_SCORCH = 5;
	// 우클릭: 강철 쳐내기
	int PARRY_TICKS = 10;
	int PARRY_COOLDOWN = 50;
	float PARRY_COUNTER = 9.0F;
	int PARRY_HEAT = 25;
	// 스킬 1: 화염 담금질
	int EMBER_HEAT = 40;
	int EMBER_TICKS = 160;
	float EMBER_BONUS = 3.0F;
	double EMBER_RADIUS = 3.0;
	float EMBER_BURST = 4.0F;
	// 스킬 2: 냉각 경화
	int QUENCH_COST = 30;
	double QUENCH_RADIUS = 5.0;
	float QUENCH_DAMAGE = 6.0F;
	int QUENCH_TICKS = 120;
	// 스킬 3: 칠흑 발도 일섬
	double IAIDO_RANGE = 9.0;
	int IAIDO_SAFE = 8;
	float IAIDO_DAMAGE = 16.0F;
	int IAIDO_DELAY = 20;
	float IAIDO_LINE = 8.0F;
	double IAIDO_WIDTH = 1.6;
	// 스킬 4: 용광로 지면 파쇄
	int FURNACE_DELAY = 10;
	double FURNACE_LENGTH = 10.0;
	double FURNACE_WIDTH = 1.8;
	float FURNACE_DAMAGE = 20.0F;
	double FURNACE_LIFT = 0.9;
	int SHRED_TICKS = 120;
	// 스킬 5: 불꽃 제련 회수
	int FORGE_MIN = 20;
	int FORGE_COST = 50;
	double FORGE_RADIUS = 5.0;
	float FORGE_DAMAGE = 10.0F;
	float FORGE_HEAL = 2.0F;         // + 쓴 온도 1당 0.16
	// F: 연옥의 심판 일도양단
	int JUDGE_CHARGE = 24;
	double JUDGE_LENGTH = 14.0;
	double JUDGE_WIDTH = 3.5;
	float JUDGE_SLASH = 12.0F;       // 3연속 베기, 한 번에
	float JUDGE_FINAL = 20.0F;       // 방어 무시 마무리, + 쓴 온도 1당 0.2
	int JUDGE_COOLDOWN = 600;
	// 스킬 재사용 (틱): 화염 담금질, 냉각 경화, 발도, 용광로, 제련 회수
	int[] COOLDOWN = {280, 400, 240, 320, 360};
	// 인챈트
	int TEMPER_PER_LEVEL = 1;        // 담금질 장인: 타격당 온도 +1
	float SCORCH_PER_LEVEL = 0.4F;   // 깊은 흑염: 겹침당 화상 피해
	int PARRY_TICKS_PER_LEVEL = 2;   // 강철 쳐내기 달인
	float PARRY_PER_LEVEL = 3.0F;
	float FURNACE_BONUS = 3.0F;      // 용광로의 군주: 용광로·심판 피해
	int FURNACE_CUT = 40;            // 재사용 -2초
}
