package kr.telekinesis.entity;

import kr.telekinesis.power.BraceletHelper;
import kr.telekinesis.power.PsyFx;
import kr.telekinesis.power.TelekinesisBalance;
import kr.telekinesis.power.TelekinesisManager;
import kr.telekinesis.power.Targeting;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.enchantment.SweepingEnchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.SwordItem;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * 모드 A: 염력으로 띄운 도구.
 * 시전자가 바라보는 블록으로 날아가 직접 휘두르며 부수고, V 를 다시 누르면 돌아온다.
 * 도구 아이템은 이 엔티티 안에만 있으므로 어떤 경우에도 잃어버리지 않게 처리한다
 * (주인 접속 종료 → 인벤토리로, 주인 사망·오래 실종 → 아이템으로 떨굼, /kill → 떨굼).
 */
public class TelekineticToolEntity extends Entity {
	public static final byte STATE_SEEK = 0;
	public static final byte STATE_MINING = 1;
	public static final byte STATE_RETURN = 2;
	public static final byte STATE_HOVER = 3;
	/** 염동 검술: 대상을 베는 중. */
	public static final byte STATE_ATTACK = 4;

	private static final TrackedData<ItemStack> STACK =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
	private static final TrackedData<Byte> STATE =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.BYTE);
	private static final TrackedData<Optional<BlockPos>> TARGET =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.OPTIONAL_BLOCK_POS);
	private static final TrackedData<Byte> LEVEL =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.BYTE);
	private static final TrackedData<Integer> OWNER_ID =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> TARGET_ENTITY =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** 곡괭이 등과 함께 띄운 검: 주인 왼쪽에서 호위. */
	private static final TrackedData<Boolean> ESCORT =
			DataTracker.registerData(TelekineticToolEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	@Nullable
	private UUID ownerUuid;
	@Nullable
	private BlockPos miningPos;
	private float breakProgress;
	private int lastStage = -1;
	private int mineTicks;
	private int orphanTicks;
	private int idleTicks;

	public TelekineticToolEntity(EntityType<?> type, World world) {
		super(type, world);
		this.noClip = true;
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker() {
		this.dataTracker.startTracking(STACK, ItemStack.EMPTY);
		this.dataTracker.startTracking(STATE, STATE_SEEK);
		this.dataTracker.startTracking(TARGET, Optional.empty());
		this.dataTracker.startTracking(LEVEL, (byte) 1);
		this.dataTracker.startTracking(OWNER_ID, -1);
		this.dataTracker.startTracking(TARGET_ENTITY, -1);
		this.dataTracker.startTracking(ESCORT, false);
	}

	public void setup(ServerPlayerEntity owner, ItemStack stack, int tier) {
		this.ownerUuid = owner.getUuid();
		this.dataTracker.set(OWNER_ID, owner.getId());
		this.dataTracker.set(LEVEL, (byte) tier);
		setStack(stack);
	}

	// ---------------------------------------------------------------- 접근자

	public ItemStack getStack() {
		return this.dataTracker.get(STACK);
	}

	private void setStack(ItemStack stack) {
		this.dataTracker.set(STACK, stack);
	}

	public byte getState() {
		return this.dataTracker.get(STATE);
	}

	private void setState(byte s) {
		if (getState() != s) this.dataTracker.set(STATE, s);
	}

	public Optional<BlockPos> getTargetPos() {
		return this.dataTracker.get(TARGET);
	}

	/** 코어 등급 단계 (렌더러 휘두르기 속도용). */
	public int getTier() {
		return this.dataTracker.get(LEVEL);
	}

	public boolean isEscort() {
		return this.dataTracker.get(ESCORT);
	}

	public int getOwnerId() {
		return this.dataTracker.get(OWNER_ID);
	}

	public boolean isMining() {
		byte s = getState();
		return s == STATE_MINING || s == STATE_ATTACK;
	}

	public boolean isSword() {
		return getStack().getItem() instanceof SwordItem;
	}

	public int getTargetEntityId() {
		return this.dataTracker.get(TARGET_ENTITY);
	}

	private void setTargetEntity(@Nullable Entity e) {
		int id = e == null ? -1 : e.getId();
		if (getTargetEntityId() != id) this.dataTracker.set(TARGET_ENTITY, id);
	}

	public void recall() {
		if (getState() == STATE_RETURN) return;
		setState(STATE_RETURN);
		clearBreaking();
		if (getWorld() instanceof ServerWorld w) {
			PsyFx.sound(w, getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 0.9f, 1.3f);
			PsyFx.sparks(w, getPos().add(0, 0.25, 0), 6, 0.1, 0.05);
		}
	}

	// ---------------------------------------------------------------- 틱

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) return;
		serverTick((ServerWorld) getWorld());
	}

	private void serverTick(ServerWorld world) {
		ItemStack stack = getStack();
		if (stack.isEmpty()) {
			discard();
			return;
		}
		ServerPlayerEntity owner = ownerUuid == null ? null : world.getServer().getPlayerManager().getPlayer(ownerUuid);
		if (owner == null) {
			// 주인이 없으면 잠깐 제자리에서 기다렸다가 아이템으로 떨군다
			setVelocity(getVelocity().multiply(0.8));
			setPosition(getPos().add(getVelocity()));
			if (++orphanTicks > 100) dropAsItem();
			return;
		}
		orphanTicks = 0;
		if (owner.getId() != getOwnerId()) this.dataTracker.set(OWNER_ID, owner.getId());

		if (!owner.isAlive()) {
			dropAsItem();
			return;
		}
		if (owner.getWorld() != world || owner.isSpectator()) {
			giveBackTo(owner);
			return;
		}
		TelekinesisManager.bindTool(owner, this);

		TelekinesisBalance.PowerStats st = TelekinesisManager.statsOf(owner);
		if (getTier() != st.tier()) this.dataTracker.set(LEVEL, (byte) st.tier());

		double leash = st.range() + 12;
		if (squaredDistanceTo(owner) > leash * leash || BraceletHelper.equippedCore(owner) == null) {
			recall();
		}

		boolean escort = getState() != STATE_RETURN && TelekinesisManager.isEscort(owner, this);
		if (isEscort() != escort) {
			this.dataTracker.set(ESCORT, escort);
			if (escort) {
				PsyFx.sound(world, getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.5f);
				PsyFx.sparks(world, getPos().add(0, 0.25, 0), 6, 0.15, 0.05);
			}
		}

		if (getState() == STATE_RETURN) {
			setTargetEntity(null);
			tickReturn(owner, st);
			return;
		}
		double reach = TelekinesisManager.toolReach(owner, st);
		if (isSword()) {
			swordTick(world, owner, st, reach);
			return;
		}

		// 시선이 가리키는 블록을 목표로
		BlockHitResult hit = Targeting.blockLook(owner, reach);
		BlockPos target = null;
		Direction face = null;
		if (hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = hit.getBlockPos();
			if (canMine(world, pos, world.getBlockState(pos), owner)) {
				target = pos;
				face = hit.getSide();
			}
		}
		if (!Objects.equals(target, miningPos)) {
			clearBreaking();
			miningPos = target;
			breakProgress = 0;
			mineTicks = 0;
		}
		if (!Objects.equals(getTargetPos().orElse(null), target)) {
			this.dataTracker.set(TARGET, Optional.ofNullable(target));
		}

		Vec3d anchor;
		if (target != null) {
			// 부술 면 바로 바깥, 약간 위에서 내려찍는다
			Vec3d n = Vec3d.of(face.getVector());
			anchor = Vec3d.ofCenter(target).add(n.multiply(1.0)).add(0, face.getAxis().isHorizontal() ? 0.2 : 0, 0);
		} else {
			anchor = hoverAnchor(owner, hit);
		}
		double dist = moveToward(anchor, st, st.flySpeed());

		if (target != null && dist < 0.9) {
			setState(STATE_MINING);
			idleTicks = 0;
			mineTick(world, owner, target, face, st);
		} else {
			setState(target != null ? STATE_SEEK : STATE_HOVER);
			if (target == null) idleTicks++;
		}
	}

	/** 할 일이 없을 때 시선 앞 오른쪽에서 대기. */
	private Vec3d hoverAnchor(ServerPlayerEntity owner, BlockHitResult hit) {
		Vec3d look = owner.getRotationVec(1f);
		double d = hit.getType() == HitResult.Type.MISS ? 3.5
				: Math.min(3.5, hit.getPos().distanceTo(owner.getEyePos()) - 0.8);
		return owner.getEyePos().add(look.multiply(Math.max(1.6, d))).add(rightOf(owner).multiply(0.6)).add(0, -0.25, 0);
	}

	/** 호위 검의 대기 자리: 주인 왼쪽 어깨 살짝 앞 (시선 높이보다 조금 아래). */
	private Vec3d escortAnchor(ServerPlayerEntity owner) {
		float yaw = owner.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		Vec3d forward = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
		double bob = MathHelper.sin(age * 0.12f) * 0.06;
		return owner.getEyePos().add(forward.multiply(0.75)).add(rightOf(owner).multiply(-1.05)).add(0, -0.35 + bob, 0);
	}

	/** 주인 기준 오른쪽 수평 벡터. */
	private static Vec3d rightOf(ServerPlayerEntity owner) {
		float yaw = owner.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		return new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
	}

	// ---------------------------------------------------------------- 염동 검술

	/**
	 * 검을 띄웠을 때: 시선 위의 생물을 쫓아가 벤다. 시선에 아무도 없으면 주인 곁의 적대 몹을
	 * 알아서 막아 준다. 데미지는 검 공격력 + 인챈트(날카로움·강타·살충, 화염, 밀치기) × 코어 배율,
	 * 플레이어 공격으로 처리되어 드롭·경험치가 정상적으로 나온다.
	 */
	private void swordTick(ServerWorld world, ServerPlayerEntity owner, TelekinesisBalance.PowerStats st, double reach) {
		clearBreaking();
		miningPos = null;
		if (getTargetPos().isPresent()) this.dataTracker.set(TARGET, Optional.empty());

		boolean escort = isEscort();
		LivingEntity target;
		if (escort) {
			// 호위 중: 시선은 곡괭이 몫이므로 주인 곁의 적(나를 때린 상대 우선)만 알아서 벤다
			target = Targeting.escortTarget(owner, TelekinesisBalance.SWORD_ESCORT_RADIUS);
		} else {
			target = Targeting.livingLook(owner, reach);
			if (target == null) target = Targeting.guardTarget(owner, TelekinesisBalance.SWORD_GUARD_RADIUS);
			if (target != null && target.squaredDistanceTo(owner) > MathHelper.square(reach + 4)) target = null;
		}
		setTargetEntity(target);

		if (target == null) {
			Vec3d idle = escort ? escortAnchor(owner) : hoverAnchor(owner, Targeting.blockLook(owner, 4.0));
			moveToward(idle, st, st.flySpeed());
			setState(STATE_HOVER);
			mineTicks = 0;
			return;
		}
		Vec3d tc = target.getBoundingBox().getCenter();
		Vec3d away = getPos().add(0, getHeight() / 2, 0).subtract(tc);
		if (away.lengthSquared() < 1.0e-4) away = owner.getPos().subtract(tc);
		away = new Vec3d(away.x, away.y * 0.3, away.z);
		if (away.lengthSquared() < 1.0e-4) away = new Vec3d(1, 0, 0);
		Vec3d anchor = tc.add(away.normalize().multiply(target.getWidth() * 0.5 + 0.85)).add(0, 0.25, 0);
		double dist = moveToward(anchor, st, st.flySpeed() * 1.3);

		if (dist < 1.4) {
			setState(STATE_ATTACK);
			mineTicks++;
			int period = st.attackPeriod();
			if (mineTicks % period == (int) (period * 0.72f)) strike(world, owner, target, st);
		} else {
			setState(STATE_SEEK);
		}
	}

	private void strike(ServerWorld world, ServerPlayerEntity owner, LivingEntity target, TelekinesisBalance.PowerStats st) {
		ItemStack stack = getStack();
		if (!(stack.getItem() instanceof SwordItem sword)) return;
		float dmg = 1.0f + sword.getAttackDamage() + EnchantmentHelper.getAttackDamage(stack, target.getGroup());
		dmg *= st.swordDamage();
		Vec3d tc = target.getBoundingBox().getCenter();
		boolean hurt = target.damage(world.getDamageSources().playerAttack(owner), dmg);
		if (hurt) {
			int kb = EnchantmentHelper.getLevel(Enchantments.KNOCKBACK, stack);
			target.takeKnockback(0.3 + kb * 0.5, getX() - target.getX(), getZ() - target.getZ());
			int fire = EnchantmentHelper.getLevel(Enchantments.FIRE_ASPECT, stack);
			if (fire > 0) target.setOnFireFor(4 * fire);
			sweep(world, owner, target, stack, dmg, kb, fire);
			owner.onAttacking(target);
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tc.x, tc.y, tc.z, 1, 0, 0, 0, 0);
			PsyFx.sparks(world, tc, 8, 0.25, 0.15);
			PsyFx.sound(world, tc, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.25f);
			PsyFx.sound(world, tc, SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 0.6f, 1.1f);
			if (!owner.isCreative() && stack.damage(1, world.getRandom(), owner)) {
				stack.decrement(1);
			}
			afterUse(world, owner, stack);
		} else {
			PsyFx.sound(world, tc, SoundEvents.ENTITY_PLAYER_ATTACK_NODAMAGE, 0.7f, 1.2f);
		}
	}

	/**
	 * 휩쓸기: 인챈트가 없어도 대상 주변 적에게 기본 40% 피해. 휩쓸기 인챈트가 있으면 비율이 더 오른다
	 * (I 70% / II 80% / III 85%). 자기 자신·자기 펫·PvP 꺼진 플레이어는 제외.
	 */
	private void sweep(ServerWorld world, ServerPlayerEntity owner, LivingEntity main, ItemStack stack,
					   float dmg, int kb, int fire) {
		int sweeping = EnchantmentHelper.getLevel(Enchantments.SWEEPING, stack);
		float ratio = sweeping > 0 ? 0.4f + 0.6f * SweepingEnchantment.getMultiplier(sweeping) : 0.4f;
		float sweepDmg = Math.max(1.0f, dmg * ratio);
		Box area = main.getBoundingBox().expand(TelekinesisBalance.SWORD_SWEEP_RADIUS, 0.5, TelekinesisBalance.SWORD_SWEEP_RADIUS);
		int hits = 0;
		for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, area,
				e -> e != main && Targeting.isSwordTarget(owner, e))) {
			if (e.damage(world.getDamageSources().playerAttack(owner), sweepDmg)) {
				e.takeKnockback(0.4 + kb * 0.3, getX() - e.getX(), getZ() - e.getZ());
				if (fire > 0) e.setOnFireFor(2 * fire);
				Vec3d c = e.getBoundingBox().getCenter();
				PsyFx.sparks(world, c, 4, 0.2, 0.1);
				hits++;
			}
		}
		// 휩쓸기 궤적: 대상 둘레로 부채꼴 이펙트
		Vec3d tc = main.getBoundingBox().getCenter();
		Vec3d dir = tc.subtract(getPos());
		double base = Math.atan2(dir.z, dir.x);
		for (int i = -2; i <= 2; i++) {
			double ang = base + i * 0.45;
			double r = 1.1 + main.getWidth() * 0.5;
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tc.x + Math.cos(ang) * r * 0.6, tc.y, tc.z + Math.sin(ang) * r * 0.6,
					1, 0, 0, 0, 0);
		}
		if (hits > 0) PsyFx.sound(world, tc, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.9f);
	}

	/** 내구도가 다 닳았으면 부서지는 처리, 아니면 클라이언트에 반영. */
	private void afterUse(ServerWorld world, ServerPlayerEntity owner, ItemStack stack) {
		if (stack.isEmpty()) {
			world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.9f, 0.9f);
			owner.sendMessage(Text.translatable("message.telekinesis.tool_broke").formatted(Formatting.RED), true);
			TelekinesisManager.unbindTool(owner.getUuid(), this);
			setStack(ItemStack.EMPTY);
			discard();
		} else {
			setStack(stack);
		}
	}

	/** @return 이동 전 목표까지 거리 */
	private double moveToward(Vec3d anchorCenter, TelekinesisBalance.PowerStats st, double maxSpeed) {
		Vec3d targetPos = anchorCenter.subtract(0, getHeight() / 2, 0);
		Vec3d to = targetPos.subtract(getPos());
		double dist = to.length();
		double speed = Math.min(maxSpeed, dist * 0.45 + 0.01);
		Vec3d desired = dist < 1.0e-4 ? Vec3d.ZERO : to.multiply(speed / dist);
		double response = st.response();
		Vec3d v = getVelocity().multiply(1 - response).add(desired.multiply(response));
		setVelocity(v);
		setPosition(getX() + v.x, getY() + v.y, getZ() + v.z);
		return dist;
	}

	private void tickReturn(ServerPlayerEntity owner, TelekinesisBalance.PowerStats st) {
		setState(STATE_RETURN);
		Vec3d hand = PsyFx.wristPos(owner);
		double dist = moveToward(hand, st, Math.max(0.7, st.flySpeed() * 1.5));
		if (dist < 1.2) giveBackTo(owner);
	}

	// ---------------------------------------------------------------- 채굴

	private boolean canMine(World world, BlockPos pos, BlockState state, ServerPlayerEntity owner) {
		if (state.isAir() || state.getBlock() instanceof FluidBlock) return false;
		float hardness = state.getHardness(world, pos);
		if (hardness < 0) return false;
		ItemStack stack = getStack();
		if (state.isToolRequired() && !stack.isSuitableFor(state)) return false;
		if (!world.canPlayerModifyAt(owner, pos)) return false;
		return !owner.isBlockBreakingRestricted(world, pos, owner.interactionManager.getGameMode());
	}

	private void mineTick(ServerWorld world, ServerPlayerEntity owner, BlockPos pos, Direction face,
						  TelekinesisBalance.PowerStats st) {
		BlockState state = world.getBlockState(pos);
		ItemStack stack = getStack();
		float hardness = state.getHardness(world, pos);
		float speed = stack.getMiningSpeedMultiplier(state);
		if (speed > 1f) {
			int eff = EnchantmentHelper.getLevel(Enchantments.EFFICIENCY, stack);
			if (eff > 0) speed += eff * eff + 1;
		}
		boolean proper = stack.isSuitableFor(state) || !state.isToolRequired();
		float delta = hardness == 0 ? 1f : speed / hardness / (proper ? 30f : 100f);
		if (owner.isCreative()) delta = 1f;
		breakProgress += delta * (float) st.mineSpeed();
		mineTicks++;

		// 타격 박자 (렌더러의 휘두르기와 같은 주기)
		if (mineTicks % st.swingPeriod() == (int) (st.swingPeriod() * 0.72f)) {
			Vec3d facePos = Vec3d.ofCenter(pos).add(Vec3d.of(face.getVector()).multiply(0.5));
			world.playSound(null, pos, state.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.7f, 0.6f);
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
					facePos.x, facePos.y, facePos.z, 6, 0.2, 0.2, 0.2, 0.08);
			PsyFx.sparks(world, facePos, 2, 0.15, 0.05);
		}

		int stage = MathHelper.clamp((int) (breakProgress * 10f), 0, 9);
		if (stage != lastStage) {
			world.setBlockBreakingInfo(getId(), pos, stage);
			lastStage = stage;
		}
		if (breakProgress >= 1f) {
			breakBlock(world, owner, pos, state, st);
			breakProgress = 0;
			mineTicks = 0;
		}
	}

	private void breakBlock(ServerWorld world, ServerPlayerEntity owner, BlockPos pos, BlockState state,
							TelekinesisBalance.PowerStats st) {
		BlockEntity be = world.getBlockEntity(pos);
		// 보호 구역/다른 모드 호환
		if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, owner, pos, state, be)) {
			PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(world, owner, pos, state, be);
			clearBreaking();
			return;
		}
		ItemStack stack = getStack();
		ItemStack toolCopy = stack.copy();
		float hardness = state.getHardness(world, pos);

		state.getBlock().onBreak(world, pos, state, owner);
		boolean removed = world.removeBlock(pos, false);
		if (removed) state.getBlock().onBroken(world, pos, state);
		world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, pos, net.minecraft.block.Block.getRawIdFromState(state));
		clearBreaking();

		if (removed && !owner.isCreative()) {
			// 드롭(행운/섬세한 손길 적용), 경험치, 통계, 허기
			state.getBlock().afterBreak(world, owner, pos, state, be, toolCopy);
			if (hardness != 0f) {
				owner.incrementStat(Stats.USED.getOrCreateStat(stack.getItem()));
				if (stack.damage(1, world.getRandom(), owner)) {
					stack.decrement(1);
				}
			}
		}
		PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(world, owner, pos, state, be);

		// 드롭 아이템을 염력으로 끌어온다
		{
			Vec3d to = owner.getEyePos().subtract(0, 0.4, 0);
			for (ItemEntity drop : world.getEntitiesByClass(ItemEntity.class, new Box(pos).expand(0.75), ItemEntity::isAlive)) {
				Vec3d dir = to.subtract(drop.getPos());
				double len = dir.length();
				if (len > 0.1) {
					drop.setVelocity(dir.multiply(Math.min(0.9, 0.18 + len * 0.06) / len).add(0, 0.12, 0));
					drop.velocityModified = true;
				}
			}
		}

		PsyFx.sparks(world, Vec3d.ofCenter(pos), 5, 0.3, 0.06);

		afterUse(world, owner, stack);
	}

	private void clearBreaking() {
		if (miningPos != null && !getWorld().isClient) {
			getWorld().setBlockBreakingInfo(getId(), miningPos, -1);
		}
		lastStage = -1;
	}

	// ---------------------------------------------------------------- 아이템 반환

	/** 주인에게 도구를 돌려준다 (빈 주 손 → 그 손, 아니면 인벤토리, 꽉 찼으면 발밑). */
	public void giveBackTo(ServerPlayerEntity owner) {
		ItemStack stack = getStack().copy();
		clearBreaking();
		if (!stack.isEmpty()) {
			if (owner.getMainHandStack().isEmpty()) {
				owner.setStackInHand(Hand.MAIN_HAND, stack);
			} else if (!owner.getInventory().insertStack(stack)) {
				owner.dropItem(stack, false);
			}
			owner.getWorld().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
					SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.4f, 1.6f);
			if (owner.getWorld() instanceof ServerWorld w) PsyFx.sparks(w, PsyFx.wristPos(owner), 6, 0.08, 0.04);
		}
		TelekinesisManager.unbindTool(owner.getUuid(), this);
		setStack(ItemStack.EMPTY);
		discard();
	}

	private void dropAsItem() {
		ItemStack stack = getStack();
		clearBreaking();
		if (!stack.isEmpty()) {
			ItemEntity item = new ItemEntity(getWorld(), getX(), getY(), getZ(), stack.copy());
			item.setToDefaultPickupDelay();
			getWorld().spawnEntity(item);
		}
		if (ownerUuid != null) TelekinesisManager.unbindTool(ownerUuid, this);
		setStack(ItemStack.EMPTY);
		discard();
	}

	@Override
	public void kill() {
		if (!getWorld().isClient && !getStack().isEmpty()) {
			dropAsItem();
		} else {
			super.kill();
		}
	}

	// ---------------------------------------------------------------- 저장

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		if (nbt.containsUuid("Owner")) ownerUuid = nbt.getUuid("Owner");
		setStack(ItemStack.fromNbt(nbt.getCompound("Item")));
		// 다시 불러온 도구는 곧장 주인에게 돌아간다
		this.dataTracker.set(STATE, STATE_RETURN);
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		if (ownerUuid != null) nbt.putUuid("Owner", ownerUuid);
		nbt.put("Item", getStack().writeNbt(new NbtCompound()));
	}

	@Override
	public Packet<ClientPlayPacketListener> createSpawnPacket() {
		return new EntitySpawnS2CPacket(this);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 96 * 96;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean canHit() {
		return false;
	}
}
