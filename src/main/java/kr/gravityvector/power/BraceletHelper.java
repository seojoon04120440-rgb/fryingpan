package kr.gravityvector.power;

import dev.emi.trinkets.api.TrinketsApi;
import kr.gravityvector.item.GravityBraceletItem;
import net.minecraft.entity.LivingEntity;

/** Trinkets 슬롯에서 그래비티 브레이슬릿 착용 여부. */
public final class BraceletHelper {
	private BraceletHelper() {
	}

	public static boolean hasBracelet(LivingEntity entity) {
		return TrinketsApi.getTrinketComponent(entity)
				.map(c -> c.isEquipped(stack -> stack.getItem() instanceof GravityBraceletItem))
				.orElse(false);
	}
}
