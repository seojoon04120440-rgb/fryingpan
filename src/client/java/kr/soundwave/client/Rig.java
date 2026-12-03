package kr.soundwave.client;

import java.util.List;

import kr.soundwave.SoundwaveMod;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.joml.Vector3f;

/**
 * 악기마다 다른 것: 모델 축소 비율, 스트랩 버튼 자리, 긱백. 메는 위치·각도·크기와 손 위치는 모두 같다
 * (베이스도 기타와 같은 기준점에 설계했다: tools/gen_bass.py).
 */
final class Rig {
	final Item item;
	final boolean bass;
	/** 모델 파일이 설계 좌표를 (8,8,8) 중심으로 줄인 비율 */
	final float shrink;
	final Vector3f horn;
	final Vector3f tail;
	final Vector3f bagAnchor;
	final float bagShrink;
	private ItemStack display;
	private ItemStack bag;

	private Rig(Item item, boolean bass, float shrink, Vector3f horn, Vector3f tail, Vector3f bagAnchor, float bagShrink) {
		this.item = item;
		this.bass = bass;
		this.shrink = shrink;
		this.horn = horn;
		this.tail = tail;
		this.bagAnchor = bagAnchor;
		this.bagShrink = bagShrink;
	}

	private static Rig guitar;
	private static Rig heavyBass;

	static Rig of(ItemStack stack) {
		if (stack.isOf(SoundwaveMod.DISTORTION_GUITAR)) {
			if (guitar == null) {
				guitar = new Rig(SoundwaveMod.DISTORTION_GUITAR, false, 0.8F, new Vector3f(2.95F, 4.95F, 8.1F),
						new Vector3f(7.9F, -17.7F, 8.1F), new Vector3f(8.0F, -19.5F, 5.6F), 0.8F);
			}
			return guitar;
		}
		if (stack.isOf(SoundwaveMod.HEAVY_BASS)) {
			if (heavyBass == null) {
				heavyBass = new Rig(SoundwaveMod.HEAVY_BASS, true, 0.7F, new Vector3f(2.9F, 9.55F, 8.15F),
						new Vector3f(7.5F, -21.45F, 8.15F), new Vector3f(8.0F, -23.0F, 5.6F), 0.66F);
			}
			return heavyBass;
		}
		return null;
	}

	ItemStack display() {
		if (this.display == null) {
			this.display = new ItemStack(this.item);
		}
		return this.display;
	}

	/** custom_model_data 1 = 긱백 모델 */
	ItemStack bag() {
		if (this.bag == null) {
			this.bag = new ItemStack(this.item);
			this.bag.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of(1.0F), List.of(), List.of(), List.of()));
		}
		return this.bag;
	}
}
