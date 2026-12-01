package kr.fryingpan;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

/** 습격하는 식재료 몬스터. 종류마다 특기가 하나씩 있다. */
public class FoodMonsterEntity extends HostileEntity {
	private static final int SLAM_COOLDOWN = 120;
	private static final int SLAM_WINDUP = 16;
	private static final double SLAM_RADIUS = 4.5;
	private static final float SLAM_DAMAGE = 9.0F;

	private boolean raider;
	private boolean reinforced;
	private int slamWait = 60;
	private int slamTicks;

	public FoodMonsterEntity(EntityType<? extends FoodMonsterEntity> type, World world) {
		super(type, world);
		this.experiencePoints = kind() == FoodMonsters.Kind.PUMPKIN ? 60 : 6;
	}

	public FoodMonsters.Kind kind() {
		return FoodMonsters.kind(this.getType());
	}

	/** 습격으로 나온 몬스터. 습격이 사라지면 함께 사라진다. */
	void joinRaid() {
		this.raider = true;
		this.setPersistent();
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(2, new MeleeAttackGoal(this, 1.0, true));
		this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
		this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.targetSelector.add(1, new RevengeGoal(this));
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	public boolean tryAttack(ServerWorld world, Entity target) {
		boolean hit = super.tryAttack(world, target);
		if (hit && target instanceof LivingEntity living) {
			switch (kind()) {
				case CHILI -> living.setOnFireFor(3.0F);
				case ONION -> living.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40), this);
				case BROCCOLI -> {
					living.takeKnockback(1.2, this.getX() - living.getX(), this.getZ() - living.getZ());
					living.velocityModified = true;
				}
				default -> {
				}
			}
		}
		return hit;
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		if (this.raider && !Raids.owns(this)) {
			this.discard(); // 서버를 다시 켠 뒤에 남은 몬스터
			return;
		}
		if (kind() != FoodMonsters.Kind.PUMPKIN) {
			return;
		}
		if (!this.reinforced && this.getHealth() <= this.getMaxHealth() * 0.5F) {
			this.reinforced = true;
			Raids.reinforce(this, FoodMonsters.Kind.TOMATO, 2);
			play(world, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 0.8F);
		}
		if (this.slamTicks > 0) {
			if (--this.slamTicks == 0) {
				slam(world);
			}
		} else if (--this.slamWait <= 0) {
			LivingEntity target = this.getTarget();
			if (target != null && this.squaredDistanceTo(target) <= 36.0 && this.isOnGround()) {
				this.slamWait = SLAM_COOLDOWN;
				this.slamTicks = SLAM_WINDUP;
				this.addVelocity(0.0, 0.7, 0.0);
				this.velocityModified = true;
				play(world, SoundEvents.ENTITY_RAVAGER_ROAR, 0.7F);
			}
		}
	}

	/** 대왕 호박의 내려찍기. 블록은 부수지 않는다. */
	private void slam(ServerWorld world) {
		world.spawnParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.3, this.getZ(), 10,
				SLAM_RADIUS * 0.5, 0.2, SLAM_RADIUS * 0.5, 0.0);
		play(world, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.7F);
		for (PlayerEntity player : world.getEntitiesByClass(PlayerEntity.class,
				this.getBoundingBox().expand(SLAM_RADIUS, 2.0, SLAM_RADIUS), PlayerEntity::isAlive)) {
			if (this.squaredDistanceTo(player) <= SLAM_RADIUS * SLAM_RADIUS
					&& player.damage(world, world.getDamageSources().mobAttack(this), SLAM_DAMAGE)) {
				player.addVelocity(0.0, 0.6, 0.0);
				player.velocityModified = true;
			}
		}
	}

	@Override
	public void onDeath(DamageSource source) {
		boolean first = !this.isRemoved() && !this.dead;
		super.onDeath(source);
		if (!first || !(this.getWorld() instanceof ServerWorld world)) {
			return;
		}
		FoodMonsters.Kind kind = kind();
		ItemStack drop = kind.drop();
		world.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, drop), this.getX(), this.getBodyY(0.5),
				this.getZ(), 24, 0.3, 0.3, 0.3, 0.15);
		if (kind == FoodMonsters.Kind.PUMPKIN) {
			spill(world, new ItemStack(drop.getItem(), 4));
			spill(world, new ItemStack(KitchenRewards.COIN, 4));
		} else if (this.random.nextFloat() < 0.6F) {
			spill(world, drop);
		}
		if (kind == FoodMonsters.Kind.TOMATO || kind == FoodMonsters.Kind.ONION) {
			// 토마토는 으깨지며 끈적이고, 양파는 매운 눈물을 남긴다.
			for (PlayerEntity player : world.getEntitiesByClass(PlayerEntity.class,
					this.getBoundingBox().expand(2.5), PlayerEntity::isAlive)) {
				player.addStatusEffect(new StatusEffectInstance(kind == FoodMonsters.Kind.TOMATO
						? StatusEffects.SLOWNESS : StatusEffects.WEAKNESS, 60));
			}
		}
	}

	private void spill(ServerWorld world, ItemStack stack) {
		world.spawnEntity(new ItemEntity(world, this.getX(), this.getY() + 0.5, this.getZ(), stack));
	}

	private void play(ServerWorld world, SoundEvent sound, float pitch) {
		world.playSound(null, this.getX(), this.getY(), this.getZ(), sound, this.getSoundCategory(), 1.2F, pitch);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_SLIME_SQUISH_SMALL;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_SLIME_HURT_SMALL;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SLIME_DEATH;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putBoolean("Raider", this.raider);
		nbt.putBoolean("Reinforced", this.reinforced);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.raider = nbt.getBoolean("Raider");
		this.reinforced = nbt.getBoolean("Reinforced");
	}
}
