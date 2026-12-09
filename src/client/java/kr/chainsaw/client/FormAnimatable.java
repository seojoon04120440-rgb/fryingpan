package kr.chainsaw.client;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 변신한 플레이어의 관절 모델 애니메이션 (팔꿈치·무릎이 있는 GeckoLib 모델).
 * 하나의 객체가 모든 플레이어를 맡고, 플레이어마다 엔티티 번호로 따로 움직인다.
 */
public final class FormAnimatable implements GeoReplacedEntity {
	public static final FormAnimatable INSTANCE = new FormAnimatable();

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation SNEAK = RawAnimation.begin().thenLoop("sneak");
	private static final RawAnimation FALL = RawAnimation.begin().thenLoop("fall");
	private static final RawAnimation GRIND = RawAnimation.begin().thenLoop("grind");
	private static final RawAnimation CHAIN_IDLE = RawAnimation.begin().thenLoop("chain_idle");
	private static final RawAnimation CHAIN_FAST = RawAnimation.begin().thenLoop("chain_fast");
	private static final RawAnimation TONGUE_IN = RawAnimation.begin().thenLoop("tongue_in");
	private static final RawAnimation TONGUE_OUT = RawAnimation.begin().thenLoop("tongue_out");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	private FormAnimatable() {
	}

	@Override
	public EntityType<?> getReplacingEntityType() {
		return EntityType.PLAYER;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "move", 4, state -> {
			Entity entity = state.getData(DataTickets.ENTITY);
			if (entity instanceof PlayerEntity player) {
				if (!player.isOnGround() && !player.getAbilities().flying && player.getVelocity().y < -0.35) {
					return state.setAndContinue(FALL);
				}
				if (player.isInSneakingPose()) {
					return state.setAndContinue(SNEAK);
				}
				if (state.isMoving()) {
					return state.setAndContinue(player.isSprinting() ? RUN : WALK);
				}
			}
			return state.setAndContinue(IDLE);
		}));
		// 갈기: 우클릭을 꾹 누르는 동안 양팔 톱을 앞에 모아 짓누른다
		controllers.add(new AnimationController<>(this, "grind", 3, state -> {
			Entity entity = state.getData(DataTickets.ENTITY);
			return entity != null && FormClient.isGrinding(entity) ? state.setAndContinue(GRIND) : PlayState.STOP;
		}));
		// 체인: 늘 돌고, 싸우는 중·갈기·폭주 때는 빨리 돈다
		controllers.add(new AnimationController<>(this, "chain", 0, state -> {
			Entity entity = state.getData(DataTickets.ENTITY);
			return state.setAndContinue(entity != null && FormClient.chainFast(entity) ? CHAIN_FAST : CHAIN_IDLE);
		}));
		// 혀: 싸우는 동안 나와서 흔들리고, 3초 지나면 들어간다 (전환 6틱 동안 스르륵)
		controllers.add(new AnimationController<>(this, "tongue", 6, state -> {
			Entity entity = state.getData(DataTickets.ENTITY);
			return state.setAndContinue(entity != null && FormClient.tongueOut(entity) ? TONGUE_OUT : TONGUE_IN);
		}));
		controllers.add(new AnimationController<>(this, "action", 1, state -> PlayState.STOP)
				.triggerableAnim("attack_right", RawAnimation.begin().thenPlay("attack_right"))
				.triggerableAnim("attack_left", RawAnimation.begin().thenPlay("attack_left"))
				.triggerableAnim("spin", RawAnimation.begin().thenPlay("spin"))
				.triggerableAnim("transform", RawAnimation.begin().thenPlay("transform"))
				.triggerableAnim("roar", RawAnimation.begin().thenPlay("roar"))
				.triggerableAnim("dash", RawAnimation.begin().thenPlay("dash"))
				.triggerableAnim("chain_throw", RawAnimation.begin().thenPlay("chain_throw"))
				.triggerableAnim("rampage", RawAnimation.begin().thenPlay("rampage")));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
