package kr.fryingpan;

/** 백식의 해체도: 태양을 품은 식칼의 모든 수치 */
public interface EclipseConfig {
	int MAX_STACK = 10;            // 일식 광휘 스택 최대
	int STACK_HOLD = 160;          // 마지막으로 쌓은 뒤 이만큼 지나면 줄기 시작
	int STACK_DECAY = 24;
	float STACK_POWER = 0.04F;     // 스택 1당 피해 +4%
	float STACK_SCORCH = 0.08F;    // 스택 1당 작열 피해 +8%

	// 좌클릭: 백식 발도 일섬 (긴 사거리 공간 단절 참격 → 자동 납도 → 균열 폭발)
	int INTERVAL = 14;             // 발도 간격(틱). 스택 3마다 1틱씩 빨라진다.
	int MIN_INTERVAL = 10;
	int ECLIPSE_INTERVAL = 9;
	int HIT_DELAY = 3;             // 칼을 뽑아 긋는 순간
	double DRAW_RANGE = 8.5;       // 공간 단절 참격이 닿는 거리
	double DRAW_WIDTH = 1.6;       // 참격 띠의 반폭
	float DRAW_DAMAGE = 9.0F;
	float DRAW_PIERCE = 3.0F;
	int DRAWN_TICKS = 16;          // 뽑은 칼이 다시 칼집에 들어가기까지
	int RIFT_DELAY = 12;           // 납도 순간 균열이 터진다
	double RIFT_RADIUS = 2.4;
	float RIFT_DAMAGE = 4.5F;      // 균열 폭발은 방어구를 무시한다
	double ECLIPSE_RANGE_BONUS = 3.5; // 개기일식 중 발도 사거리 증가
	float ECLIPSE_MULT = 1.4F;     // 개기일식 중 발도·참격 위력
	float FLASH_DRAW_MULT = 1.8F;  // 직시의 섬광 뒤 다음 발도 위력
	double FLASH_DRAW_RANGE = 4.0;

	// 작열(백열 화상): 방어구를 무시하는 지속 피해
	int SCORCH_TICKS = 100;
	int SCORCH_EVERY = 20;
	float SCORCH_DAMAGE = 1.5F;
	float SCORCH_BONUS = 0.4F;     // 작열의 시선 레벨당

	// 우클릭: 코로나 호(弧) 참격 (회전하며 반달 검기 파동)
	int ARC_COOLDOWN = 90;
	int ARC_TICKS = 9;             // 파동이 끝까지 뻗는 시간
	double ARC_RANGE = 13.0;
	double ARC_HALF_WIDTH = 3.2;
	float ARC_DAMAGE = 7.0F;
	float ARC_PIERCE = 3.0F;
	double ARC_PUSH = 0.9;
	int ARC_BLIND = 50;

	int[] COOLDOWN = { 240, 260, 380, 320, 900 }; // Z X V G B

	// Z 직시의 섬광
	double FLASH_RANGE = 13.0;
	double FLASH_ANGLE = 75.0;
	float FLASH_PIERCE = 5.0F;
	int FLASH_BLIND = 120;
	int FLASH_EMPOWER = 120;       // 섬광 뒤 다음 발도가 강해지는 시간
	int FLASH_LIGHT = 80;          // 섬광이 주변을 밝히는 시간

	// X 백야를 가르는 도약 발도
	double LEAP_SPEED = 1.55;
	double LEAP_RISE = 0.55;
	int LEAP_TICKS = 8;
	double LEAP_WIDTH = 2.0;
	float LEAP_DAMAGE = 7.0F;
	float LEAP_PIERCE = 3.5F;
	int LEAP_BURST_DELAY = 6;      // 착지 뒤 균열이 차례로 터지기 시작하는 시간
	float LEAP_BURST = 6.0F;

	// V 코로나의 열기 장막
	int VEIL_TICKS = 140;
	int VEIL_EVERY = 10;
	double VEIL_RADIUS = 5.5;
	float VEIL_PIERCE = 2.0F;

	// G 검은 솥뚜껑의 낙하
	double LID_DISTANCE = 7.0;
	double LID_RANGE = 16.0;
	double LID_RADIUS = 5.0;
	int LID_FALL = 12;
	float LID_DAMAGE = 10.0F;
	float LID_PIERCE = 6.0F;
	int LID_ARMOR = 2;             // 방어력 약화(연육) 단계
	int LID_ARMOR_TICKS = 140;
	int LID_SLOW = 80;

	// B 개기일식 강림
	int ECLIPSE_TICKS = 320;
	double GAZE_RANGE = 22.0;      // 일식을 직시하는 적이 눈이 머는 거리
	int GAZE_EVERY = 10;
	double GAZE_FACING = 0.35;     // 이만큼 시전자 쪽을 바라보면 직시로 본다
	int GAZE_BLIND = 60;
	double AURA_RADIUS = 6.0;      // 시선과 상관없이 백열에 노출되는 범위
	int LIGHT_RADIUS = 6;          // 동굴·지하를 밝히는 광원 범위

	// F 태양을 품은 백식의 만찬
	int FINALE_CHARGE = 30;
	int FINALE_RIFTS = 12;
	double FINALE_RADIUS = 10.0;
	int FINALE_CHAIN = 2;          // 균열이 차례로 터지는 간격
	float FINALE_RIFT_DAMAGE = 7.0F;
	float FINALE_DAMAGE = 24.0F;
	float FINALE_PER_STACK = 2.5F;
	int FINALE_ECLIPSE = 200;      // 궁극기가 끝난 뒤에도 남는 개기일식
	int FINALE_COOLDOWN = 1200;

	// 전용 인챈트
	float EDGE_PER_LEVEL = 0.9F;   // 백은의 칼날
	int LONG_ECLIPSE = 40;         // 긴 일식: 레벨당 개기일식 +2초
	float FEAST_BONUS = 5.0F;      // 백식의 만찬
	int FEAST_CUT = 60;
}
