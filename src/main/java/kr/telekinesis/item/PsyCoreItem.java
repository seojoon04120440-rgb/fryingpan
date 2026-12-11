package kr.telekinesis.item;

import kr.telekinesis.power.CoreTier;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** 브레이슬릿 업그레이드용 염동 코어 (기계 조합대로 제작 → 브레이슬릿과 다시 조합). */
public class PsyCoreItem extends Item {
	private final CoreTier tier;

	public PsyCoreItem(CoreTier tier, Settings settings) {
		super(settings);
		this.tier = tier;
	}

	public CoreTier getTier() {
		return tier;
	}

	@Override
	public boolean hasGlint(ItemStack stack) {
		return true;
	}

	@Override
	public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.telekinesis.psy_core." + tier.id).formatted(Formatting.GRAY));
	}
}
