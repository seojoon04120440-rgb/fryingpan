package kr.relic.skill;

import java.util.ArrayList;
import java.util.List;

import kr.relic.blade.BladeConfig;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.5 정적 두 번째 궁극기 [무명일섬] (웅크리고 X): 시간이 멈춘 사이 14블록 안의 적(최대 8) 곁을 차례로 지나며
 * 하얀 잔상만 남기고 제자리로 돌아온다. 돌아온 순간 모든 칼자국이 한꺼번에 터진다 (16 피해). 진행 중 무적.
 */
public class NamelessFlash extends SkillSession {
	private static final int WHITE = 0xF0FFFF;
	private static final int STEP = 3;
	private final List<LivingEntity> targets;
	private final Vec3d home;
	private final float homeYaw;
	private int visited;
	private int releaseAt = -1;

	public NamelessFlash(ServerPlayerEntity player, int slot) {
		super(slot);
		ServerWorld world = player.getServerWorld();
		home = player.getPos();
		homeYaw = player.getYaw();
		List<LivingEntity> found = Targets.enemiesAround(player, home, BladeConfig.NAMELESS_RANGE);
		targets = new ArrayList<>(found.subList(0, Math.min(BladeConfig.NAMELESS_TARGETS, found.size())));
		world.playSound(null, home.x, home.y + 1, home.z, RelicSounds.ULT_TEMPO, SoundCategory.PLAYERS, 1.5F, 0.7F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_TEMPO.ordinal(), false));
		Fx.screen(player, RelicNet.ScreenFxPayload.TIMESTOP, 0x90FFFFFF, 6 + STEP * targets.size() + 10);
		Fx.circle(world, kr.relic.fx.Phantoms.Kind.CLOCK, home, WHITE, 6.0F, 6 + STEP * targets.size() + 10, 1.0F);
	}

	@Override
	public boolean invulnerable() {
		return true;
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		// 멈춘 시간: 대상은 꼼짝 못 한다
		for (LivingEntity e : targets) {
			if (e.isAlive() && !Targets.isBoss(e)) {
				e.setVelocity(Vec3d.ZERO);
				e.velocityModified = true;
				e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 4, 9, false, false));
			}
		}
		if (releaseAt < 0 && tick >= 4 && (tick - 4) % STEP == 0) {
			if (visited < targets.size()) {
				LivingEntity e = targets.get(visited++);
				Vec3d from = player.getPos();
				Vec3d dir = e.getPos().subtract(from);
				Vec3d flat = new Vec3d(dir.x, 0, dir.z).lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : new Vec3d(dir.x, 0, dir.z).normalize();
				Vec3d land = e.getPos().add(flat.multiply(e.getWidth() / 2 + 1.0));
				Fx.blade(world, from.add(0, 1.1, 0), new Vec3d(0.2, 1, 0), WHITE, 2.2F, 30);
				Fx.streak(world, from.add(0, 1.0, 0), land.add(0, 1.0, 0), WHITE, 0.7F, 30);
				float yaw = (float) (MathHelper.atan2(-flat.x, flat.z) * MathHelper.DEGREES_PER_RADIAN);
				player.networkHandler.requestTeleport(land.x, e.getY(), land.z, yaw + 180.0F, 0.0F);
			} else {
				player.networkHandler.requestTeleport(home.x, home.y, home.z, homeYaw, 0.0F);
				releaseAt = tick + 6;
			}
		}
		if (releaseAt > 0 && tick == releaseAt) {
			for (LivingEntity e : targets) {
				if (!e.isAlive()) {
					continue;
				}
				e.timeUntilRegen = 0;
				e.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.NAMELESS_DAMAGE);
				Vec3d c = e.getBoundingBox().getCenter();
				Fx.slash(world, c, c.subtract(home), WHITE, 3.2F, 40, 7, 0);
				Fx.slash(world, c, c.subtract(home), 0x7FF6FF, 3.2F, -40, 7, 0);
			}
			RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_TEMPO_FLASH.ordinal(), false));
			world.playSound(null, home.x, home.y + 1, home.z, RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 1.5F, 0.5F);
			RelicNet.send(player, new RelicNet.ShakePayload(0.8F, 12));
			Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xE0FFFFFF, 10);
			return false;
		}
		return tick < 120;
	}

	public int targets() {
		return targets.size();
	}
}
