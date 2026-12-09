package kr.chainsaw;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

/**
 * 쓰레기통. 모양은 GeckoLib 블록 모델로 그린다.
 * OCCUPIED: 각성하는 플레이어가 안에 들어 있음 (부딪힘 없음). OPEN: 뚜껑이 날아가 열려 있음.
 */
public class TrashCanBlock extends BlockWithEntity {
	public static final MapCodec<TrashCanBlock> CODEC = createCodec(TrashCanBlock::new);
	public static final BooleanProperty OCCUPIED = BooleanProperty.of("occupied");
	public static final BooleanProperty OPEN = BooleanProperty.of("open");
	public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;
	private static final VoxelShape SHAPE = Block2.cuboid(2, 0, 2, 14, 15, 14);

	public TrashCanBlock(Settings settings) {
		super(settings);
		this.setDefaultState(this.getStateManager().getDefaultState().with(OCCUPIED, false).with(OPEN, false)
				.with(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<net.minecraft.block.Block, BlockState> builder) {
		builder.add(OCCUPIED, OPEN, FACING);
	}

	@Nullable
	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		return this.getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.INVISIBLE;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(OCCUPIED) ? VoxelShapes.empty() : SHAPE;
	}

	@Nullable
	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new TrashCanBlockEntity(pos, state);
	}

	/** Block.createCuboidShape 의 짧은 이름 */
	private static final class Block2 {
		static VoxelShape cuboid(double x1, double y1, double z1, double x2, double y2, double z2) {
			return net.minecraft.block.Block.createCuboidShape(x1, y1, z1, x2, y2, z2);
		}
	}
}
