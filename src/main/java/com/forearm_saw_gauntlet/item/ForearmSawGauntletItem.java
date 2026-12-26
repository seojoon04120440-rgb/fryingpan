package com.forearm_saw_gauntlet.item;

import com.forearm_saw_gauntlet.combat.GauntletCombat;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class ForearmSawGauntletItem extends Item {
	private static final String DEPLOYED = "Deployed";
	/** 클라이언트가 채워 넣는 우클릭 처리. 서버에서는 아무 일도 하지 않는다. */
	public static Runnable clientUse = () -> {
	};

	public ForearmSawGauntletItem(Settings settings) {
		super(settings);
	}

	public static boolean isHeld(LivingEntity entity) {
		return entity.getMainHandStack().getItem() instanceof ForearmSawGauntletItem;
	}

	/** 모델의 deployed 프레디케이트가 읽는 값. */
	public static boolean isDeployed(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt != null && nbt.getBoolean(DEPLOYED);
	}

	public static void setDeployed(ItemStack stack, boolean deployed) {
		if (isDeployed(stack) == deployed) {
			return;
		}
		if (deployed) {
			stack.getOrCreateNbt().putBoolean(DEPLOYED, true);
		} else {
			stack.removeSubNbt(DEPLOYED);
		}
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (hand != Hand.MAIN_HAND) {
			return TypedActionResult.pass(stack);
		}
		if (world.isClient) {
			clientUse.run();
		}
		return TypedActionResult.consume(stack);
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		// 다른 칸으로 옮기거나 다시 접속했을 때 펼친 모습이 남지 않게 한다
		if (!world.isClient && entity instanceof ServerPlayerEntity player && isDeployed(stack)
				&& (player.getMainHandStack() != stack || !GauntletCombat.phase(player).open())) {
			setDeployed(stack, false);
		}
	}

	@Override
	public boolean isDamageable() {
		return false;
	}

	@Override
	public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		return !isDeployed(miner.getMainHandStack()) && !miner.isCreative();
	}

	/** 펼치고 접을 때 손을 내렸다 올리는 바닐라 동작이 끼어들지 않게 한다. */
	@Override
	public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
		for (String line : new String[] {"deploy", "swing", "overload"}) {
			tooltip.add(Text.translatable("tooltip.forearm_saw_gauntlet." + line).formatted(Formatting.GRAY));
		}
	}
}
