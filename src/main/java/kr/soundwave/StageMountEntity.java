package kr.soundwave;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 펼친 악기(드럼 세트, 스테이지 신디사이저)에 연주자가 올라 있는 자리. 연주자가 있는 동안만 있고, 내려오면(웅크리기·점프·악기 바꾸기)
 * 바로 거둬진다. 모양은 클라이언트가 그린다. 앞(악기 쪽)이 이 엔티티가 보는 방향이다.
 * (탈 것은 저장할 수 있는 엔티티여야 해서 저장은 되지만, 올라 있는 사람이 없으면 바로 사라지므로 빈 악기가 남지 않는다.)
 */
public abstract class StageMountEntity extends Entity {
	private static final TrackedData<Integer> CRASH_HIT = DataTracker.registerData(StageMountEntity.class,
			TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> RIDE_HIT = DataTracker.registerData(StageMountEntity.class,
			TrackedDataHandlerRegistry.INTEGER);

	protected StageMountEntity(EntityType<? extends StageMountEntity> type, World world) {
		super(type, world);
		this.noClip = true;
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(CRASH_HIT, -1000);
		builder.add(RIDE_HIT, -1000);
	}

	/** 크래시 심벌을 친 순간 (드럼: 흔들림 연출용, 엔티티 나이) */
	public int crashHit() {
		return this.dataTracker.get(CRASH_HIT);
	}

	public int rideHit() {
		return this.dataTracker.get(RIDE_HIT);
	}

	public void hitCrash() {
		this.dataTracker.set(CRASH_HIT, this.age);
	}

	public void hitRide() {
		this.dataTracker.set(RIDE_HIT, this.age);
	}

	@Override
	public void tick() {
		super.tick();
		this.setVelocity(Vec3d.ZERO);
		if (!this.getWorld().isClient && this.age > 2 && !this.hasPassengers()) {
			this.discard();
		}
	}

	@Override
	protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
		return new Vec3d(0.0, this.riderHeight(), 0.0);
	}

	/** 이 엔티티 위치(바닥)에서 올라 있는 사람의 탈 것 기준점까지 (플레이어 발 = 그 점 - 0.6) */
	protected abstract double riderHeight();

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return !this.hasPassengers();
	}

	/** 앉은 사람의 몸은 언제나 드럼 쪽을 보고, 고개는 좌우 105도까지만 돌린다 (보트와 같다). */
	@Override
	protected void updatePassengerPosition(Entity passenger, Entity.PositionUpdater positionUpdater) {
		super.updatePassengerPosition(passenger, positionUpdater);
		clampPassengerYaw(passenger);
	}

	@Override
	public void onPassengerLookAround(Entity passenger) {
		clampPassengerYaw(passenger);
	}

	private void clampPassengerYaw(Entity passenger) {
		passenger.setBodyYaw(this.getYaw());
		float f = MathHelper.wrapDegrees(passenger.getYaw() - this.getYaw());
		float g = MathHelper.clamp(f, -105.0F, 105.0F);
		passenger.prevYaw += g - f;
		passenger.setYaw(passenger.getYaw() + g - f);
		passenger.setHeadYaw(passenger.getYaw());
	}

	/**
	 * 펼칠 자리가 비어 있는가: 서 있는 곳에서 보는 방향으로 forward 블록, 좌우 half 블록 안 (무릎·허리 높이) 에 막힌 블록이 없어야 한다.
	 * (벽에 붙어 펼치면 악기가 벽 속에 박혀 보이던 것)
	 */
	public static boolean roomFor(net.minecraft.world.World world, Vec3d at, float yaw, double forward, double half) {
		Vec3d f = Vec3d.fromPolar(0.0F, yaw);
		Vec3d l = new Vec3d(f.z, 0.0, -f.x);
		for (double d = 0.4; d <= forward + 1.0E-3; d += 0.4) {
			for (double s = -half; s <= half + 1.0E-3; s += half) {
				for (double h : new double[] {0.35, 1.0}) {
					Vec3d p = at.add(f.multiply(d)).add(l.multiply(s)).add(0.0, h, 0.0);
					net.minecraft.util.math.BlockPos pos = net.minecraft.util.math.BlockPos.ofFloored(p);
					net.minecraft.util.shape.VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
					if (!shape.isEmpty() && shape.getBoundingBox().offset(pos).contains(p)) {
						return false;
					}
				}
			}
		}
		return true;
	}

	/** 몸집이 작은 엔티티라 기본으로는 30여 블록 밖에서 안 보인다: 펼친 악기는 플레이어처럼 멀리서도 보이게 */
	@Override
	public boolean shouldRender(double distance) {
		double d = 96.0 * getRenderDistanceMultiplier();
		return distance < d * d;
	}

	@Override
	public Vec3d updatePassengerForDismount(LivingEntity passenger) {
		return this.getPos();
	}

	@Override
	public boolean shouldDismountUnderwater() {
		return true;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean canHit() {
		return false;
	}

	@Override
	public boolean isCollidable() {
		return false;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
	}
}
