package kr.soundwave;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;

/**
 * 크리에이티브 탭을 악기마다 구역으로 나눈다 (Create Aeronautics 의 탭처럼).
 * 구역마다 첫 줄 9칸은 배너 자리, 그 아래에 악기들, 남는 칸은 빈칸으로 채워 다음 구역이 새 줄에서 시작하게 한다.
 * 배너·빈칸은 보이지 않는 표시용 아이템(tab_section)이고, 클라이언트가 그 위에 배너 그림과 이름을 그린다
 * (client: TabBanners). 검색 탭에는 나오지 않는다.
 */
public final class TabSections {
	public static final int HEAD = 0;
	public static final int CELL = 1;
	public static final int BLANK = 2;
	/** 구역 이름 (lang: itemGroup.soundwave.section.&lt;이름&gt;, 배너 그림: textures/gui/section/&lt;이름&gt;.png) */
	public static final String[] SECTIONS = {"guitar", "bass", "drum", "synth", "violin", "alto_sax", "dj", "vocal"};

	private TabSections() {
	}

	private static ItemStack marker(int section, int kind, int index) {
		ItemStack stack = new ItemStack(SoundwaveMod.TAB_SECTION);
		// 같은 아이템을 두 번 넣으면 게임이 멈추므로 칸마다 번호를 달리한다.
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(
				List.of((float) section, (float) kind, (float) index), List.of(), List.of(), List.of()));
		return stack;
	}

	public static int section(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		return data == null || data.floats().isEmpty() ? -1 : Math.round(data.floats().get(0));
	}

	public static int kind(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		return data == null || data.floats().size() < 2 ? -1 : Math.round(data.floats().get(1));
	}

	private static ItemStack performance(ItemStack stack) {
		DistortionGuitarItem.setPerformance(stack, true);
		return stack;
	}

	static void fill(ItemGroup.Entries entries) {
		section(entries, 0, List.of(new ItemStack(SoundwaveMod.DISTORTION_GUITAR)),
				List.of(performance(new ItemStack(SoundwaveMod.DISTORTION_GUITAR))));
		section(entries, 1, List.of(new ItemStack(SoundwaveMod.HEAVY_BASS)),
				List.of(performance(new ItemStack(SoundwaveMod.HEAVY_BASS))));
		section(entries, 2, List.of(new ItemStack(SoundwaveMod.FULL_DRUM_KIT)),
				List.of(performance(new ItemStack(SoundwaveMod.FULL_DRUM_KIT))));
		section(entries, 3, List.of(new ItemStack(SoundwaveMod.STAGE_SYNTH)),
				List.of(performance(new ItemStack(SoundwaveMod.STAGE_SYNTH))));
		section(entries, 4, List.of(new ItemStack(SoundwaveMod.CONCERT_VIOLIN)),
				List.of(performance(new ItemStack(SoundwaveMod.CONCERT_VIOLIN))));
		section(entries, 5, List.of(new ItemStack(SoundwaveMod.ALTO_SAXOPHONE)),
				List.of(performance(new ItemStack(SoundwaveMod.ALTO_SAXOPHONE))));
		section(entries, 6, List.of(new ItemStack(SoundwaveMod.DJ_CONTROLLER)),
				List.of(performance(new ItemStack(SoundwaveMod.DJ_CONTROLLER))));
		section(entries, 7, List.of(new ItemStack(SoundwaveMod.VOCAL_MIC)),
				List.of(performance(new ItemStack(SoundwaveMod.VOCAL_MIC))));
	}

	/** main: 검색에도 나오는 악기, extra: 이 탭에만 (공연 모드로 맞춰 둔 악기) */
	private static void section(ItemGroup.Entries entries, int section, List<ItemStack> main, List<ItemStack> extra) {
		int index = 0;
		entries.add(marker(section, HEAD, index++), ItemGroup.StackVisibility.PARENT_TAB_ONLY);
		for (int i = 1; i < 9; i++) {
			entries.add(marker(section, CELL, index++), ItemGroup.StackVisibility.PARENT_TAB_ONLY);
		}
		main.forEach(stack -> entries.add(stack));
		extra.forEach(stack -> entries.add(stack, ItemGroup.StackVisibility.PARENT_TAB_ONLY));
		int used = main.size() + extra.size();
		for (int i = used % 9 == 0 ? 9 : used % 9; i < 9; i++) {
			entries.add(marker(section, BLANK, index++), ItemGroup.StackVisibility.PARENT_TAB_ONLY);
		}
	}
}
