package kr.gravityvector.mixin;

import kr.gravityvector.gravity.GravityHolder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** 중력 방향은 저장하지 않는다: 접속·리스폰·차원 이동 때마다 아래로 초기화 (갇힘 방지). */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin implements GravityHolder {
	@Unique
	private Direction gravityvector$gravity = Direction.DOWN;
	@Unique
	private int gravityvector$jumpCooldown;

	@Override
	public Direction gravityvector$getGravity() {
		return gravityvector$gravity;
	}

	@Override
	public void gravityvector$setGravity(Direction dir) {
		gravityvector$gravity = dir == null ? Direction.DOWN : dir;
	}

	@Override
	public int gravityvector$jumpCooldown() {
		return gravityvector$jumpCooldown;
	}

	@Override
	public void gravityvector$setJumpCooldown(int ticks) {
		gravityvector$jumpCooldown = ticks;
	}
}
