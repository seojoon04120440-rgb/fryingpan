package kr.chainsaw;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

/** 좀비 악마: 야쿠자와 계약해 좀비 떼를 부리는 커다란 좀비. 배신 이벤트의 보스. */
public class ZombieDevilEntity extends ZombieEntity {
	public static final double HEALTH = 260.0;

	private final ServerBossBar bar = new ServerBossBar(this.getDisplayName(), BossBar.Color.GREEN, BossBar.Style.NOTCHED_10);

	public ZombieDevilEntity(EntityType<? extends ZombieEntity> type, World world) {
		super(type, world);
		this.setPersistent();
	}

	@Override
	protected boolean burnsInDaylight() {
		return false;
	}

	@Override
	protected boolean canConvertInWater() {
		return false;
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		this.bar.setPercent(this.getHealth() / this.getMaxHealth());
	}

	@Override
	public void onStartedTrackingBy(ServerPlayerEntity player) {
		super.onStartedTrackingBy(player);
		this.bar.addPlayer(player);
	}

	@Override
	public void onStoppedTrackingBy(ServerPlayerEntity player) {
		super.onStoppedTrackingBy(player);
		this.bar.removePlayer(player);
	}
}
