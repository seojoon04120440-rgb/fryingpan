package kr.relic.registry;

import kr.relic.RelicMod;
import kr.relic.blade.BladeData;
import net.minecraft.component.ComponentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/** 아이템 DataComponent */
public final class RelicComponents {
	/** 검의 진화 단계·XP·전투 로그 ({@link BladeData}) */
	public static ComponentType<BladeData> BLADE;

	private RelicComponents() {
	}

	public static void register() {
		BLADE = Registry.register(Registries.DATA_COMPONENT_TYPE, RelicMod.id("blade"),
				ComponentType.<BladeData>builder().codec(BladeData.CODEC).packetCodec(BladeData.PACKET_CODEC).cache().build());
	}
}
