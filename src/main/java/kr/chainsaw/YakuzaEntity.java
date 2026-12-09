package kr.chainsaw;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/** 빚을 받으러 온 야쿠자. 배신 이벤트 때만 나타나고, 곧 좀비가 된다. */
public class YakuzaEntity extends HostileEntity {
	public YakuzaEntity(EntityType<? extends HostileEntity> type, World world) {
		super(type, world);
		this.setPersistent();
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new LookAtEntityGoal(this, PlayerEntity.class, 24.0F, 1.0F));
		this.goalSelector.add(2, new LookAroundGoal(this));
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}
}
