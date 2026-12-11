# 염력 초능력 모드 (Telekinesis: Psychic Bracelet)

Fabric **1.20.1** · Create Fabric · Trinkets · 모드 id `telekinesis` · 패키지 `kr.telekinesis`

## 설치
Fabric Loader 0.15+, Fabric API, Create Fabric, Trinkets 와 함께 `telekinesis-<버전>.jar` 를 mods 폴더에.

## 조작
| 상황 | V 키 |
|---|---|
| 철 도구(곡괭이·도끼·삽·괭이) 들고 | 도구가 손에서 날아가 **바라보는 블록을 직접 휘둘러 부숨**. 시선을 옮기면 따라감 |
| 철 검 들고 | 검이 날아가 **보고 있는 적을 쫓아가 벰** (검 공격력·날카로움·화염·밀치기 적용). 시선에 적이 없으면 7블록 안 적대 몹을 알아서 막음 |
| 검을 띄운 채 곡괭이 들고 (반대도 가능) | 곡괭이도 날아감. **검은 왼쪽 어깨 옆으로 넘어가 호위**하며 8블록 안 적(나를 때린 상대 → 내가 때리던 상대 → 가까운 적대 몹)을 자동으로 벰. **곡괭이는 바라보는 블록(광물)을 채굴** |
| 도구가 떠 있을 때 그 밖의 경우 | 떠 있는 도구 전부 회수 |
| 사용 중 쉬프트 + 휠 | 붙잡은 대상과의 거리 (0.5 단위) / 날아간 도구·검의 사거리 (1 단위) 조절 |
| 빈손/비도구 | **꾹 누르기**: 보고 있는 대상을 끌어와 띄움 → 시선을 휘두르다 **떼면 관성 투척** (부딪힌 생물에 데미지·넉백). 웅크리고 떼면 살며시 내려놓기 |
| 다이아·네더라이트 도구 / 몹·플레이어 (해금 전) | 팔찌에서 보라 스파크 + "제어 불가" 메시지 |

## 코어 등급
경험치·레벨 없이 차고 있는 브레이슬릿 코어가 곧 성능.

| | 자수정 | 다이아 | 네더라이트 |
|---|---|---|---|
| 비행 / 채굴 속도 | 0.62 / ×1.0 | 0.95 / ×1.6 | 1.3 / ×2.4 |
| 사거리 | 22 | 30 | 40 |
| 검 데미지 배율 | ×1.0 | ×1.2 | ×1.4 |
| 조종 가능 | 철 도구·검, 아이템 | + 다이아 도구, 몬스터 | + 네더라이트 도구, 플레이어 |

부순 블록의 드롭은 항상 염력으로 끌어옴. 모든 수치: `power/TelekinesisBalance.java`

## 제작 (Create 기계 조합대)
- 염동력 브레이슬릿: 황동 판 4, 황동 주괴 4, 자수정 조각 3, 정밀 기계 장치, 전자관
- 다이아 염동 코어: 다이아 6, 자수정 조각 4, 윤나는 장밋빛 석영, 전자관
- 네더라이트 염동 코어: 네더라이트 주괴 2, 강화 판 4, 자수정 블록 2, 다이아 염동 코어
- 업그레이드: 브레이슬릿 + 코어 + 정밀 기계 장치 + 황동 주괴(다이아) / 강화 판(네더라이트)

## 구조
- `power/` 서버 로직: `TelekinesisManager`(입력·도구 2개 동시 운용·포획·관성 투척), `ThrownTracker`(충돌), `Unlocks`, `Targeting`
- `entity/TelekineticToolEntity` 원격 도구 (채굴 판정은 바닐라 `afterBreak` 로 행운·섬세한 손길 적용, 보호 구역 이벤트 호출, 도구는 어떤 경우에도 사라지지 않음)
- `client/render/RibbonTrailRenderer` 보라 빛 잔상 (WorldRenderEvents.LAST, Catmull-Rom + 3겹 가산 합성 + 플레어 + 손목 연결선)
- `client/render/TelekineticToolRenderer` 곡괭이질/회전/호위 자세, `BraceletTrinketRenderer` 손목 밴드
- 패킷: C2S `telekinesis:key`, C2S `telekinesis:scroll`, S2C `telekinesis:link`
- 데이터: `data/trinkets/slots/hand/bracelet.json` (Trinkets 는 `trinkets` 네임스페이스만 읽음), `data/trinkets/entities/telekinesis.json`, `data/trinkets/tags/items/hand/bracelet.json`, 조종 가능한 도구 태그 `telekinesis:resonant_tools/*`, 못 드는 엔티티 `telekinesis:ungrabbable`
- 텍스처: `python3 tools/gen_textures.py`
