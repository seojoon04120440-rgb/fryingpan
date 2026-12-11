# 염력 초능력 모드 (Telekinesis: Psychic Bracelet)

Fabric **1.20.1** · Create Fabric · Trinkets · 모드 id `telekinesis` · 패키지 `kr.telekinesis`

## 설치
Fabric Loader 0.15+, Fabric API, Create Fabric, Trinkets 와 함께 `telekinesis-<버전>.jar` 를 mods 폴더에.

## 조작
| 상황 | V 키 |
|---|---|
| 철 도구(곡괭이·도끼·삽·괭이) 들고 | 도구가 손에서 날아가 **바라보는 블록을 직접 휘둘러 부숨**. 시선을 옮기면 따라감. 다시 V = 회수 |
| 철 검 들고 | 검이 날아가 **보고 있는 적을 쫓아가 벰** (검 공격력·날카로움·화염·밀치기 적용, 숙련도 배율 ×0.7~1.4). 시선에 적이 없으면 7블록 안 적대 몹을 알아서 막음. 다시 V = 회수 |
| 사용 중 쉬프트 + 휠 | 붙잡은 대상과의 거리 (0.5 단위) / 날아간 도구·검의 사거리 (1 단위) 조절 |
| 빈손/비도구 | **꾹 누르기**: 보고 있는 대상을 끌어와 띄움 → 시선을 휘두르다 **떼면 관성 투척** (부딪힌 생물에 데미지·넉백). 웅크리고 떼면 살며시 내려놓기 |
| 다이아·네더라이트 도구 / 몹·플레이어 (해금 전) | 팔찌에서 보라 스파크 + "제어 불가" 메시지 |

## 성장
| | Lv.1 | Lv.2 | Lv.3 | Lv.4 |
|---|---|---|---|---|
| 누적 XP | 0 | 120 | 500 | 1500 |
| 떨림 | 있음 | 없음 | 없음 | 없음 |
| 비행 / 채굴 속도 | 0.32 / ×0.55 | 0.62 / ×1.0 | 0.95 / ×1.6 | 1.3 / ×2.4 |
| 과부하까지 | 15초 | 45초 | 2분 | 무제한 |
| 해금 (코어 필요) | 철 도구, 아이템 | + 드롭 끌어오기 | 다이아 코어: 다이아 도구·몹 | 네더라이트 코어: 네더라이트 도구·플레이어 |

XP: 블록 1 (+단단한 블록 1), 투척 2, 투척 명중 3 (투척당 최대 3번). 숙련도는 사망해도 유지.
모든 수치: `power/TelekinesisBalance.java`

## 제작 (Create 기계 조합대)
- 염동력 브레이슬릿: 황동 판 4, 황동 주괴 4, 자수정 조각 3, 정밀 기계 장치, 전자관
- 다이아 염동 코어: 다이아 6, 자수정 조각 4, 윤나는 장밋빛 석영, 전자관
- 네더라이트 염동 코어: 네더라이트 주괴 2, 강화 판 4, 자수정 블록 2, 다이아 염동 코어
- 업그레이드: 브레이슬릿 + 코어 + 정밀 기계 장치 + 황동 주괴(다이아) / 강화 판(네더라이트)

## 구조
- `power/` 서버 로직: `TelekinesisManager`(입력·포획·관성 투척·과부하·동기화), `ThrownTracker`(충돌), `MasteryData`(+`PlayerEntityMixin` 저장), `Unlocks`, `Targeting`
- `entity/TelekineticToolEntity` 원격 도구 (채굴 판정은 바닐라 `afterBreak` 로 행운·섬세한 손길 적용, 보호 구역 이벤트 호출, 도구는 어떤 경우에도 사라지지 않음)
- `client/render/RibbonTrailRenderer` 보라 빛 잔상 (WorldRenderEvents.LAST, Catmull-Rom + 3겹 가산 합성 + 플레어 + 손목 연결선)
- `client/render/TelekineticToolRenderer` 곡괭이질/회전, `BraceletTrinketRenderer` 손목 밴드, `hud/TelekinesisHud`
- 패킷: C2S `telekinesis:key`, S2C `telekinesis:mastery`, `telekinesis:link`
- 데이터: `data/trinkets/slots/hand/bracelet.json` (Trinkets 는 `trinkets` 네임스페이스만 읽음), `data/trinkets/entities/telekinesis.json`, `data/trinkets/tags/items/hand/bracelet.json`, 조종 가능한 도구 태그 `telekinesis:resonant_tools/*`, 못 드는 엔티티 `telekinesis:ungrabbable`
- 텍스처: `python3 tools/gen_textures.py`

## 테스트 명령어 (`/tk` = `/telekinesis`)
`/tk info`, `/tk xp add <n>`, `/tk level <1-4>`, `/tk reset`
