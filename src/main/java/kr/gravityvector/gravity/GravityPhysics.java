package kr.gravityvector.gravity;

import net.minecraft.block.BlockState;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 중력이 아래가 아닐 때 플레이어 이동 (바닐라 LivingEntity#travel 의 땅/공중 이동을 중력 축으로 일반화).
 * <ul>
 *   <li>입력 가속: 로컬 yaw 로 계산한 수평 입력을 중력 좌표계로 돌려 월드에 적용</li>
 *   <li>중력: 매 틱 중력 방향으로 0.08 가속 (느린 낙하 0.01). 전환 직후에도 기존 속도는 그대로 유지(관성)</li>
 *   <li>감속: 중력 축 성분은 공기저항 0.98, 평면 성분은 마찰 (접지 시 발밑 블록 미끄러움 × 0.91)</li>
 *   <li>접지: 히트박스를 중력 쪽으로 살짝 밀어 막히면 벽/천장에 서 있는 것</li>
 * </ul>
 */
public final class GravityPhysics {
	public static final double GRAVITY = 0.08;
	public static final double SLOW_FALL_GRAVITY = 0.01;
	private static final double GROUND_PROBE = 0.04;

	private GravityPhysics() {
	}

	/** 바닐라 이동을 그대로 쓰는 상황 (비행·겉날개·물/용암·사다리). */
	public static boolean useVanilla(PlayerEntity p) {
		return p.getAbilities().flying || p.isFallFlying() || p.isTouchingWater() || p.isInLava()
				|| p.isClimbing() || p.hasVehicle() || p.isSpectator();
	}

	/** 중력 방향으로 막혀 있는지 (= 그 면에 서 있음). */
	public static boolean isGrounded(PlayerEntity p, Direction g) {
		Box probe = p.getBoundingBox().offset(Vec3d.of(g.getVector()).multiply(GROUND_PROBE));
		return !p.getWorld().isSpaceEmpty(p, probe);
	}

	/** 발밑(중력 쪽) 블록의 미끄러움. */
	private static float slipperiness(PlayerEntity p, Direction g) {
		Vec3d feet = p.getPos().add(GravityMath.feetOffset(p, GravityMath.down(g))).add(GravityMath.down(g).multiply(0.5));
		BlockState state = p.getWorld().getBlockState(BlockPos.ofFloored(feet));
		return state.isAir() ? 0.6f : state.getBlock().getSlipperiness();
	}

	public static void travel(PlayerEntity p, Direction g, Vec3d input, float movementSpeed, float airSpeed,
							  boolean jumping, float jumpBoost) {
		Vec3d down = GravityMath.down(g);
		boolean grounded = isGrounded(p, g);
		float slip = grounded ? slipperiness(p, g) : 1.0f;
		float friction = slip * 0.91f;

		// ---- 점프 (중력 반대 방향) ----
		GravityHolder h = (GravityHolder) p;
		if (h.gravityvector$jumpCooldown() > 0) h.gravityvector$setJumpCooldown(h.gravityvector$jumpCooldown() - 1);
		if (jumping && grounded && h.gravityvector$jumpCooldown() == 0) {
			double jump = 0.42 * jumpFactor(p) + jumpBoost;
			Vec3d v = p.getVelocity();
			double along = v.dotProduct(down);
			if (along > 0) v = v.subtract(down.multiply(along)); // 바닥 쪽 속도는 지우고
			p.setVelocity(v.subtract(down.multiply(jump)));
			if (p.isSprinting()) {
				Vec3d fwd = GravityMath.toWorld(g, GravityMath.lookVector(0, p.getYaw()));
				p.setVelocity(p.getVelocity().add(fwd.multiply(0.2)));
			}
			h.gravityvector$setJumpCooldown(10);
			p.incrementStat(net.minecraft.stat.Stats.JUMP);
			p.addExhaustion(p.isSprinting() ? 0.2f : 0.05f);
			grounded = false;
			friction = 0.91f;
		}

		// ---- 입력 가속 ----
		float speed = grounded ? movementSpeed * (0.21600002f / (friction * friction * friction)) : airSpeed;
		Vec3d accelLocal = inputToVelocity(input, speed, p.getYaw());
		Vec3d accel = GravityMath.toWorld(g, accelLocal);
		p.setVelocity(p.getVelocity().add(accel));

		p.move(MovementType.SELF, p.getVelocity());

		// ---- 이동 후 중력·감속 ----
		Vec3d v = p.getVelocity();
		boolean nowGrounded = isGrounded(p, g);
		double gravity = p.hasStatusEffect(StatusEffects.SLOW_FALLING) && v.dotProduct(down) > 0
				? SLOW_FALL_GRAVITY : GRAVITY;
		if (p.hasNoGravity()) gravity = 0;
		v = v.add(down.multiply(gravity));

		double along = v.dotProduct(down);
		Vec3d axial = down.multiply(along);
		Vec3d planar = v.subtract(axial);
		if (nowGrounded && along > 0) axial = Vec3d.ZERO; // 서 있으면 바닥으로 파고들지 않음
		float planarFriction = nowGrounded ? slipperiness(p, g) * 0.91f : 0.91f;
		v = planar.multiply(planarFriction).add(axial.multiply(0.98));
		p.setVelocity(v);

		// 접지 상태를 바닐라 플래그에도 반영 (발소리·달리기·서버 낙하 처리용)
		p.setOnGround(nowGrounded);
		p.fallDistance = 0;
	}

	private static float jumpFactor(PlayerEntity p) {
		float f = p.getWorld().getBlockState(p.getBlockPos()).getBlock().getJumpVelocityMultiplier();
		return f == 1.0f ? 1.0f : f;
	}

	/** 바닐라 Entity#movementInputToVelocity 와 같은 계산 (로컬 좌표). */
	private static Vec3d inputToVelocity(Vec3d input, float speed, float yaw) {
		double len = input.lengthSquared();
		if (len < 1.0E-7) return Vec3d.ZERO;
		Vec3d v = (len > 1.0 ? input.normalize() : input).multiply(speed);
		float sin = MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE);
		float cos = MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE);
		return new Vec3d(v.x * cos - v.z * sin, 0, v.z * cos + v.x * sin);
	}
}
