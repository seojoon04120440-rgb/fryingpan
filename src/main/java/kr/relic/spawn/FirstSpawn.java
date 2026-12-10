package kr.relic.spawn;

import kr.relic.RelicMod;
import kr.relic.registry.RelicAttachments;
import kr.relic.registry.RelicEntities;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * 첫 접속 이벤트: 플레이어가 처음 들어오면 (한 사람에 한 번) 바라보는 방향 3~4블록 앞,
 * 땅 위에 금 간 바위 거치대를 만들고 미지의 검을 꽂아 둔다.
 */
public final class FirstSpawn {
	/** 플레이어 앞 거리 (블록) */
	public static final double DISTANCE = 3.5;

	private FirstSpawn() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayerEntity player = handler.player;
			// 접속 처리가 끝난 다음 틱에 (청크·위치가 확정된 뒤)
			server.execute(() -> {
				// 가짜 플레이어(게임 테스트·다른 모드의 자동 플레이어)는 건너뛴다
				if (!player.isRemoved() && player.getClass() == ServerPlayerEntity.class
						&& !RelicAttachments.story(player).spawned()) {
					spawnFor(player);
				}
			});
		});
	}

	/** 이 플레이어 앞에 꽂힌 검을 만든다. 명령어(/relicblade spawn)도 이걸 쓴다 */
	public static EmbeddedBladeEntity spawnFor(ServerPlayerEntity player) {
		ServerWorld world = player.getServerWorld();
		float yaw = player.getYaw();
		double rad = yaw * MathHelper.RADIANS_PER_DEGREE;
		double x = player.getX() - MathHelper.sin((float) rad) * DISTANCE;
		double z = player.getZ() + MathHelper.cos((float) rad) * DISTANCE;
		BlockPos column = BlockPos.ofFloored(x, player.getY(), z);
		BlockPos ground = findGround(world, column, player.getBlockY());
		EmbeddedBladeEntity blade = placeAt(world, ground, yaw + 180.0F);
		blade.setOwner(player.getUuid());
		RelicAttachments.setStory(player, new RelicAttachments.Story(true, RelicAttachments.story(player).drawn()));
		RelicMod.LOG.info("{} 앞({})에 미지의 검을 꽂았습니다", player.getName().getString(), ground.up());
		return blade;
	}

	/** 땅(밟을 수 있는 가장 위 블록) 찾기. 너무 높거나 낮으면 플레이어 높이 근처로 */
	static BlockPos findGround(ServerWorld world, BlockPos column, int playerY) {
		BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column).down();
		if (Math.abs(top.getY() - playerY) > 6) {
			// 동굴·나무 위 등: 플레이어 발 높이에서 아래로 찾는다
			BlockPos.Mutable p = new BlockPos.Mutable(column.getX(), playerY, column.getZ());
			for (int i = 0; i < 8 && world.getBlockState(p).isAir(); i++) {
				p.move(Direction.DOWN);
			}
			return p.toImmutable();
		}
		return top;
	}

	/**
	 * ground 블록 위에 거치대를 만들고 검을 세운다. facingYaw 는 검의 앞면이 볼 방향.
	 * 땅 블록을 금 간 석재로 바꾸고 둘레에 이끼 낀 돌을 흩뿌린다 (블록 엔티티·기반암은 건드리지 않음).
	 */
	public static EmbeddedBladeEntity placeAt(ServerWorld world, BlockPos ground, float facingYaw) {
		Random random = world.getRandom();
		setIfSafe(world, ground, Blocks.CRACKED_STONE_BRICKS.getDefaultState());
		for (Direction dir : Direction.Type.HORIZONTAL) {
			BlockState rubble = switch (random.nextInt(4)) {
				case 0 -> Blocks.MOSSY_COBBLESTONE.getDefaultState();
				case 1 -> Blocks.COBBLESTONE.getDefaultState();
				case 2 -> Blocks.CRACKED_STONE_BRICKS.getDefaultState();
				default -> Blocks.MOSSY_STONE_BRICKS.getDefaultState();
			};
			setIfSafe(world, ground.offset(dir), rubble);
		}
		// 검이 설 자리와 그 위를 비운다 (풀·꽃 등)
		for (int dy = 1; dy <= 2; dy++) {
			BlockPos above = ground.up(dy);
			if (!world.getBlockState(above).isAir() && world.getBlockState(above).getCollisionShape(world, above).isEmpty()) {
				world.setBlockState(above, Blocks.AIR.getDefaultState());
			}
		}
		EmbeddedBladeEntity blade = new EmbeddedBladeEntity(RelicEntities.EMBEDDED_BLADE, world);
		blade.refreshPositionAndAngles(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5, facingYaw, 0.0F);
		blade.setYaw(facingYaw);
		world.spawnEntity(blade);
		return blade;
	}

	private static void setIfSafe(ServerWorld world, BlockPos pos, BlockState state) {
		BlockState old = world.getBlockState(pos);
		if (old.isOf(Blocks.BEDROCK) || old.hasBlockEntity() || old.isAir() || !old.getFluidState().isEmpty()) {
			return;
		}
		world.setBlockState(pos, state);
	}
}
