# 체인소맨 모드 (Fabric 1.21.4)

다친 강아지 포치타를 길들여 함께 지내다가, 며칠 뒤 밤 야쿠자에게 배신당해 좀비 떼에 쓰러지면
쓰레기통 속에서 포치타와 계약하고 깨어나는 모드입니다. 그 뒤로는 **시동줄 키(기본 Y)** 로 언제든 변신합니다.

## 흐름
1. **포치타 찾기:** 평원·숲·초원·타이가·사바나에 드물게 다친 채 엎드려 있습니다. (새로 가 보는 지역에서 생김)
2. **길들이기:** 빵(34%) 또는 **잼 바른 식빵**(100%)을 들고 우클릭. 잼 바른 식빵 = 빵 + 달콤한 열매 → 2개.
   길들이면 따라다니며 같이 싸우고, 빈손 우클릭으로 앉히거나 일으킵니다.
3. **함께 지내기:** 포치타와 **3일**(마크 하루 20분)을 지내면 준비 끝.
4. **배신 (밤):** 포치타가 곁에 있는 밤, 야쿠자 셋이 일거리가 있다며 나타나고 5초 뒤 좀비로 변합니다.
   좀비 악마(보스)와 좀비 떼가 몰려옵니다. 이 이벤트 동안에는 **죽지 않고** 쓰러집니다. (2분을 버텨도 결국 깔립니다)
5. **각성 컷신 (처음 한 번만, 22초):** 쓰레기통 속에 버려지고, 카메라가 쓰레기통을 3인칭으로 비춥니다.
   포치타와의 대화 → 빨라지는 심장 박동 → 시동줄 → 전기톱 시동 → 뚜껑이 터지며 체인소맨으로 깨어남.
   소리와 쓰레기통 들썩임은 주변 친구들도 함께 듣고 봅니다.
6. **그 뒤:** 시동줄 키로 변신/해제.

## 변신 (체인소맨)
| 조작 (변신 중, 빈손) | 효과 |
|---|---|
| Y (시동줄) | 변신 / 해제. 피 15 이상 필요 |
| 좌클릭 (꾹 누르면 계속) | 톱질: 0.2초마다 5 피해, 상대 무적 시간 없이 드르륵 들어가고 거의 밀려나지 않음. 공격 게이지 없음. 사거리 +0.75 |
| 우클릭 짧게 | 돌진 베기: 앞으로 최대 6블록 돌진, 지나간 자리 10 피해. 재사용 2.5초 |
| 우클릭 꾹 | 갈아버리기: 앞쪽 3블록 부채꼴을 0.2초마다 3 피해로 갈며 붙잡아 둠(둔화). 최대 5초, 누르는 동안 걸음 느려짐 |
| Z | 회전 베기: 반경 3.5블록 12 피해 + 밀치기. 재사용 5초 |
| X | 사슬: 18블록. 생물에 걸리면 6 피해 + 끌어옴 + 둔화, 벽·땅에 걸리면 그쪽으로 날아감(그동안 낙하 피해 없음). 재사용 6초 |
| C | 폭주: 피 30을 써서 8초 동안 톱질 +2 피해·간격 0.15초, 이동 +10%, 흡혈 두 배. 재사용 30초 |

- 피 게이지 (0~100): 변신 중 1초에 1씩 줄고, 벤 피해 1당 1 찹니다. 0이 되면 변신이 풀리고 잠시 지칩니다. 변신하지 않았을 때는 1.5초에 1씩 다시 찹니다.
- 흡혈: 벤 피해의 25% (폭주 중 50%). 버티기: 변신 중 죽을 피해를 피 50으로 한 번 버팀.
- 블록을 보고 우클릭하면 문·상자는 평소처럼 쓰입니다. 변신 중 빈손으로 생물을 우클릭하면 상호작용 대신 스킬이 나갑니다.
- 변신할 때 머리와 팔뚝 톱날이 피를 튀기며 팍 튀어나옵니다. 1인칭에서는 머리를 뺀 몸이 보여서 내려다보거나 휘두르면 톱이 보입니다.
- 체인: 톱날의 톱니가 늘 돌고, 싸우는 중·갈기·폭주 때는 빨리 돕니다. 혀는 싸울 때 나옵니다.
- 키는 설정 → 조작 → 체인소맨에서 바꿀 수 있습니다. (Z·X·C 는 주방 무기 모드나 바닐라 단축바 저장 키와 겹칠 수 있음)

## 관절 모델 (GeckoLib)
**변신 모습 원본은 `models/chainsaw_form.bbmodel` (사용자가 블록벤치로 만든 모델)** 입니다. 고친 뒤에는
`python3 tools/organize_bbmodel.py 새파일.bbmodel models/chainsaw_form.bbmodel` 로 뼈·칸을 정리하고
`python3 tools/bbmodel_to_geo.py models/chainsaw_form.bbmodel src/main/resources/assets/chainsawman/geo/entity/chainsaw_form.geo.json src/main/resources/assets/chainsawman/textures/entity/chainsaw_form.png`
으로 모드에 넣습니다. 혀(`tongue` 뼈)는 공격·포효·회전 베기 뒤 3초 동안 나와서 흔들립니다.

변신한 모습은 바닐라 6조각 대신 **팔꿈치·무릎이 있는 모델**로 그립니다 (`assets/chainsawman/geo/entity/chainsaw_form.geo.json`).
지금 모델과 포치타·변신 텍스처는 **임시(마네킹·강아지)** 입니다. 블록벤치(GeckoLib 플러그인, Bedrock 모델)로 열어
모양과 텍스처를 바꾸면 됩니다. 뼈 이름만 그대로 두세요.

- 변신: `root > waist > body > head > head_mount`, `body > right_arm > right_forearm > right_mount` (왼쪽도 같음),
  `root > right_leg > right_shin` (왼쪽도 같음), `body > chest_mount`
- `*_mount` 뼈는 비어 있습니다. 톱날 같은 장식을 그 아래 자식으로 붙이면 머리·팔뚝을 따라 움직입니다.
- 포치타: `body > head > head_mount`, `body > back_mount`, 다리 4개, `tail`
- 애니메이션 이름(바꾸면 안 됨): 변신 `idle walk run sneak fall attack_right attack_left spin transform roar`,
  포치타 `idle walk sit injured bite`, 쓰레기통 `shut open beat burst`
- 임시 파일은 `python3 tools/gen_assets.py` 로 다시 만들 수 있고, `python3 tools/preview.py out.png entity/chainsaw_form roar:1.0`
  으로 게임 밖에서 자세를 그려 볼 수 있습니다.

## 명령어 (치트 켠 월드 / 관리자)
- `/chainsaw status` 계약 단계와 날 수
- `/chainsaw days 3` 포치타와 지낸 날을 바꿈
- `/chainsaw event` 지금 바로 배신 이벤트 (포치타가 없으면 데려옴)
- `/chainsaw awaken` 바로 쓰레기통 컷신
- `/chainsaw reset` 처음으로

## 설치 (친구들도 동일)
1. 마인크래프트 1.21.4용 Fabric Loader
2. `mods` 폴더에 Fabric API (1.21.4용)와 `chainsawman-*.jar` (GeckoLib 이 안에 들어 있음)
3. 서버에서 하려면 서버와 접속자 모두 설치

## 빌드
`gradlew build` (JDK 21 이상) 또는 GitHub Actions 의 Artifacts. `./gradlew runGametest` 로 서버 자동 테스트.
