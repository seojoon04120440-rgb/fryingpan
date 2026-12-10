# ??? : 자아를 가진 진화형 무기 (relicblade)

마인크래프트 1.21.4 Fabric 모드. 수백 년 방치되어 썩은 목검이 된 자아 탑재 AI 병기 `???` 를 바위에서 뽑아,
주인에게 시비를 거는 검과 함께 싸우며 전투 데이터로 진화시킨다. (1차 프로토타입: Lv.1 → Lv.2)

## 플레이

| 조작 | Lv.1 `???` (낡은 목검) | Lv.2 `??? [각성 프로토콜]` |
|---|---|---|
| 좌클릭 | 막 휘두르기 (모션 3종 무작위, 넉백이 제멋대로, 헛치면 휘청) | 3단 베기, 1.5초 안에 3번 이어 맞히면 3타째 붉은 검기 (앞 5.5블록, 4 피해) |
| 우클릭 | 검을 툭 쳐 본다 (시비 대사) | 패링: 누른 직후 0.3초는 완벽 패링(피해 0 + 반격·경직), 0.6초까지 패링(피해 0). 한 번 누를 때 한 번 |
| 웅크리고 우클릭 | 게이지 100% 면 진화 | (Lv.3 은 아직 잠김) |

- 처음 접속하면 앞에 바위에 꽂힌 검이 있다. 다가가서 우클릭하면 발도 컷신 → 검을 받고 부팅 대사.
- 친구도 처음 접속할 때 각자 자기 검을 받는다 (남의 검은 뽑을 수 없음).
- 적중·치명타·처치·헛스윙·피격이 무기에 기록되고 XP 가 쌓인다. 핫바 오른쪽에 동기화 게이지.
- 검은 상황마다 대사를 한다 (첫 획득, 헛스윙 연속, 처치, 치명타, 체력 위험, 진화 준비 등). Lv.2 부터 말투가 누그러진다.

## 시험용 명령어 (치트 켠 월드)

```
/relicblade spawn          내 앞에 꽂힌 검 만들기
/relicblade give [단계]     검 받기 (1~4, 3·4는 모델·능력 미구현이라 Lv.2 모습)
/relicblade xp 200         손에 든 검에 XP (바로 진화 시험)
/relicblade stage 2        단계 바꾸기
/relicblade log            전투 로그 보기
/relicblade say kill       대사 시험 (boot, poke, whiff_streak, crit, low_health, evolve_ready ...)
/relicblade reset          첫 접속 이벤트를 다시 받기 (다시 접속)
```

## 빌드

- GitHub Actions 가 `relicblade` 가지에 올릴 때마다 빌드 + 서버 자동 테스트 + 미리보기 릴리스(jar)를 만든다.
- 내 컴퓨터: JDK 21 이상 → `./gradlew build` → `build/libs/relicblade-0.1.0.jar`
- 설치: Fabric Loader 1.21.4 + Fabric API + 이 jar (GeckoLib, playerAnimator 포함)

## 고치기

- 수치: `src/main/java/kr/relic/blade/BladeConfig.java`, 단계 표: `BladeStage.java`
- 대사: `src/main/resources/data/relicblade/blade_dialogue/lv1.json` ~ `lv4.json` (`/reload` 로 바로 반영)
- 3D 모델·모션 교체: `DESIGN.md` 5장
- 생성기 다시 돌리기: `python3 tools/gen_models.py`, `gen_player_anims.py`, `gen_sounds.py`, 미리보기 `preview.py`

설계 전체는 [DESIGN.md](DESIGN.md).
