package kr.relic.client.render;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import kr.relic.RelicMod;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.cache.GeckoLibCache;

/**
 * ★ 3D 모델 연결 지점 ★
 *
 * <p>단계마다 어떤 블록벤치(GeckoLib) 모델을 쓸지 여기서 정한다. 파일 규칙:
 * <pre>
 * assets/relicblade/geo/item/{모델 이름}.geo.json          모양 (블록벤치: File → Export → Export GeckoLib Model)
 * assets/relicblade/textures/item/{모델 이름}.png           텍스처
 * assets/relicblade/textures/item/{모델 이름}_glowmask.png  빛나는 부분 (코어·회로). 없어도 됨
 * assets/relicblade/animations/item/relic_blade.animation.json  모든 단계가 함께 쓰는 애니메이션 (idle, ready)
 * </pre>
 * 모델 이름은 {@link BladeStage#modelKey} (relic_blade_lv1, relic_blade_lv2, relic_blade_lv3, relic_blade_lv4)
 * 이고, Lv.4·Lv.5 는 분기별로 relic_blade_lv4_fury / relic_blade_lv5_tempo 처럼 분기 모델을 먼저 찾는다.
 *
 * <p><b>갈아끼우기:</b> 같은 이름으로 파일을 덮어쓰면 끝 (코드 수정 없음). 아직 없는 단계(Lv.3, Lv.4)는
 * 파일이 생길 때까지 바로 아래 단계의 모델을 대신 쓴다. 그러니 relic_blade_lv3.geo.json 과 png 만 넣으면
 * 다음 실행부터 Lv.3 검이 그 모델로 보인다.
 *
 * <p>애니메이션 규칙: 모든 모델에 core 뼈(코어 점멸)가 있어야 하고, 손잡이 쪽 원점은 [0, 0, 0] 근처에 둔다
 * (손에 쥐는 위치). 뼈 이름이 다르면 애니메이션만 빠지고 모델은 그대로 보인다.
 * 손에 들었을 때의 위치·크기는 assets/relicblade/models/item/relic_blade.json 의 display 값
 * (블록벤치 Display 탭에서 맞춘 값을 그대로 붙여 넣으면 된다).
 */
public final class BladeModels {
	public static final Identifier ANIMATION = RelicMod.id("animations/item/relic_blade.animation.json");
	/** 꽂힌 검 (바위 거치대 포함) */
	public static final Identifier EMBEDDED = RelicMod.id("embedded_blade");

	private BladeModels() {
	}

	public static Identifier geo(String modelKey) {
		return RelicMod.id("geo/item/" + modelKey + ".geo.json");
	}

	public static Identifier texture(String modelKey) {
		return RelicMod.id("textures/item/" + modelKey + ".png");
	}

	/** 이 검이 쓸 모델 이름 (파일이 있는 것 중 가장 알맞은 것) */
	public static String modelKey(@Nullable ItemStack stack) {
		BladeData data = stack == null || stack.isEmpty() ? BladeData.DEFAULT : BladeProgress.get(stack);
		for (String key : candidates(data)) {
			if (GeckoLibCache.getBakedModels().containsKey(geo(key))) {
				return key;
			}
		}
		return BladeStage.DORMANT.modelKey;
	}

	/** 찾는 순서: (Lv.4 분기 모델) → 이 단계 모델 → 아래 단계 모델들 */
	static List<String> candidates(BladeData data) {
		List<String> list = new ArrayList<>();
		BladeStage stage = data.stage();
		for (int level = stage.level; level >= 1; level--) {
			String key = BladeStage.byLevel(level).modelKey;
			data.path().ifPresent(path -> list.add(key + "_" + path.key));
			list.add(key);
		}
		return list;
	}
}
