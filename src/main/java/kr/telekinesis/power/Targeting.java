package kr.telekinesis.power;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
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
