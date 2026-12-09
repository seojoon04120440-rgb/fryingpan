package kr.chainsaw;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 쓰레기통 애니메이션: 심장 박동에 맞춰 들썩이고(beat), 마지막에 뚜껑이 터져 날아간다(burst). */
public class TrashCanBlockEntity extends BlockEntity implements GeoBlockEntity {
	private static final RawAnimation SHUT = RawAnimation.begin().thenLoop("shut");
	private static final RawAnimation OPEN = RawAnimation.begin().thenLoop("open");
	private static final RawAnimation BEAT = RawAnimation.begin().thenPlay("beat");
	private static final RawAnimation BURST = RawAnimation.begin().thenPlayAndHold("burst");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public TrashCanBlockEntity(BlockPos pos, BlockState state) {
		super(CsmContent.TRASH_CAN_ENTITY, pos, state);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "lid", 0, state -> state.setAndContinue(
				getCachedState().get(TrashCanBlock.OPEN) ? OPEN : SHUT)));
		controllers.add(new AnimationController<>(this, "shake", 0, state -> PlayState.STOP)
				.triggerableAnim("beat", BEAT).triggerableAnim("burst", BURST));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
