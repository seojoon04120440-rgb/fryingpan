package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 보스 "미치광이 셰프". 내려찍기, 칼 던지기, 끓는 기름을 번갈아 쓰고 체력이 절반이 되면 광폭해진다. */
public class MadChefEntity extends HostileEntity {
	public enum Attack {
		SLAM, KNIVES, OIL
	}

	private static final int WINDUP = 24;
	private static final int COOLDOWN = 90;
	private static final int ENRAGED_COOLDOWN = 55;
	private static final double SLAM_RADIUS = 5.0;
	private static final double RANGE = 24.0;
	private static final int OIL_TICKS = 80;
	private static final double BAR_RANGE = 32.0;

	private final ServerBossBar bar =
			new ServerBossBar(this.getDisplayName(), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
	private final List<Vec3d> marks = new ArrayList<>();
	private final List<Vec3d> puddles = new ArrayList<>();
	private BlockPos home;
	private Attack casting;
	private int castTicks;
	private int cooldown = 60;
	private int puddleTicks;
	private boolean enraged;

	public MadChefEntity(EntityType<? extends MadChefEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 120;
	}

	static DefaultAttributeContainer.Builder attributes() {
		return HostileEntity.createHostileAttributes()
				.add(EntityAttributes.MAX_HEALTH, 400.0)
				.add(EntityAttributes.ARMOR, 8.0)
				// 손에 든 중식도의 공격력(+9)이 더해져 근접 공격은 12
				.add(EntityAttributes.ATTACK_DAMAGE, 3.0)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.28)
				.add(EntityAttributes.FOLLOW_RANGE, 32.0)
				.add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(EntityAttributes.SAFE_FALL_DISTANCE, 24.0)
				.add(EntityAttributes.STEP_HEIGHT, 1.0)
				.add(EntityAttributes.SCALE, 1.35);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(0, new SwimGoal(this));
		this.goalSelector.add(2, new MeleeAttackGoal(this, 1.0, false));
		this.goalSelector.add(5, new WanderAroundFarGoal(this, 0.7));
		this.goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 12.0F));
		this.targetSelector.add(1, new RevengeGoal(this));
		this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	/** 구조물에 놓인 보스는 한 번 사라지면 다시 생기지 않으므로 평화로움에서도 남긴다. */
	@Override
	protected boolean isDisallowedInPeaceful() {
		return false;
	}

	@Override
	public void onStoppedTrackingBy(ServerPlayerEntity player) {
		super.onStoppedTrackingBy(player);
		this.bar.removePlayer(player);
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (this.home != null) {
			nbt.putLong("KitchenHome", this.home.asLong());
		}
		nbt.putBoolean("Enraged", this.enraged);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		if (nbt.contains("KitchenHome")) {
			this.home = BlockPos.fromLong(nbt.getLong("KitchenHome"));
		}
		this.enraged = nbt.getBoolean("Enraged");
		this.bar.setName(this.getDisplayName());
	}

	@Override
	public void setCustomName(Text name) {
		super.setCustomName(name);
		this.bar.setName(this.getDisplayName());
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		this.bar.setPercent(this.getHealth() / this.getMaxHealth());
		if (this.age % 10 == 1) {
			// 멀리서부터 보이지 않게, 가까이 온 사람에게만 보스바를 띄운다.
			for (ServerPlayerEntity player : world.getPlayers()) {
				if (player.squaredDistanceTo(this) < BAR_RANGE * BAR_RANGE) {
					this.bar.addPlayer(player);
				} else {
					this.bar.removePlayer(player);
				}
			}
		}
		if (this.home == null) {
			this.home = this.getBlockPos();
		}
		if (this.getMainHandStack().isEmpty()) {
			hold(EquipmentSlot.MAINHAND, new ItemStack(FryingPanMod.CHINESE_CLEAVER));
			hold(EquipmentSlot.OFFHAND, new ItemStack(FryingPanMod.FRYING_PAN));
		}
		this.extinguish();
		tickPuddles(world);

		if (this.getTarget() == null) {
			this.casting = null;
			// 상대가 없으면 주방으로 돌아가 천천히 회복한다.
			if (this.age % 20 == 0) {
				if (this.getBlockPos().getSquaredDistance(this.home) > 24 * 24) {
					this.getNavigation().stop();
					this.requestTeleport(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5);
				}
				this.heal(5.0F);
			}
			return;
		}
		if (!this.enraged && this.getHealth() <= this.getMaxHealth() / 2.0F) {
			enrage(world);
		}
		if (this.casting != null) {
			tickCast(world);
		} else if (--this.cooldown <= 0 && this.squaredDistanceTo(this.getTarget()) < RANGE * RANGE) {
			Attack[] attacks = Attack.values();
			boolean close = this.squaredDistanceTo(this.getTarget()) < SLAM_RADIUS * SLAM_RADIUS;
			cast(world, close ? attacks[this.random.nextInt(attacks.length)]
					: attacks[1 + this.random.nextInt(attacks.length - 1)]);
		}
	}

	private void hold(EquipmentSlot slot, ItemStack stack) {
		this.equipStack(slot, stack);
		this.setEquipmentDropChance(slot, 0.0F);
	}

	private List<ServerPlayerEntity> victims(ServerWorld world) {
		return world.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative()
				&& player.squaredDistanceTo(this) < RANGE * RANGE);
	}

	/** 공격 예고를 시작한다. WINDUP 틱 뒤에 맞는다. */
	public void cast(ServerWorld world, Attack attack) {
		this.casting = attack;
		this.castTicks = 0;
		this.marks.clear();
		victims(world).forEach(player -> this.marks.add(player.getPos()));
		if (this.getTarget() != null && this.marks.isEmpty()) {
			this.marks.add(this.getTarget().getPos());
		}
		say(attack.name().toLowerCase(java.util.Locale.ROOT));
		sound(world, SoundEvents.ENTITY_VINDICATOR_CELEBRATE, 0.7F);
	}

	private void tickCast(ServerWorld world) {
		this.castTicks++;
		if (this.casting == Attack.SLAM) {
			this.getNavigation().stop();
		}
		if (this.castTicks % 4 == 0) {
			if (this.casting == Attack.SLAM) {
				ring(world, this.getPos(), SLAM_RADIUS, ParticleTypes.FLAME, 24);
			} else {
				ParticleEffect warning = this.casting == Attack.KNIVES
						? ParticleTypes.CRIT : ParticleTypes.LARGE_SMOKE;
				this.marks.forEach(mark -> ring(world, mark, this.casting == Attack.KNIVES ? 1.2 : 2.0, warning, 10));
			}
		}
		if (this.castTicks < WINDUP) {
			return;
		}
		this.swingHand(Hand.MAIN_HAND, true);
		switch (this.casting) {
			case SLAM -> slam(world);
			case KNIVES -> knives(world);
			case OIL -> {
				this.puddles.clear();
				this.puddles.addAll(this.marks);
				this.puddleTicks = OIL_TICKS;
				sound(world, SoundEvents.ITEM_BUCKET_EMPTY_LAVA, 0.8F);
			}
		}
		this.casting = null;
		this.cooldown = this.enraged ? ENRAGED_COOLDOWN : COOLDOWN;
	}

	private void slam(ServerWorld world) {
		world.spawnParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(),
				6, 2.0, 0.2, 2.0, 0.0);
		sound(world, SoundEvents.BLOCK_ANVIL_LAND, 0.6F);
		for (ServerPlayerEntity player : victims(world)) {
			double dx = player.getX() - this.getX();
			double dz = player.getZ() - this.getZ();
			if (dx * dx + dz * dz <= SLAM_RADIUS * SLAM_RADIUS && Math.abs(player.getY() - this.getY()) < 3.0
					&& player.damage(world, world.getDamageSources().mobAttack(this), 14.0F)) {
				player.addVelocity(0.0, 0.7, 0.0);
				player.velocityModified = true;
			}
		}
	}

	private void knives(ServerWorld world) {
		Vec3d from = this.getEyePos();
		for (Vec3d mark : this.marks) {
			Vec3d to = mark.add(0.0, 0.8, 0.0);
			for (int i = 1; i <= 12; i++) {
				Vec3d at = from.lerp(to, i / 12.0);
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		sound(world, SoundEvents.ITEM_TRIDENT_THROW.value(), 1.2F);
		for (ServerPlayerEntity player : victims(world)) {
			if (this.marks.stream().anyMatch(mark -> mark.squaredDistanceTo(player.getPos()) < 1.8 * 1.8)) {
				player.damage(world, world.getDamageSources().mobAttack(this), 10.0F);
			}
		}
	}

	private void tickPuddles(ServerWorld world) {
		if (this.puddleTicks <= 0) {
			return;
		}
		if (this.puddleTicks-- % 10 != 0) {
			return;
		}
		for (Vec3d puddle : this.puddles) {
			world.spawnParticles(ParticleTypes.LAVA, puddle.x, puddle.y + 0.1, puddle.z, 6, 1.0, 0.0, 1.0, 0.0);
			ring(world, puddle, 2.0, ParticleTypes.FLAME, 12);
		}
		for (ServerPlayerEntity player : victims(world)) {
			if (this.puddles.stream().anyMatch(puddle -> puddle.squaredDistanceTo(player.getPos()) < 4.0)
					&& player.damage(world, world.getDamageSources().mobAttack(this), 4.0F)) {
				player.setOnFireFor(3);
			}
		}
	}

	private void enrage(ServerWorld world) {
		this.enraged = true;
		say("phase2");
		sound(world, SoundEvents.ENTITY_RAVAGER_ROAR, 1.0F);
		var speed = this.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.setBaseValue(0.35);
		}
		for (int i = 0; i < 3; i++) {
			ZombieEntity apprentice = EntityType.ZOMBIE.create(world, SpawnReason.MOB_SUMMONED);
			if (apprentice == null) {
				continue;
			}
			double angle = Math.PI * 2 * i / 3;
			double x = this.getX() + Math.cos(angle) * 1.5;
			double z = this.getZ() + Math.sin(angle) * 1.5;
			apprentice.refreshPositionAndAngles(x, this.getY(), z, this.getYaw(), 0.0F);
			apprentice.equipStack(EquipmentSlot.HEAD, new ItemStack(KitchenMaterials.CHEF_HAT));
			apprentice.setEquipmentDropChance(EquipmentSlot.HEAD, 0.0F);
			apprentice.setCustomName(Text.translatable("entity.fryingpan.mad_chef.apprentice"));
			apprentice.setTarget(this.getTarget());
			world.spawnEntity(apprentice);
		}
	}

	public boolean isEnraged() {
		return this.enraged;
	}

	private void say(String key) {
		Text line = Text.translatable("message.fryingpan.boss." + key).formatted(Formatting.RED);
		this.bar.getPlayers().forEach(player -> player.sendMessage(line, true));
	}

	private void sound(ServerWorld world, SoundEvent sound, float pitch) {
		world.playSound(null, this.getX(), this.getY(), this.getZ(), sound, this.getSoundCategory(), 1.5F, pitch);
	}

	private static void ring(ServerWorld world, Vec3d center, double radius, ParticleEffect particle, int points) {
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2 * i / points;
			world.spawnParticles(particle, center.x + Math.cos(angle) * radius, center.y + 0.15,
					center.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_WITCH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
		return SoundEvents.ENTITY_VINDICATOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VINDICATOR_DEATH;
	}
}
