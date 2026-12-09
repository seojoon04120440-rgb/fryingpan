package kr.chainsaw;

import org.jetbrains.annotations.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SitGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 포치타: 머리에 톱날이 달린 작은 개. 다친 채 발견되고, 빵이나 잼 바른 식빵으로 길들인다.
 * 길들이면 주인과 계약(1단계)이 맺어지고, 함께 지낸 날이 쌓인다.
 */
public class PochitaEntity extends TameableEntity implements GeoEntity {
	/** 빵 한 개로 길들 확률. 잼 바른 식빵은 반드시 길든다. */
	public static final float BREAD_CHANCE = 0.34F;

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
	private static final RawAnimation INJURED = RawAnimation.begin().thenLoop("injured");
	private static final RawAnimation BITE = RawAnimation.begin().thenPlay("bite");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** 길들인 사람 (월드에서 찾을 수 없을 때를 위한 기억) */
	@Nullable
	private PlayerEntity tamer;

	public PochitaEntity(EntityType<? extends TameableEntity> type, World world) {
		super(type, world);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return MobEntity.createMobAttributes()
				.add(EntityAttributes.MAX_HEALTH, 24.0)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.32)
				.add(EntityAttributes.ATTACK_DAMAGE, 6.0)
				.add(EntityAttributes.FOLLOW_RANGE, 24.0);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new SwimGoal(this));
		this.goalSelector.add(2, new SitGoal(this));
		this.goalSelector.add(4, new MeleeAttackGoal(this, 1.2, true));
		this.goalSelector.add(5, new FollowOwnerGoal(this, 1.1, 8.0F, 2.0F));
		this.goalSelector.add(7, new WanderAroundFarGoal(this, 0.9));
		this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.goalSelector.add(9, new LookAroundGoal(this));
		this.targetSelector.add(1, new TrackOwnerAttackerGoal(this));
		this.targetSelector.add(2, new AttackWithOwnerGoal(this));
	}

	@Override
	public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
			@Nullable EntityData entityData) {
		EntityData data = super.initialize(world, difficulty, spawnReason, entityData);
		if (spawnReason == SpawnReason.NATURAL || spawnReason == SpawnReason.CHUNK_GENERATION) {
			this.setHealth(this.getMaxHealth() * 0.3F); // 다친 채로 발견된다
		}
		return data;
	}

	/** 다쳐서 엎드려 있는 모습: 아직 주인이 없고 체력이 절반보다 적다. */
	public boolean isInjured() {
		return !this.isTamed() && this.getHealth() < this.getMaxHealth() * 0.5F;
	}

	@Override
	public void tickMovement() {
		super.tickMovement();
		if (!this.getWorld().isClient && this.isInjured()) {
			this.getNavigation().stop(); // 다친 포치타는 움직이지 않는다
		}
	}

	@Override
	public ActionResult interactMob(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		boolean toast = stack.isOf(CsmContent.JAM_TOAST);
		boolean bread = stack.isOf(Items.BREAD);
		if (!this.isTamed() && (toast || bread)) {
			if (this.getWorld().isClient) {
				return ActionResult.SUCCESS;
			}
			stack.decrementUnlessCreative(1, player);
			this.heal(8.0F);
			if (toast || this.random.nextFloat() < BREAD_CHANCE) {
				tameBy(player);
			} else {
				((ServerWorld) this.getWorld()).spawnParticles(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 6, 0.2, 0.2, 0.2, 0.01);
			}
			return ActionResult.SUCCESS;
		}
		if (this.isTamed() && ownedBy(player)) {
			if ((toast || bread) && this.getHealth() < this.getMaxHealth()) {
				if (!this.getWorld().isClient) {
					stack.decrementUnlessCreative(1, player);
					this.heal(toast ? 12.0F : 6.0F);
					bark();
				}
				return ActionResult.SUCCESS;
			}
			if (stack.isEmpty() || !(toast || bread)) {
				if (!this.getWorld().isClient) {
					this.setSitting(!this.isSitting());
					this.jumping = false;
					this.getNavigation().stop();
					this.setTarget(null);
				}
				return ActionResult.SUCCESS;
			}
		}
		return super.interactMob(player, hand);
	}

	/** 이 플레이어가 주인인지 (UUID 로 비교: 월드에서 찾지 못해도 맞게) */
	public boolean ownedBy(PlayerEntity player) {
		return this.isTamed() && player.getUuid().equals(this.getOwnerUuid());
	}

	/** 길들이고 계약 1단계를 맺는다. */
	public void tameBy(PlayerEntity player) {
		this.setOwner(player);
		this.tamer = player;
		this.getNavigation().stop();
		this.setTarget(null);
		this.setSitting(false);
		this.setHealth(this.getMaxHealth());
		this.getWorld().sendEntityStatus(this, (byte) 7); // 하트 파티클
		bark();
		if (this.getWorld() instanceof ServerWorld world) {
			Contract contract = Contract.of(player);
			if (contract.stage() == Contract.NONE) {
				Contract.set(player, new Contract(Contract.BOUND, Contract.now(world), contract.blood()));
				player.sendMessage(Text.translatable("message.chainsawman.tamed").formatted(Formatting.GOLD), false);
			}
		}
	}

	public void bark() {
		this.getWorld().playSound(null, getX(), getY(), getZ(), CsmSounds.POCHITA_BARK, SoundCategory.NEUTRAL, 1.0F,
				0.9F + this.random.nextFloat() * 0.25F);
	}

	@Override
	public boolean tryAttack(ServerWorld world, Entity target) {
		triggerAnim("action", "bite");
		world.playSound(null, getX(), getY(), getZ(), CsmSounds.CHAINSAW_HIT, SoundCategory.NEUTRAL, 0.7F, 1.4F);
		return super.tryAttack(world, target);
	}

	@Override
	public boolean canAttackWithOwner(LivingEntity target, LivingEntity owner) {
		return !(target instanceof PlayerEntity) && !(target instanceof TameableEntity tame && tame.isTamed());
	}

	@Override
	public void onDeath(DamageSource source) {
		super.onDeath(source);
		PlayerEntity owner = this.getOwner() instanceof PlayerEntity found ? found
				: this.tamer != null && ownedBy(this.tamer) ? this.tamer : null;
		if (this.getWorld() instanceof ServerWorld && owner != null) {
			Contract contract = Contract.of(owner);
			if (contract.stage() == Contract.BOUND) {
				Contract.set(owner, contract.withStage(Contract.NONE));
				owner.sendMessage(Text.translatable("message.chainsawman.pochita_died").formatted(Formatting.RED), false);
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return this.random.nextInt(4) == 0 ? CsmSounds.POCHITA_BARK : null;
	}

	@Override
	public boolean isBreedingItem(ItemStack stack) {
		return false;
	}

	@Nullable
	@Override
	public PassiveEntity createChild(ServerWorld world, PassiveEntity entity) {
		return null;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "move", 4, state -> {
			if (isInjured()) {
				return state.setAndContinue(INJURED);
			}
			if (this.isInSittingPose()) {
				return state.setAndContinue(SIT);
			}
			return state.setAndContinue(state.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<>(this, "action", 1, state -> PlayState.STOP)
				.triggerableAnim("bite", BITE));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
