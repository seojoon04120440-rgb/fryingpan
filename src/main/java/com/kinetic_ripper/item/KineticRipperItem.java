package com.kinetic_ripper.item;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.combat.RipperCombat;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class KineticRipperItem extends Item {
	/** 클라이언트가 채워 넣는 우클릭 처리. 서버에서는 아무 일도 하지 않는다. */
	public static Runnable clientUse = () -> {
	};

	public KineticRipperItem(Settings settings) {
		super(settings);
	}

	public static boolean isHeld(LivingEntity entity) {
		return entity.getMainHandStack().getItem() instanceof KineticRipperItem;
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
		if (world.isClient || !(entity instanceof ServerPlayerEntity player)) {
			return;
		}
		if (world.getTime() % RipperConfig.RPM_DECAY_INTERVAL != 0) {
			return;
		}
		RipperState state = RipperState.read(stack);
		boolean held = player.getMainHandStack() == stack;
		boolean dirty = false;
		if (state.hookActive && (!held || !RipperCombat.hasHook(player))) {
			state.clearHook();
			dirty = true;
		}
		long idle = world.getTime() - state.lastActive;
		if (state.rpm > 0f && !(held && RipperCombat.isBusy(player)) && (idle > RipperConfig.RPM_IDLE_TICKS || idle < 0)) {
			state.rpm = Math.max(0f, state.rpm - RipperConfig.RPM_DECAY);
			dirty = true;
		}
		if (dirty) {
			state.write(stack);
		}
	}

	@Override
	public boolean isDamageable() {
		return false;
	}

	@Override
	public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		return false;
	}

	/** RPM 이 바뀔 때마다 손을 내렸다 올리는 동작이 나오지 않게 한다. */
	@Override
	public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.kinetic_ripper.rpm", Math.round(RipperState.read(stack).rpm)).formatted(Formatting.GOLD));
		for (String line : new String[] {"attack", "hook", "dive", "overdrive"}) {
			tooltip.add(Text.translatable("tooltip.kinetic_ripper." + line).formatted(Formatting.GRAY));
		}
	}
}
