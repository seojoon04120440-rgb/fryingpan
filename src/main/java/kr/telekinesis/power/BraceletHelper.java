package kr.telekinesis.power;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketComponent;
import dev.emi.trinkets.api.TrinketsApi;
import kr.telekinesis.item.TelekineticBraceletItem;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Pair;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Trinkets 슬롯에서 장착한 브레이슬릿을 찾는다. */
public final class BraceletHelper {
	private BraceletHelper() {
	}

	/** 장착한 브레이슬릿 중 가장 높은 코어 등급. 없으면 null. */
	@Nullable
	public static CoreTier equippedCore(LivingEntity entity) {
		Optional<TrinketComponent> comp = TrinketsApi.getTrinketComponent(entity);
		if (comp.isEmpty()) return null;
		List<Pair<SlotReference, ItemStack>> equipped =
				comp.get().getEquipped(stack -> stack.getItem() instanceof TelekineticBraceletItem);
		CoreTier best = null;
		for (Pair<SlotReference, ItemStack> pair : equipped) {
			CoreTier tier = ((TelekineticBraceletItem) pair.getRight().getItem()).getCore();
			if (best == null || tier.ordinal() > best.ordinal()) best = tier;
		}
		return best;
	}
}
