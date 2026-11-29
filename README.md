# 주방 무기 모드 (Fabric 1.21.4)

저장소: https://github.com/seojoon04120440-rgb/fryingpan

## 프라이팬
| 조작 | 효과 |
|---|---|
| 좌클릭 | 내려찍기. 공격력 12, 공격속도 1.2, 사거리 4블록, 주변 1.75블록에 7 피해 |
| 우클릭 꾹 | 방패. 정면 공격을 막음 (도끼에도 풀리지 않음) |
| F | 지글지글 대강타: 반경 5블록 18 피해 + 띄우기 + 화상, 재사용 8초 |

## 대왕 밀대
| 조작 | 효과 |
|---|---|
| 좌클릭 | 대왕 밀대 굴리기: 폭 약 4.8블록, 약 8블록 전진, 5 피해, 재사용 1.2초. 직접 타격과 블록 부수기는 없음 |
| F | 납작 프레스: 조준한 곳(16블록 이내)에 초대형 밀대 낙하, 반경 4블록 16 피해 + 둔화 IV·약화 4초, 재사용 10초 |

## 공통
- 내구도가 없어서 부서지지 않습니다.
- 왼손에는 들 수 없습니다. F는 "손 바꾸기" 키 설정을 따라갑니다.

## 빌드 (jar 만들기)
윈도우는 `BUILD.bat` 더블클릭이 가장 간단합니다. 커스포지에 넣는 순서는 `설치방법.txt` 에 있습니다.

방법 A: 내 컴퓨터
1. JDK 25 설치 (빌드용, 공식 Fabric 템플릿의 빌드 설정)
2. 압축을 푼 폴더에서 `gradlew.bat build` (맥/리눅스는 `sh gradlew build`)
3. `build/libs/fryingpan-1.1.0.jar` 생성 (`-sources` 가 붙은 파일은 필요 없음)

방법 B: GitHub (설치 없이)
1. 새 저장소에 폴더 내용을 전부 올리기 (`.github` 폴더 포함)
2. Actions 탭 → build 실행 결과 → Artifacts 다운로드

## 설치 (친구들도 동일)
1. 마인크래프트 1.21.4용 Fabric Loader 설치
2. `mods` 폴더에 Fabric API (1.21.4용)와 `fryingpan-1.1.0.jar` 넣기
3. 서버에서 플레이하면 서버와 접속자 모두 설치해야 합니다.

## 얻기
- 크리에이티브: 전투 탭
- 명령어: `/give @s fryingpan:frying_pan`, `/give @s fryingpan:rolling_pin`
- 조합: 프라이팬은 철 주괴 4개(오른쪽 위 2x2) + 막대기 1개(왼쪽 아래), 밀대는 대각선으로 막대기·원목·막대기

## 수치 바꾸기
- 공격력·범위·쿨타임: `src/main/java/kr/fryingpan/PanConfig.java`
- 모션: `src/client/java/kr/fryingpan/client/FryingPanAnimation.java`
- 밀대 수치: `src/main/java/kr/fryingpan/PinConfig.java`

## 자동 테스트
`./gradlew runGametest`: 방패 막기, 밀대 굴리기, 프레스를 서버에서 확인합니다.
