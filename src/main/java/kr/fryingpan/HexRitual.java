package kr.fryingpan;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.LeveledCauldronBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

/**
 * 저주받은 밀 의식: 밤에, 영혼 모닥불(또는 영혼 불) 위의 물 가마솥에
 * 건초 더미와 발효된 거미 눈을 함께 던져 넣는다.
 */
public final class HexRitual {
	private static final int PERIOD = 10;
	private static final double RANGE = 16.0;

	private HexRitual() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerWorld world = server.getOverworld();
			if (server.getTicks() % PERIOD != 0 || !isNight(world.getTimeOfDay())) {
				return;
			}
			for (ServerPlayerEntity player : world.getPlayers()) {
				Box box = player.getBoundingBox().expand(RANGE);
				for (ItemEntity hay : world.getEntitiesByClass(ItemEntity.class, box,
						entity -> entity.isAlive() && entity.getStack().isOf(Items.HAY_BLOCK))) {
					brew(world, hay.getBlockPos());
				}
			}
		});
	}

	public static boolean isNight(long time) {
		long day = Math.floorMod(time, 24000L);
		return day >= 13000L && day < 23000L;
	}

	/** 가마솥 한 칸에서 의식을 한 번 치른다. (밤인지는 부르는 쪽이 본다) */
	static boolean brew(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		BlockState below = world.getBlockState(pos.down());
		boolean soul = below.isOf(Blocks.SOUL_FIRE)
				|| below.isOf(Blocks.SOUL_CAMPFIRE) && below.get(CampfireBlock.LIT);
		if (!state.isOf(Blocks.WATER_CAULDRON) || !soul) {
			return false;
		}
		ItemEntity hay = find(world, pos, Items.HAY_BLOCK);
		ItemEntity eye = find(world, pos, Items.FERMENTED_SPIDER_EYE);
		if (hay == null || eye == null) {
			return false;
		}
		take(hay);
		take(eye);
		LeveledCauldronBlock.decrementFluidLevel(state, world, pos);
		ItemEntity wheat = new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
				new ItemStack(KitchenMaterials.CURSED_WHEAT), 0.0, 0.25, 0.0);
		wheat.setToDefaultPickupDelay();
		world.spawnEntity(wheat);
		double x = pos.getX() + 0.5;
		double y = pos.getY() + 1.0;
		double z = pos.getZ() + 0.5;
		world.spawnParticles(ParticleTypes.WITCH, x, y, z, 40, 0.3, 0.4, 0.3, 0.1);
		world.spawnParticles(ParticleTypes.SOUL, x, y, z, 14, 0.25, 0.5, 0.25, 0.05);
		world.spawnParticles(HexCurse.VOID, x, y, z, 24, 0.3, 0.3, 0.3, 0.0);
		ShearSkills.play(world, pos.toCenterPos(), SoundEvents.BLOCK_BREWING_STAND_BREW, 1.5F, 0.6F);
		ShearSkills.play(world, pos.toCenterPos(), SoundEvents.ENTITY_WITCH_CELEBRATE, 0.8F, 0.6F);
		return true;
	}

	private static ItemEntity find(World world, BlockPos pos, Item item) {
		return world.getEntitiesByClass(ItemEntity.class, new Box(pos),
				entity -> entity.isAlive() && entity.getStack().isOf(item)).stream().findFirst().orElse(null);
	}

	private static void take(ItemEntity entity) {
		ItemStack rest = entity.getStack().copy();
		rest.decrement(1);
		if (rest.isEmpty()) {
			entity.discard();
		} else {
			entity.setStack(rest);
		}
	}
}
