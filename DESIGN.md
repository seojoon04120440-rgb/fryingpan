# ??? : 자아를 가진 진화형 무기 — 설계

Fabric 1.21.4 · 모드 id `relicblade` · 패키지 `kr.relic` · GeckoLib 4.8(3D 모델) + playerAnimator 2.0.5(전신 모션), 둘 다 jar 에 포함.

## 1. 패키지 구조

```
src/main/java/kr/relic/                  (서버·공통)
├─ RelicMod                 초기화 순서만 담당
├─ registry/                등록: RelicItems · RelicEntities · RelicComponents · RelicSounds · RelicAttachments
├─ net/RelicNet             신호 5종 (Swing C2S / Motion · Dialogue · Cutscene · Shake S2C)
├─ blade/                   ★ 무기 본체
│  ├─ BladeStage            진화 단계 표 (Enum = 레지스트리): 수치·해금 능력·말투·모델 이름
│  ├─ BladeData             DataComponent `relicblade:blade` (단계, XP, 전투 로그, 플래그, Lv.4 분기)
│  ├─ CombatLog             전투 성향 로그 (12개 항목)
│  ├─ EvolutionPath         Lv.4 분기 정의 + 성향 점수 판정
│  ├─ BladeProgress         XP 누적·진화 계산 (순수 함수) + 단계별 공격력 속성
│  ├─ BladeConfig           수치 한 곳 모음
│  ├─ BladeCombat           전투 관찰(XP·로그·대사 트리거) + Lv.1 막 휘두르기 + Lv.2 패링·3타 검기
│  ├─ EvolutionSequence     진화 연출 (서버 시간표)
│  ├─ Motion                playerAnimator 모션 목록 (서버↔클라이언트 번호)
│  └─ RelicBladeItem        GeoItem 아이템 (우클릭: 툭 치기 / 패링 / 웅크리고 진화)
├─ dialogue/                ★ 대사 매니저
│  ├─ DialogueTrigger       상황 20종 (쿨타임·확률·끼어들기·대본 여부)
│  ├─ DialoguePool          단계 하나의 대사 풀
│  ├─ DialogueLoader        data/*/blade_dialogue/*.json 읽기 (/reload 가능, 데이터팩으로 교체·추가)
│  └─ DialogueManager       쿨타임·가중치 선택·자리표시자·대본 큐
├─ spawn/                   FirstSpawn (첫 접속 → 바위 거치대 + 꽂힌 검) · EmbeddedBladeEntity (GeoEntity)
├─ skill/                   ★ Lv.3·Lv.4 기술 (0.2.0)
│  ├─ Skills                대시·궁극기 시작, 재사용 대기, 진행 중 기술(한 사람에 하나), 피해 가로채기
│  ├─ SkillSession          여러 틱 기술의 틀 (step / end / invulnerable / allowDamage / survivesSwap)
│  ├─ DashSlash             Lv.3 대시 참격 · EnergyPulse 타격 파동
│  ├─ CrimsonRampage / StillDomain / VoidDevour   Lv.4 분기 궁극기 3종
│  └─ Targets · ServerTasks 대상 고르기 (적/휘두르기 대상/보스) · 몇 틱 뒤 실행
├─ cutscene/                ★ 컷신: DrawScript (시간표, 클라이언트와 공유) · DrawCutscene (서버 진행)
├─ command/RelicCommands    /relicblade spawn|give|xp|stage|log|say|reset
├─ util/Freeze              컷신 중 걷기·점프 막기 (속성 보정)
└─ test/RelicGameTests      서버 자동 테스트

src/client/java/kr/relic/client/        (클라이언트)
├─ RelicClient              렌더러 연결·신호 받기·HUD·틱
├─ render/                  ★ 3D 모델 연결 지점
│  ├─ BladeModels           단계 → 모델 파일 (없으면 아래 단계로 대체)
│  ├─ RelicBladeGeoModel / RelicBladeItemRenderer   아이템 (코어 빛 = _glowmask)
│  └─ EmbeddedBladeRenderer 바위에 꽂힌 검
├─ anim/                    PlayerMotions (playerAnimator 층 2개) · AttackInput (공격 키 → 모션)
├─ cutscene/                DrawCutsceneClient (카메라) · CutsceneScreen (화면 효과) · ScreenShake
├─ hud/                     DialogueHud (타자기 자막) · BladeHud (동기화 게이지)
└─ mixin/                   CameraMixin (컷신 카메라·흔들림) · MinecraftClientMixin (공격 키)
```

## 2. 데이터 모델

### 무기 DataComponent `relicblade:blade` (`BladeData`)

| 키 | 형 | 뜻 |
|---|---|---|
| `level` | int | 단계 (BladeStage.level, 1~5) |
| `xp` | int | 이번 단계에서 쌓은 전투 데이터. 게이지 100% 에서 멈춤 (진화는 주인이 결정) |
| `log` | CombatLog | swings, whiffs, mashes, hits, crits, kills, hurt, parries, perfect_parries, waves, dashes, absorbs |
| `ready_announced` | bool | 게이지 100% 대사를 이미 했는가 |
| `path` | "fury"/"tempo"/"absorb" | Lv.4 분기 (Lv.3 → 4 진화 순간에 정해짐, Lv.5 로 이어짐) |
| `charge` | int | 공허 충전 (흡수 분기) |
| `bond` | int | 유대 0~2000 (`Bond`: 100 경계, 300 인정, 700 신뢰, 1500 유대) |
| `name` | string | 모루로 붙인 이름 (대사창 화자, `{name}`) |

아이템에 저장되므로 상자·친구에게 넘겨도 진화 상태가 따라간다. 클라이언트로도 동기화되어 모델과 HUD 가 단계를 안다.
모든 필드가 `optionalFieldOf` 라서 항목을 추가해도 예전 저장 데이터가 깨지지 않는다.

플레이어 쪽 저장(`relicblade:story` 첨부 데이터): `spawned`(꽂힌 검을 받았는가), `drawn`(발도를 마쳤는가).

### 진화 단계 표 (`BladeStage`)

| 단계 | 이름 | 다음까지 XP | 공격력 / 속도 | 능력 | 말투 | 상태 |
|---|---|---|---|---|---|---|
| 1 | `???` 불량 AI 코어 / 낡은 목검 | 200 | 5 / -2.9 | 막 휘두르기, 데이터 흡수 | HOSTILE | 구현 |
| 2 | `??? [각성 프로토콜]` | 600 | 7 / -2.6 | + 패링, 3타 검기 | GRUDGING | 구현 |
| 3 | `??? [오버드라이브]` | 1500 | 9 / -2.4 | + 대시 참격, 타격 파동 | RIVAL | 구현 |
| 4 | `[적혈] / [정적] / [공허]` | 3000 | 12 / -2.2 | + 분기 궁극기·패시브 | PARTNER (+분기 말투) | 구현 |
| 5 | `[핏빛 달] / [이름 없는 섬광] / [사건의 지평선]` | - | 14 / -2.0 | + 두 번째 궁극기 (웅크리고 X) | PARTNER (+분기 말투) | 구현 |

Lv.4 분기는 Lv.3 → 4 진화 순간 `EvolutionPath.decide(log)`: 극딜 = 치명타×3 + 처치×1.5 + 대시×2 + 난타×0.3 + 적중×0.2,
패링 = 패링×4 + 완벽 패링×6 + 대시×1 − 피격×0.5, 흡수 = 파동 번짐×1.5 + 검기×3 + 피격×1 + 처치×0.5.

### XP (`BladeConfig`)
적중 2 (치명타 +3, 무지성 난타는 1) · 처치 12 (적대적 몹 18) · 검을 든 채 맞기 1 · 패링 6 / 완벽 패링 10 · 검기 적중 2.

## 3. 대사 시스템

```
상황 발생 (BladeCombat 등) → DialogueManager.say(플레이어, 검 데이터, 트리거)
   → 대본이 진행 중? / 트리거 쿨타임? / 전체 간격(2.5초, urgent 는 무시)? / 확률?
   → linesFor(단계, 트리거): 그 단계에 없으면 아래 단계 풀에서 (Lv.3 대사를 안 썼으면 Lv.2 말투)
   → 가중치 무작위 (같은 대사 연속 금지) → 자리표시자 채우기 → DialoguePayload → 클라이언트 DialogueHud
```

- 대본(`boot`, `evolve_done`): 적힌 순서대로 전부, 앞 줄을 읽을 시간을 두고.
- 자리표시자: `{player} {kills} {whiffs} {hits} {xp} {need} {percent} {name} {bond}`
- 유대 대사: 키 뒤에 `+N` (`"kill+3"`) → 유대 N단계부터 섞이고, 높은 단계 대사일수록 자주 나온다.
- 상황 대사(`Companion`): 핫바에 검이 있으면 5초마다 네더·엔드·보스·다른 무기·불·허기·동굴·뇌우·비·밤 중 하나.
- 파일: `src/main/resources/data/relicblade/blade_dialogue/lv1.json` ~ `lv4.json`, Lv.4 분기 전용 `lv4_fury / lv4_tempo / lv4_absorb.json` (`"path"` 키).
  찾는 순서: (그 단계 분기 전용 → 그 단계 공통)을 위에서 아래 단계로. 자리표시자에 `{path}`(분기·성향 이름), `{lean}`(성향 %) 추가. 데이터팩에서 같은 형식으로 추가하거나 `"replace": true` 로 갈아끼운다.
- 말투 변화: 단계마다 파일이 따로 있고, `glitch` (글자 깨짐 효과)도 단계별 기본값이 다르다.

## 4. 흐름

1. **첫 접속** `FirstSpawn`: 플레이어가 처음 들어오면 바라보는 방향 3.5블록 앞 땅을 금 간 석재·이끼 돌로 바꾸고 `EmbeddedBladeEntity` 를 세운다 (사람마다 한 번, 주인만 뽑을 수 있음). 붉은 스파크와 부팅 대기음.
2. **발도 컷신** `DrawCutscene` + `DrawCutsceneClient` (시간표 `DrawScript`):
   0 다가감(어깨 너머 카메라) → 16 손잡이 잡음 → 24~45 버팀(클로즈업, 떨림, 바위 갈라짐) → 46 뽑음(큰 흔들림, 섬광, 붉은 노이즈, 재가동음, 바위의 검이 사라지고 47틱에 손에 쥠) → 52~66 치켜듦(낮은 앵글, SYSTEM REBOOT 글리치) → 76 끝, 부팅 대사.
   서버: 이동 잠금·무적·소리·파티클·아이템 지급. 클라이언트: 3인칭 전환·카메라 경로·화면 효과. 플레이어 모션 `draw`.
3. **전투** `BladeCombat`: Lv.1 은 공격 키마다 세 가지 막 휘두르기 모션 중 하나 + 헛치면 휘청 모션, 넉백이 제멋대로. 모든 타격·헛스윙·처치·피격이 로그와 XP 로.
4. **진화** `EvolutionSequence`: 게이지 100% → 대사·HUD 깜빡임 → 웅크리고 우클릭 → 70틱 연출, 46틱에 단계 교체(모델 교체) → 새 단계 대사 풀로 `evolve_done` 대본.
5. **Lv.2**: 우클릭 직후 6틱 완벽 패링(피해 0 + 반격 4 + 경직), 12틱까지 패링(피해 0), 한 번 누를 때 한 번. 1.5초 안에 세 번 이어 맞히면 3타째 붉은 검기(앞 5.5블록, 4 피해).

## 5. ★ 모델·모션 교체 지점

| 무엇 | 파일 | 코드 연결 |
|---|---|---|
| 단계별 검 3D 모델 (Lv.1·2·3, Lv.4 분기 3) | `assets/relicblade/geo/item/relic_blade_lv{n}.geo.json` + `textures/item/relic_blade_lv{n}.png` (+ `_glowmask.png`) | `client/render/BladeModels` |
| Lv.4·5 분기 모델 | `relic_blade_lv4_fury`, `relic_blade_lv5_tempo` … | 같음 (없으면 아래 단계의 같은 분기 → …) |
| 코어 점멸 등 아이템 애니메이션 | `animations/item/relic_blade.animation.json` (`idle`, `ready`), 뼈 `core`, `blade`, `energy`(에너지 칼날 떨림), `orbit`(도는 고리·파편), `orb`, Lv.5 `halo`(광륜), `orbit2`(반대로 도는 궤도), `trim` — 모델에 없는 뼈는 건너뜀 | `RelicBladeItem.registerControllers` |
| 손에 든 위치·크기 | `models/item/relic_blade.json` 의 `display` (블록벤치 Display 탭 값) | - |
| 꽂힌 검 + 바위 | `geo/entity/embedded_blade.geo.json` 등, 애니메이션 `idle / struggle / drawn`, 뼈 `sword`, `core`, `chunk_a`, `chunk_b` | `client/render/EmbeddedBladeRenderer` |
| 플레이어 모션 | `assets/relicblade/player_animations/{이름}.json` (Emotecraft v3) | `blade/Motion` + `client/anim/PlayerMotions` |

**블록벤치에서 갈아끼우기:** GeckoLib 플러그인으로 모델을 만들고 *Export GeckoLib Model* → 같은 파일 이름으로 덮어쓰기.
애니메이션은 *Export Animations* 로 `relic_blade.animation.json` 에 `idle` / `ready` 이름으로. 코드 수정은 필요 없다.
지금 들어 있는 모델은 `tools/gen_models.py` 가 만든 것이고 블록벤치로 그대로 열린다 (File → Open Model → .geo.json).

### 0.3.0 연출 (`fx/`)

- `Phantoms`: 아이템 디스플레이 엔티티로 띄우는 3D 환영. 모양(`Kind`: glow, crescent, ring, clock, rune, void, moon, blade, spark, streak)은
  `items/phantom.json` 이 CustomModelData 문자열로 고르고 색은 CustomModelData 색으로 칠한다. 매 틱 크기·회전·위치를 보간, 수명이 끝나면 사라지고
  서버가 다시 켜질 때 남은 것은 태그(`relicblade_phantom`)로 지운다. 동시에 최대 240개.
- `Fx`: 참격·충격파·빛·불꽃·잔광·칼날·마법진 + 화면 효과(`ScreenFxPayload`: 섬광, 가장자리, 시간 정지, 맥박).
- 모양 바꾸기: `tools/gen_phantoms.py` 또는 `textures/item/phantom/{kind}.png` 를 덮어쓰기 (흰색일수록 지정 색이 그대로).

## 6. 확장 방법

- **새 기술**: `SkillSession` 을 상속해 `step` 을 채우고 `Skills.start` (재사용 대기는 `Skills` 에). 무적·자동 반격은 `invulnerable`/`allowDamage`.
- **새 분기**: `EvolutionPath` 에 상수와 점수식 → `Skills.tryUltimate` 의 switch 에 궁극기 → `lv4_{분기}.json` 대사 → 모델 `relic_blade_lv4_{분기}`.
- **Lv.6 같은 새 단계**: `BladeStage` 에 상수 추가, `maxPrototypeLevel` 올리기, 모델 `relic_blade_lv6(_분기)`, 대사 `lv6.json`.
- **새 대사 상황**: `DialogueTrigger` 에 상수 추가 → JSON 에 같은 키 → 상황이 생기는 곳에서 `DialogueManager.say`.
- **새 모션**: `Motion` 맨 뒤에 상수 추가 → `tools/gen_player_anims.py` 에 키프레임 → 재생은 `PlayerMotions.play` 또는 서버에서 `MotionPayload`.
- **새 로그 항목**: `CombatLog` 필드·CODEC·`Stat`·배열 변환에 추가 (`optionalFieldOf` 라 예전 데이터 호환).

## 7. 생성기 (tools/)

| 스크립트 | 만드는 것 |
|---|---|
| `gen_models.py` | 검·바위 모델, 텍스처(면마다 4배 해상도 + 빛 마스크), 아이템/엔티티 애니메이션, 손에 든 위치(바닐라 검과 같은 손잡이 위치를 계산) |
| `gen_player_anims.py` | 플레이어 모션 13개 (발도·진화 길이는 Java 상수를 읽음) |
| `gen_sounds.py` | 효과음 11개 합성 + sounds.json |
| `preview.py` | 게임 밖 미리보기 그림 (자체 렌더러, 게임 화면 아님) |
