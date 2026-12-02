package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * 개기일식의 백열 광량: 시전자 둘레의 빈 공간에 보이지 않는 광원 블록을 띄워, 동굴·밀폐된 실내·네더에서도
 * 주변이 환하게 밝아진다. 시전자를 따라 옮겨 다니고, 일식이 걷히면 모두 치운다. 공기 칸에만 놓는다.
 */
final class EclipseLights {
	private static final class Glow {
		ServerWorld world;
		BlockPos anchor;
		final Set<BlockPos> placed = new HashSet<>();
	}

	private static final Map<UUID, Glow> GLOWS = new HashMap<>();
	private static final BlockState LIGHT = Blocks.LIGHT.getDefaultState().with(Properties.LEVEL_15, 15);

	private EclipseLights() {
	}

	/** 시전자 자리를 따라 광원을 다시 놓는다. 2칸 넘게 움직였을 때만 옮긴다. */
	static void follow(ServerWorld world, PlayerEntity player, int radius) {
		Glow glow = GLOWS.get(player.getUuid());
		BlockPos anchor = player.getBlockPos().up();
		if (glow != null && glow.world == world && glow.anchor != null && glow.anchor.getManhattanDistance(anchor) <= 2) {
			return;
		}
		if (glow != null && glow.world != world) {
			clear(player);
			glow = null;
		}
		if (glow == null) {
			glow = new Glow();
			glow.world = world;
			GLOWS.put(player.getUuid(), glow);
		}
		glow.anchor = anchor;
		Set<BlockPos> wanted = new HashSet<>();
		int r = Math.max(2, radius);
		int[][] offsets = {{0, 1, 0}, {r, 0, 0}, {-r, 0, 0}, {0, 0, r}, {0, 0, -r},
				{r - 1, 1, r - 1}, {-r + 1, 1, r - 1}, {r - 1, 1, -r + 1}, {-r + 1, 1, -r + 1}};
		for (int[] o : offsets) {
			BlockPos pos = free(world, anchor.add(o[0], o[1], o[2]));
			if (pos != null) {
				wanted.add(pos);
			}
		}
		for (BlockPos pos : List.copyOf(glow.placed)) {
			if (!wanted.contains(pos)) {
				remove(world, pos);
				glow.placed.remove(pos);
			}
		}
		for (BlockPos pos : wanted) {
			if (!glow.placed.contains(pos) && world.getBlockState(pos).isAir()) {
				world.setBlockState(pos, LIGHT, 2);
				glow.placed.add(pos);
			}
		}
	}

	/** pos 근처(위아래 두 칸)에서 비어 있는 칸 */
	private static BlockPos free(ServerWorld world, BlockPos pos) {
		for (int dy : new int[] {0, 1, -1, 2}) {
			BlockPos at = pos.up(dy);
			if (world.isInBuildLimit(at) && (world.getBlockState(at).isAir() || world.getBlockState(at).isOf(Blocks.LIGHT))) {
				return at;
			}
		}
		return null;
	}

	private static void remove(ServerWorld world, BlockPos pos) {
		if (world.getBlockState(pos).isOf(Blocks.LIGHT)) {
			world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
		}
	}

	static void clear(PlayerEntity player) {
		Glow glow = GLOWS.remove(player.getUuid());
		if (glow != null) {
			glow.placed.forEach(pos -> remove(glow.world, pos));
		}
	}

	static void clearAll() {
		for (Glow glow : GLOWS.values()) {
			glow.placed.forEach(pos -> remove(glow.world, pos));
		}
		GLOWS.clear();
	}

	static int count(PlayerEntity player) {
		Glow glow = GLOWS.get(player.getUuid());
		return glow == null ? 0 : glow.placed.size();
	}

	static int count() {
		return GLOWS.values().stream().mapToInt(glow -> glow.placed.size()).sum();
	}
}
