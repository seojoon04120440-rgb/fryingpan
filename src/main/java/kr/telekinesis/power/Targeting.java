package kr.telekinesis.power;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** 시선 레이캐스트 (블록 / 엔티티 조준 보정 포함). */
public final class Targeting {
	private Targeting() {
	}

	public static BlockHitResult blockLook(PlayerEntity p, double range) {
		Vec3d eye = p.getEyePos();
		Vec3d end = eye.add(p.getRotationVec(1f).multiply(range));
		return p.getWorld().raycast(new RaycastContext(eye, end,
				RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
	}

	/** 염동 검이 벨 대상: 시선 위의 생물 (자기 자신·자기 펫 제외). */
	@Nullable
	public static LivingEntity livingLook(PlayerEntity p, double range) {
		Vec3d eye = p.getEyePos();
		Vec3d look = p.getRotationVec(1f);
		BlockHitResult wall = p.getWorld().raycast(new RaycastContext(eye, eye.add(look.multiply(range)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		double maxDist = wall.getType() == HitResult.Type.MISS ? range : wall.getPos().distanceTo(eye) + 0.3;
		Vec3d end = eye.add(look.multiply(maxDist));
		Box search = p.getBoundingBox().stretch(look.multiply(maxDist)).expand(1.5);
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (Entity e : p.getWorld().getOtherEntities(p, search, e -> isSwordTarget(p, e))) {
			Box box = e.getBoundingBox().expand(e.getTargetingMargin() + 0.3);
			Optional<Vec3d> hit = box.raycast(eye, end);
			if (box.contains(eye)) hit = Optional.of(eye);
			if (hit.isEmpty()) continue;
			double dd = eye.distanceTo(hit.get());
			if (dd < bestDist) {
				bestDist = dd;
				best = (LivingEntity) e;
			}
		}
		return best;
	}

	/** 시선에 적이 없을 때 주인 곁에서 가장 가까운 적대 몹. */
	@Nullable
	public static LivingEntity guardTarget(PlayerEntity p, double radius) {
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (HostileEntity h : p.getWorld().getEntitiesByClass(HostileEntity.class,
				p.getBoundingBox().expand(radius), e -> isSwordTarget(p, e))) {
			double dd = h.squaredDistanceTo(p) * (h.getTarget() == p ? 0.5 : 1.0); // 나를 노리는 적 우선
			if (dd < bestD) {
				bestD = dd;
				best = h;
			}
		}
		return best;
	}

	/**
	 * 왼쪽 호위 검의 대상: 방금 나를 때린 상대 → 내가 때리던 상대 → 곁의 가장 가까운 적대 몹.
	 */
	@Nullable
	public static LivingEntity escortTarget(PlayerEntity p, double radius) {
		double r2 = radius * radius;
		LivingEntity attacker = p.getAttacker();
		if (attacker != null && isSwordTarget(p, attacker) && attacker.squaredDistanceTo(p) <= r2) return attacker;
		LivingEntity attacking = p.getAttacking();
		if (attacking != null && p.age - p.getLastAttackTime() < 100 && isSwordTarget(p, attacking)
				&& attacking.squaredDistanceTo(p) <= r2) {
			return attacking;
		}
		return guardTarget(p, radius);
	}

	public static boolean isSwordTarget(PlayerEntity owner, Entity e) {
		if (!(e instanceof LivingEntity le) || !le.isAlive() || le == owner || le.isSpectator()) return false;
		if (le instanceof ArmorStandEntity) return false;
		if (le instanceof TameableEntity pet && owner.getUuid().equals(pet.getOwnerUuid())) return false;
		if (le instanceof PlayerEntity other && (other.isCreative() || !owner.shouldDamagePlayer(other))) return false;
		return !le.isInvulnerable();
	}

	/** 붙잡을 대상 찾기. 작은 아이템은 조준 보정을 크게 준다. */
	@Nullable
	public static Entity grabTarget(PlayerEntity p, double range) {
		Vec3d eye = p.getEyePos();
		Vec3d look = p.getRotationVec(1f);
		BlockHitResult wall = p.getWorld().raycast(new RaycastContext(eye, eye.add(look.multiply(range)),
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		double maxDist = wall.getType() == HitResult.Type.MISS ? range : wall.getPos().distanceTo(eye) + 0.6;
		Vec3d end = eye.add(look.multiply(maxDist));

		Box search = p.getBoundingBox().stretch(look.multiply(maxDist)).expand(1.5);
		Entity best = null;
		double bestScore = Double.MAX_VALUE;
		for (Entity e : p.getWorld().getOtherEntities(p, search, e -> e.isAlive() && GrabKind.of(e) != null)) {
			double assist = e instanceof ItemEntity ? 0.65 : 0.25;
			Box exact = e.getBoundingBox().expand(e.getTargetingMargin());
			Box loose = exact.expand(assist);
			Optional<Vec3d> hit = exact.raycast(eye, end);
			double penalty = 0;
			if (hit.isEmpty()) {
				hit = loose.raycast(eye, end);
				penalty = 1.5; // 정확히 맞춘 대상을 우선
			}
			if (exact.contains(eye)) hit = Optional.of(eye);
			if (hit.isEmpty()) continue;
			double score = eye.distanceTo(hit.get()) + penalty;
			if (score < bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}
}
