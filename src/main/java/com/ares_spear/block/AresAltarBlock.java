package com.ares_spear.block;

import com.ares_spear.ModBlocks;
import com.ares_spear.ritual.SuccessionRitual;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Ancient altar of Ares. Drawn entirely by {@code AltarRenderer} (smooth mesh, rising animation,
 * the planted spear with its banner). Unbreakable while the spear is still in it.
 */
public class AresAltarBlock extends BlockWithEntity {
    private static final VoxelShape SHAPE = VoxelShapes.union(
            createCuboidShape(0.5, 0, 0.5, 15.5, 3, 15.5),
            createCuboidShape(2.5, 3, 2.5, 13.5, 10.5, 13.5),
            createCuboidShape(1.2, 10.5, 1.2, 14.8, 13.4, 14.8));

    public AresAltarBlock(Settings settings) {
        super(settings);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new AresAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return checkType(type, ModBlocks.ARES_ALTAR_ENTITY,
                world.isClient ? AresAltarBlockEntity::clientTick : AresAltarBlockEntity::serverTick);
    }

    @Override
    public float calcBlockBreakingDelta(BlockState state, PlayerEntity player, BlockView world, BlockPos pos) {
        if (world.getBlockEntity(pos) instanceof AresAltarBlockEntity be && be.hasSpear()) return 0f;
        return super.calcBlockBreakingDelta(state, player, world, pos);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!(world.getBlockEntity(pos) instanceof AresAltarBlockEntity be) || !be.hasSpear()) return ActionResult.PASS;
        if (be.age < AresAltarBlockEntity.RISE_TICKS) return ActionResult.CONSUME;
        if (world.isClient) return ActionResult.SUCCESS;
        if (be.heir() != null && !be.heir().equals(player.getUuid())) {
            player.sendMessage(Text.translatable("message.ares_spear.not_heir", be.heirName()).formatted(Formatting.DARK_RED), true);
            return ActionResult.CONSUME;
        }
        if (player instanceof ServerPlayerEntity sp) {
            SuccessionRitual.claim(sp, pos, be);
        }
        return ActionResult.CONSUME;
    }
}
