package kr.fryingpan;

/** 대형 바비큐 꼬챙이의 수치. 20틱 = 1초 */
public interface SkewerConfig {
	// 좌클릭: 스퀘어 스러스트 (좁고 긴 직선)
	int INTERVAL = 14;
	int HIT_DELAY = 4;
	double REACH = 4.8;               // 일반 근접보다 길다.
	double WIDTH = 0.45;
	float DAMAGE = 7.0F;
	float PIERCE = 2.5F;              // 방어구를 무시하는 찌름 피해
	int STAGGER = 6;
	// 그릴 열기 (패시브)
	int MAX_HEAT = 6;
	int HEAT_HOLD = 100;              // 5초 안에 못 이으면 식기 시작
	float HEAT_FIRE = 0.8F;           // 열기 한 칸당 불꽃 추가 피해
	int IGNITE_HEAT = 3;              // 이 열기부터 찌르면 불이 붙음
	// 우클릭: 시어링 런지
	int LUNGE_COOLDOWN = 100;
	int LUNGE_TICKS = 7;
	double LUNGE_SPEED = 0.95;
	double LUNGE_REACH = 1.9;
	double LUNGE_WIDTH = 0.7;
	float LUNGE_DAMAGE = 8.0F;
	double LUNGE_KNOCK = 1.1;
	int LUNGE_HEAT = 1;   // 맞힌 적마다
	int BURN_SECONDS = 4;
	double ARMOR_CUT = 6.0;           // 방어구 약화량
	int ARMOR_CUT_TICKS = 100;
	// F: 인페르노 로티세리
	int SPIN_TICKS = 24;
	int SPIN_EVERY = 3;
	double SPIN_REACH = 5.2;
	float SPIN_DAMAGE = 3.5F;
	double WHIRL_RADIUS = 3.6;
	int WHIRL_EVERY = 4;
	float WHIRL_DAMAGE = 1.5F;
	int BLAST_AT = 32;
	double BLAST_RADIUS = 5.0;
	double BLAST_PER_HEAT = 0.25;
	float BLAST_DAMAGE = 12.0F;
	float BLAST_PER_HEAT_DAMAGE = 2.0F;
	double BLAST_KNOCK = 1.7;
	int BLAST_STUN = 14;
	int INFERNO_COOLDOWN = 480;       // 24초
	// 인챈트
	float GRILL_MASTER = 0.4F;        // 그릴 장인: 열기당 불꽃 피해
	double LONG_SPIT = 0.6;           // 긴 꼬챙이: 찌르기 사거리
	float SEAR_MASTER = 2.0F;         // 시어링 달인: 런지 피해
	int SEAR_COOLDOWN_CUT = 10;
	float INFERNO_BONUS = 3.0F;       // 인페르노 장인: F 폭발 피해
	int INFERNO_COOLDOWN_CUT = 40;
}
