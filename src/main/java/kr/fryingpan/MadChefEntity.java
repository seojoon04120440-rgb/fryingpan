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
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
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

/**
 * 보스 "미치광이 셰프". 내려찍기, 칼 던지기, 끓는 기름, 덮치기를 쓰고 체력 60%, 30% 에서 단계가 오른다.
 * 연타 무기에 순식간에 녹거나 띄우기·둔화에 묶이지 않도록 한 번에 받는 피해와 밀려나는 속도를 제한한다.
 */
public class MadChefEntity extends HostileEntity {
	public enum Attack {
		SLAM, KNIVES, OIL, LEAP
	}

	private static final double HEALTH = 1000.0;
	private static final double ARMOR = 14.0;
	private static final double TOUGHNESS = 6.0;
	/** 손에 든 중식도의 공격력(+9)이 더해져 근접 공격은 16 */
	private static final double MELEE = 7.0;
	private static final double FOLLOW = 48.0;
	/** 단계별 이동 속도와 공격 간격 */
	private static final double[] SPEED = {0.30, 0.35, 0.39};
	private static final int[] COOLDOWN = {60, 40, 28};
	/** 다음 단계로 넘어가는 체력 비율 */
	private static final float[] GATE = {0.6F, 0.3F};
	private static final int SHIELD_TICKS = 60;
	/** 한꺼번에 받을 수 있는 피해, 틱마다 회복되는 양, 넘친 피해가 들어가는 비율 */
	private static final float BUDGET = 30.0F;
	private static final float REFILL = 1.1F;
	private static final float EXCESS = 0.1F;
	/** 주변에 플레이어가 한 명 늘 때마다 받을 수 있는 피해가 늘어나는 비율 */
	private static final float PER_PLAYER = 0.35F;
	private static final double MAX_PUSH = 0.3;
	private static final double MAX_LIFT = 0.45;
	private static final int WINDUP = 20;
	private static final double SLAM_RADIUS = 5.0;
	private static final double LEAP_RADIUS = 3.5;
	private static final double OIL_RADIUS = 2.5;
	private static final float SLAM_DAMAGE = 22.0F;
	private static final float KNIFE_DAMAGE = 16.0F;
	private static final float OIL_DAMAGE = 6.0F;
	private static final float LEAP_DAMAGE = 18.0F;
	private static final double RANGE = 40.0;
	private static final int OIL_TICKS = 80;
	private static final double BAR_RANGE = 40.0;

	private final ServerBossBar bar =
			new ServerBossBar(this.getDisplayName(), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
	private final List<Vec3d> marks = new ArrayList<>();
	private final List<Vec3d> puddles = new ArrayList<>();
	private BlockPos home;
	private Attack casting;
	private int castTicks;
	private int cooldown = 40;
	private int puddleTicks;
	private int phase = 1;
	private int shieldTicks;
	private float budget = BUDGET;
	private int budgetAge;

	public MadChefEntity(EntityType<? extends MadChefEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 120;
	}

	static DefaultAttributeContainer.Builder attributes() {
		return HostileEntity.createHostileAttributes()
				.add(EntityAttributes.MAX_HEALTH, HEALTH)
				.add(EntityAttributes.ARMOR, ARMOR)
				.add(EntityAttributes.ARMOR_TOUGHNESS, TOUGHNESS)
				.add(EntityAttributes.ATTACK_DAMAGE, MELEE)
				.add(EntityAttributes.MOVEMENT_SPEED, SPEED[0])
				.add(EntityAttributes.FOLLOW_RANGE, FOLLOW)
				.add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0)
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
		nbt.putInt("Phase", this.phase);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		if (nbt.contains("KitchenHome")) {
			this.home = BlockPos.fromLong(nbt.getLong("KitchenHome"));
		}
		this.phase = nbt.contains("Phase") ? Math.max(1, Math.min(3, nbt.getInt("Phase")))
				: nbt.getBoolean("Enraged") ? 2 : 1;
		upgrade();
		this.bar.setName(this.getDisplayName());
	}

	/** 예전 버전에서 저장된 보스도 지금 능력치로 맞춘다. 남은 체력은 비율을 유지한다. */
	private void upgrade() {
		float ratio = this.getHealth() / this.getMaxHealth();
		boolean old = this.getMaxHealth() < HEALTH;
		base(EntityAttributes.MAX_HEALTH, HEALTH);
		base(EntityAttributes.ARMOR, ARMOR);
		base(EntityAttributes.ARMOR_TOUGHNESS, TOUGHNESS);
		base(EntityAttributes.ATTACK_DAMAGE, MELEE);
		base(EntityAttributes.MOVEMENT_SPEED, SPEED[this.phase - 1]);
		base(EntityAttributes.FOLLOW_RANGE, FOLLOW);
		base(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0);
		if (old) {
			this.setHealth(this.getMaxHealth() * ratio);
		}
	}

	private void base(RegistryEntry<EntityAttribute> attribute, double value) {
		var instance = this.getAttributeInstance(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	/** 단계가 바뀌는 동안에는 피해를 받지 않는다. (/kill 같은 명령은 통한다) */
	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		if (this.shieldTicks > 0 && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		return super.damage(world, source, amount);
	}

	/** 방어구까지 적용한 뒤의 피해를 제한한다. */
	@Override
	protected float modifyAppliedDamage(DamageSource source, float amount) {
		float reduced = super.modifyAppliedDamage(source, amount);
		if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| !(this.getWorld() instanceof ServerWorld world)) {
			return reduced;
		}
		float crowd = 1.0F + PER_PLAYER * Math.max(0, victims(world).size() - 1);
		this.budget = Math.min(BUDGET * crowd, this.budget + (this.age - this.budgetAge) * REFILL * crowd);
		this.budgetAge = this.age;
		float full = Math.min(reduced, this.budget);
		this.budget -= full;
		float limited = full + (reduced - full) * EXCESS;
		if (this.phase < 3) {
			// 아무리 센 공격도 다음 단계를 건너뛰지는 못한다.
			float gate = this.getMaxHealth() * GATE[this.phase - 1];
			limited = Math.min(limited, Math.max(0.0F, this.getHealth() - gate));
		}
		return limited;
	}

	/** 마비·둔화·띄우기 효과에 묶이지 않는다. */
	@Override
	public boolean canHaveStatusEffect(StatusEffectInstance effect) {
		return !effect.getEffectType().equals(StatusEffects.SLOWNESS) && !effect.getEffectType().equals(StatusEffects.MINING_FATIGUE)
				&& !effect.getEffectType().equals(StatusEffects.WEAKNESS) && !effect.getEffectType().equals(StatusEffects.LEVITATION)
				&& !effect.getEffectType().equals(StatusEffects.BLINDNESS) && super.canHaveStatusEffect(effect);
	}

	/** 무기가 직접 넣는 속도(띄우기, 던지기, 끌어당기기)는 조금만 받는다. */
	private void resistPush() {
		Vec3d velocity = this.getVelocity();
		double flat = Math.hypot(velocity.x, velocity.z);
		if (flat > MAX_PUSH || velocity.y > MAX_LIFT) {
			double scale = flat > MAX_PUSH ? MAX_PUSH / flat : 1.0;
			this.setVelocity(velocity.x * scale, Math.min(velocity.y, MAX_LIFT), velocity.z * scale);
		}
	}

	@Override
	public void setCustomName(Text name) {
		super.setCustomName(name);
		this.bar.setName(this.getDisplayName());
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		resistPush();
		if (this.shieldTicks > 0) {
			this.shieldTicks--;
			if (this.shieldTicks % 4 == 0) {
				ring(world, this.getPos().add(0.0, 1.2, 0.0), 1.4, ParticleTypes.END_ROD, 12);
			}
		}
		this.bar.setColor(this.shieldTicks > 0 ? BossBar.Color.WHITE : BossBar.Color.RED);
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
		if (this.phase < 3 && this.getHealth() <= this.getMaxHealth() * GATE[this.phase - 1] + 0.01F) {
			advance(world);
		}

		if (this.getTarget() == null) {
			this.casting = null;
			// 상대가 없으면 주방으로 돌아가 천천히 회복한다.
			if (this.age % 20 == 0) {
				if (this.getBlockPos().getSquaredDistance(this.home) > 24 * 24) {
					this.getNavigation().stop();
					this.requestTeleport(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5);
				}
				this.heal(10.0F);
				if (this.phase > 1 && this.getHealth() >= this.getMaxHealth()) {
					this.phase = 1;
					base(EntityAttributes.MOVEMENT_SPEED, SPEED[0]);
				}
			}
			return;
		}
		if (this.casting != null) {
			tickCast(world);
		} else if (--this.cooldown <= 0 && this.squaredDistanceTo(this.getTarget()) < RANGE * RANGE) {
			cast(world, choose(this.squaredDistanceTo(this.getTarget())));
		}
	}

	/** 가까우면 내려찍기를, 멀면 덮치기를 섞어 쓴다. */
	private Attack choose(double squared) {
		Attack[] pool;
		if (squared < SLAM_RADIUS * SLAM_RADIUS) {
			pool = new Attack[] {Attack.SLAM, Attack.SLAM, Attack.KNIVES, Attack.OIL};
		} else if (squared < 100.0) {
			pool = new Attack[] {Attack.KNIVES, Attack.OIL, Attack.LEAP};
		} else {
			pool = new Attack[] {Attack.LEAP, Attack.LEAP, Attack.KNIVES, Attack.OIL};
		}
		return pool[this.random.nextInt(pool.length)];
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
		if (attack == Attack.LEAP && this.getTarget() != null) {
			this.marks.add(this.getTarget().getPos());
		} else {
			victims(world).forEach(player -> this.marks.add(player.getPos()));
		}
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
				ParticleEffect warning = switch (this.casting) {
					case KNIVES -> ParticleTypes.CRIT;
					case LEAP -> ParticleTypes.SOUL_FIRE_FLAME;
					default -> ParticleTypes.LARGE_SMOKE;
				};
				double radius = switch (this.casting) {
					case KNIVES -> 1.2;
					case LEAP -> LEAP_RADIUS;
					default -> OIL_RADIUS;
				};
				this.marks.forEach(mark -> ring(world, mark, radius, warning, 14));
			}
		}
		if (this.castTicks < WINDUP) {
			return;
		}
		this.swingHand(Hand.MAIN_HAND, true);
		switch (this.casting) {
			case SLAM -> slam(world);
			case KNIVES -> knives(world);
			case LEAP -> leap(world);
			case OIL -> {
				this.puddles.clear();
				this.puddles.addAll(this.marks);
				this.puddleTicks = OIL_TICKS;
				sound(world, SoundEvents.ITEM_BUCKET_EMPTY_LAVA, 0.8F);
			}
		}
		this.casting = null;
		this.cooldown = COOLDOWN[this.phase - 1];
	}

	private void slam(ServerWorld world) {
		world.spawnParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(),
				6, 2.0, 0.2, 2.0, 0.0);
		sound(world, SoundEvents.BLOCK_ANVIL_LAND, 0.6F);
		for (ServerPlayerEntity player : victims(world)) {
			double dx = player.getX() - this.getX();
			double dz = player.getZ() - this.getZ();
			if (dx * dx + dz * dz <= SLAM_RADIUS * SLAM_RADIUS && Math.abs(player.getY() - this.getY()) < 3.0
					&& player.damage(world, world.getDamageSources().mobAttack(this), SLAM_DAMAGE)) {
				player.addVelocity(0.0, 0.7, 0.0);
				player.velocityModified = true;
			}
		}
	}

	/** 표시한 자리로 뛰어들어 주변을 때린다. 몸이 들어갈 자리가 없으면 충격만 보낸다. */
	private void leap(ServerWorld world) {
		if (this.marks.isEmpty()) {
			return;
		}
		Vec3d mark = this.marks.get(0);
		for (double lift = 0.0; lift <= 1.0; lift += 0.5) {
			Vec3d spot = mark.add(0.0, lift, 0.0);
			if (world.isSpaceEmpty(this, this.getBoundingBox().offset(spot.subtract(this.getPos())))) {
				this.getNavigation().stop();
				this.requestTeleport(spot.x, spot.y, spot.z);
				this.setVelocity(Vec3d.ZERO);
				break;
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.5, mark.z, 4, 1.5, 0.2, 1.5, 0.0);
		sound(world, SoundEvents.BLOCK_ANVIL_LAND, 0.9F);
		for (ServerPlayerEntity player : victims(world)) {
			double dx = player.getX() - mark.x;
			double dz = player.getZ() - mark.z;
			if (dx * dx + dz * dz <= LEAP_RADIUS * LEAP_RADIUS && Math.abs(player.getY() - mark.y) < 3.0
					&& player.damage(world, world.getDamageSources().mobAttack(this), LEAP_DAMAGE)) {
				player.addVelocity(0.0, 0.5, 0.0);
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
				player.damage(world, world.getDamageSources().mobAttack(this), KNIFE_DAMAGE);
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
			ring(world, puddle, OIL_RADIUS, ParticleTypes.FLAME, 14);
		}
		for (ServerPlayerEntity player : victims(world)) {
			if (this.puddles.stream()
					.anyMatch(puddle -> puddle.squaredDistanceTo(player.getPos()) < OIL_RADIUS * OIL_RADIUS)
					&& player.damage(world, world.getDamageSources().mobAttack(this), OIL_DAMAGE)) {
				player.setOnFireFor(3);
			}
		}
	}

	private void advance(ServerWorld world) {
		this.phase++;
		this.shieldTicks = SHIELD_TICKS;
		this.casting = null;
		this.cooldown = SHIELD_TICKS / 2;
		say("phase" + this.phase);
		sound(world, SoundEvents.ENTITY_RAVAGER_ROAR, this.phase == 2 ? 1.0F : 0.8F);
		base(EntityAttributes.MOVEMENT_SPEED, SPEED[this.phase - 1]);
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
			var health = apprentice.getAttributeInstance(EntityAttributes.MAX_HEALTH);
			if (health != null) {
				health.setBaseValue(40.0);
				apprentice.setHealth(40.0F);
			}
			apprentice.setTarget(this.getTarget());
			world.spawnEntity(apprentice);
		}
	}

	public boolean isEnraged() {
		return this.phase >= 2;
	}

	public int phase() {
		return this.phase;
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
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_VINDICATOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VINDICATOR_DEATH;
	}
}
