package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Difficulty;

/** 수상한 레시피: 블록에 쓰면 미치광이 셰프를 다시 부른다. */
public class SummonItem extends Item {
	public SummonItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (!(context.getWorld() instanceof ServerWorld world)) {
			return ActionResult.SUCCESS;
		}
		var player = context.getPlayer();
		if (world.getDifficulty() == Difficulty.PEACEFUL) {
			if (player != null) {
				player.sendMessage(Text.translatable("message.fryingpan.summon_peaceful").formatted(Formatting.RED), true);
			}
			return ActionResult.FAIL;
		}
		BlockPos pos = context.getBlockPos().offset(context.getSide());
		double x = pos.getX() + 0.5;
		double y = pos.getY();
		double z = pos.getZ() + 0.5;
		if (!world.isSpaceEmpty(new Box(x - 0.45, y, z - 0.45, x + 0.45, y + 2.65, z + 0.45))) {
			if (player != null) {
				player.sendMessage(Text.translatable("message.fryingpan.summon_blocked").formatted(Formatting.RED), true);
			}
			return ActionResult.FAIL;
		}
		MadChefEntity boss = KitchenBoss.MAD_CHEF.create(world, SpawnReason.SPAWN_ITEM_USE);
		if (boss == null) {
			return ActionResult.FAIL;
		}
		boss.refreshPositionAndAngles(x, y, z, player == null ? 0.0F : player.getYaw() + 180.0F, 0.0F);
		world.spawnEntity(boss);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, x, y + 1.0, z, 60, 0.6, 1.2, 0.6, 0.02);
		world.playSound(null, x, y, z, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, 1.5F, 0.7F);
		if (player == null || !player.isCreative()) {
			context.getStack().decrement(1);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.suspicious_recipe").formatted(Formatting.GRAY));
	}
}
