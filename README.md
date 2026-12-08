# 사운드 웨이브: 심포니 오브 디스트럭션 (Soundwave: Symphony of Destruction)

마인크래프트 1.21.4 Fabric 모드. 디스토션 일렉기타를 스트랩으로 메고, 실제 기타 연주 자세와 합성한 디스토션 기타 소리,
눈부신 하얀 음파 구슬(순백 공명 구체) 광역 폭발로 싸웁니다. 휘두르기 모션이나 칼날 참격 연출은 없습니다.

## 만든 방법
- 기타 3D 모델·텍스처: `tools/gen_guitar.py` (사진 속 슈퍼스트랫 참고, 상표 글자 없음)
- 4현 베이스 3D 모델·긱백: `tools/gen_bass.py` (재즈베이스 계열 참고, 상표 글자 없음), 소리 `tools/gen_bass_sounds.py`, 3인칭 모션 `tools/gen_bass_anims.py`
- 풀 드럼 세트 3D 모델·스틱·심벌: `tools/gen_drums.py` (5기통 어쿠스틱 세트 참고, 상표 글자 없음, 블록 실제 크기), 소리 `tools/gen_drum_sounds.py`, 3인칭 모션 `tools/gen_drum_anims.py` (팔과 손목 각도를 함께 풀어 스틱 끝이 북에 닿게)
- 스테이지 신디사이저 미니 건반·61건반·X 스탠드: `tools/gen_synth.py`, 소리 `tools/gen_synth_sounds.py`, 3인칭 모션 `tools/gen_synth_anims.py`
- 콘서트 바이올린·활·송진: `tools/gen_violin.py` (붉은 호박색 니스의 클래식 바이올린, 상표 없음), 소리 `tools/gen_violin_sounds.py`, 몸에 놓는 자리 `tools/violin_fit.py`, 3인칭 모션 `tools/gen_violin_anims.py` (활 털이 늘 현 위에 닿게 활 놓임을 함께 계산)
- 알토 색소폰·셰이프 케이스: `tools/gen_sax.py` (금빛 래커 알토, 상표 없음), 소리 `tools/gen_sax_sounds.py`, 3인칭 모션 `tools/gen_sax_anims.py` (마우스피스가 늘 입에 오게 색소폰 놓임을 함께 계산)
- DJ 컨트롤러 & 런치패드·스탠드·노트북: `tools/gen_dj.py` (8x8 런치패드, 듀얼 조그 컨트롤러, 상표 없음), 소리 `tools/gen_dj_sounds.py`, 3인칭 모션 `tools/gen_dj_anims.py`
- 보컬 마이크·마이크 스탠드: `tools/gen_mic.py` (핸드헬드 다이내믹 마이크, 삼각대 스탠드, 상표 없음), 소리 `tools/gen_vocal_sounds.py`, 3인칭 모션 `tools/gen_vocal_anims.py`
- 효과음: `tools/gen_sounds.py` (카플러스-스트롱 현 + 오버드라이브 클리핑 + 앰프 캐비닛 필터)
- 3인칭 연주 모션(playerAnimator): `tools/gen_anims.py` (팔 각도는 `tools/layout.py` 가 기타 위치에서 계산)
- 1인칭 배치: `tools/fp_layout.py`
- 수치: `src/main/java/kr/soundwave/GuitarConfig.java`, `BassConfig.java`, `DrumConfig.java`, `SynthConfig.java`, `ViolinConfig.java`, `AltoSaxConfig.java`, `DjConfig.java`, `VocalConfig.java`

## 빌드
`./gradlew build` → `build/libs/soundwave-1.10.0.jar`. GitHub 에서는 soundwave 가지에 올리면 Actions 가 빌드하고 다운로드 페이지를 만듭니다.
