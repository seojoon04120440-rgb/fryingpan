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
 * 펼친 드럼 세트 + 드럼 의자. 드러머가 이 의자에 앉아 있는 동안만 있고, 내려오면(웅크리기·점프·악기 바꾸기) 바로 거둬진다.
 * 세트 모양은 클라이언트가 그린다 (DrumKitRenderer). 앞쪽(드럼 쪽)이 이 엔티티가 보는 방향이다.
 * (탈 것은 저장할 수 있는 엔티티여야 해서 저장은 되지만, 앉은 사람이 없으면 바로 사라지므로 빈 세트가 남지 않는다.)
 */
public class DrumSeatEntity extends Entity {
	/** 의자 바닥(이 엔티티 위치)에서 앉은 사람의 발 기준점까지: 엉덩이가 바닥 위 9.5픽셀에 오도록 (gen_drums.HIP) */
	public static final double SEAT_HEIGHT = 9.5 / 16.0 + 0.6 - 0.75;
	private static final TrackedData<Integer> CRASH_HIT = DataTracker.registerData(DrumSeatEntity.class,
			TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> RIDE_HIT = DataTracker.registerData(DrumSeatEntity.class,
			TrackedDataHandlerRegistry.INTEGER);

	public DrumSeatEntity(EntityType<? extends DrumSeatEntity> type, World world) {
		super(type, world);
		this.noClip = true;
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(CRASH_HIT, -1000);
		builder.add(RIDE_HIT, -1000);
	}

	/** 크래시 심벌을 친 순간 (흔들림 연출용, 엔티티 나이) */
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
		return new Vec3d(0.0, SEAT_HEIGHT, 0.0);
	}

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
