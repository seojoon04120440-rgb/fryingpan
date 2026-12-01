package kr.fryingpan;

/** 업소용 압력솥의 수치. 20틱 = 1초 */
public interface PressureConfig {
	int MAX_PRESSURE = 10;
	int HOLD_TICKS = 100;            // 5초 안에 다시 올리지 않으면 식기 시작
	int COOL_EVERY = 10;             // 식을 때 0.5초에 1씩
	int HOT_PRESSURE = 5;            // 이 압력부터 뜨거운 모양, 화상
	// 좌클릭: 뚜껑 배시
	int INTERVAL = 14;
	int HIT_DELAY = 4;
	double RANGE = 3.6;
	double ANGLE = 70.0;
	float DAMAGE = 10.0F;
	double KNOCKBACK = 0.5;
	float SCALD_PIERCE = 0.3F;       // 압력 1당 방어구 무시 화상 피해
	int BASH_STAGGER = 6;
	// 우클릭 꾹: 압력 모으기
	int CHARGE_EVERY = 8;            // 0.4초에 +1
	int MIN_CHARGE = 12;             // 이만큼은 눌러야 분출
	int RELEASE_COOLDOWN = 30;
	double RELEASE_RANGE = 4.5;      // + 압력당 0.3
	double RELEASE_RANGE_STEP = 0.3;
	double RELEASE_ANGLE = 50.0;
	float RELEASE_DAMAGE = 5.0F;     // + 압력당 1.6
	float RELEASE_STEP = 1.6F;
	double RELEASE_PUSH = 0.5;       // + 압력당 0.1
	double RELEASE_PUSH_STEP = 0.1;
	int RELEASE_STUN_AT = 8;         // 이 압력부터 기절
	int RELEASE_STUN = 20;
	// F: 안전밸브 해제
	int OVERDRIVE_DELAY = 16;
	double OVERDRIVE_RADIUS = 6.0;
	float OVERDRIVE_DAMAGE = 12.0F;  // + 압력당 2
	float OVERDRIVE_STEP = 2.0F;
	double OVERDRIVE_LIFT = 0.85;
	int OVERDRIVE_FIRE = 3;          // 초
	int OVERDRIVE_STUN = 20;
	int OVERDRIVE_COOLDOWN = 480;    // 24초
	int VENT_SLOW_TICKS = 50;        // 쓴 뒤 압력을 빼는 동안 느려짐
	// 인챈트
	float LID_DAMAGE = 1.5F;         // 무쇠 뚜껑
	int GAUGE_MAX = 2;               // 고압 게이지: 최대 압력
	float WHISTLE_STEP = 0.4F;       // 증기 호루라기: 압력당 분출 피해
	double WHISTLE_RANGE = 0.5;
	float OVERRIDE_DAMAGE = 3.0F;    // 안전밸브 해제 장인: F 피해
	int OVERRIDE_COOLDOWN_CUT = 40;
}
