# Create: Kinetic Ripper (키네틱 리퍼)

Fabric 1.20.1 모드. 팔뚝에 끼우는 톱날 건틀릿과 와이어 훅. Create 는 선택 사항입니다.

- 필요: Fabric Loader 0.15.11 이상, Fabric API 0.92.2+1.20.1 (서버·접속자 모두 설치)
- 얻기: 전투 탭, 또는 `/give @s kinetic_ripper:kinetic_ripper`
- 수치 조절: `src/main/java/com/kinetic_ripper/RipperConfig.java`

## 조작
| 입력 | 동작 |
|---|---|
| 좌클릭 (누르고 있으면 이어짐) | 3단 톱날 난무. 1타 끌어당기기, 2타 틱 피해, 3타 360° 피니셔 |
| 우클릭 | 와이어 훅 사출. 다시 우클릭하거나 Shift 를 누르면 관성 점프와 함께 해제 |
| 훅 이동 중 좌클릭 | 다이브 컷. 지나는 몹을 베고 멈춘 자리에 충격파 |
| R (RPM 40 이상) | 1.5초 오버드라이브 |

RPM 이 100 이 되면 증기가 터져 주변을 밀어내고 60 으로 돌아갑니다. 경험치와 내구도는 쓰지 않습니다.

## 조합법
- Create 가 있으면 기계식 조합기 5x5: `kinetic_ripper_mechanical_crafting.json`
- 없으면 작업대 3x3: 석재 절단기 2, 피스톤, 금 주괴 2, 레드스톤 블록, 철 블록 2, 철사 덫 갈고리

## 빌드
`./gradlew build` (JDK 17). 모양·텍스처·소리는 `tools/` 의 스크립트로 다시 만들 수 있습니다.
