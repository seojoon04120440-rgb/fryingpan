package kr.telekinesis.item;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketItem;
import kr.telekinesis.power.CoreTier;
import kr.telekinesis.power.TelekinesisBalance;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 염동력 브레이슬릿. 황동 프레임 + 코어. 연료/충전 없이 동작하며 코어 등급이 곧 성능.
 * Trinkets {@code hand/bracelet} 슬롯 전용 (data/trinkets/tags/items/hand/bracelet.json).
 */
public class TelekineticBraceletItem extends TrinketItem {
	private final CoreTier core;

	public TelekineticBraceletItem(CoreTier core, Settings settings) {
		super(settings);
		this.core = core;
	}

	public CoreTier getCore() {
		return core;
	}

	@Override
	public boolean hasGlint(ItemStack stack) {
		return core == CoreTier.NETHERITE || super.hasGlint(stack);
	}

	@Override
	public void onEquip(ItemStack stack, SlotReference slot, LivingEntity entity) {
		World world = entity.getWorld();
		if (!world.isClient) {
			world.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
					SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 0.8f + core.ordinal() * 0.15f);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.telekinesis.core", core.displayName()).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.slot").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.key").formatted(Formatting.DARK_PURPLE));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.mode_a").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.mode_sword").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.mode_dual").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.mode_b").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.scroll").formatted(Formatting.DARK_GRAY));
		if (core.atLeast(TelekinesisBalance.DIAMOND_TOOLS.core())) {
			tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.unlocks_diamond").formatted(Formatting.AQUA));
		}
		if (core.atLeast(TelekinesisBalance.NETHERITE_TOOLS.core())) {
			tooltip.add(Text.translatable("tooltip.telekinesis.bracelet.unlocks_netherite").formatted(Formatting.DARK_PURPLE));
		}
	}
}
