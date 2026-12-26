# 환도 (Hwando Art) 1.0.0

Minecraft 1.20.1 · Fabric Loader 0.15 이상 · Fabric API · Java 17. 서버에서 쓸 때는 서버와 접속자 모두 설치해야 합니다.

## 조작
- **좌클릭**: 칼집에 있으면 발도 베기, 뽑은 뒤에는 사선 → 올려 베기 → 내려베기. 한 번에 스태미나 18
- **우클릭 유지**: 막기. 유지에 초당 8, 막을 때마다 8 + 피해량 × 2
- **3초 동안 싸우지 않으면** 저절로 납도
- 스태미나가 0 이 되면 탈진. 35 까지 찰 때까지 베기와 막기가 안 되고 게이지가 붉게 점멸
- 추가 키 설정이 없어 다른 모드와 키가 겹치지 않음

## 조합법
- 칼집: `가죽 판자 검은염료 / 가죽 판자 빨간염료 / 철 판자 철`
- 환도: `_ _ 철블록 / 칼집 네더라이트파편 _ / 가죽 철블록 _`

## 빌드
`./gradlew build` → `build/libs/hwando_art-1.0.0.jar`

## 고치고 싶을 때
- 숫자(스태미나, 피해, 시간): `combat/HwandoConfig.java`
- 1인칭 자세와 베기 궤적: `client/render/HwandoPose.java`
- 생김새: `client/render/HwandoMesh.java`, 텍스처 `tools/gen_textures.py`
- 게이지: `client/hud/StaminaGauge.java`
- 인벤토리 모델: `tools/gen_models.py` · 소리: `tools/gen_sounds.py` (출처 `SOUNDS.md`)
- 게임 밖 미리보기: `tools/preview.sh <joml.jar> all` → `preview/`
