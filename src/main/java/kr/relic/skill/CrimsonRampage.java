package kr.relic.skill;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.CombatLog;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.fx.Phantoms;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.4 극딜·돌진 궁극기 [적혈 난무]: 12블록 안의 적 사이를 붉은 잔상을 남기며 순간이동해 최대 6번 베고,
 * 마지막에 제자리에서 회전 베기로 둘레 4.5블록을 터뜨린다. 진행 중 무적.
 * 적이 없으면 바로 마무리 회전 베기만 한다.
 */
public class CrimsonRampage extends SkillSession {
	private static final int RED = 0xFF1E2E;
	private final Set<UUID> struck = new HashSet<>();
	private int hits;
	private int finishAt = -1;

	public CrimsonRampage(ServerPlayerEntity player, int slot) {
		super(slot);
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.ULT_FURY, SoundCategory.PLAYERS, 1.2F,
				1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_FURY.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.4F, 10));
		player.stopUsingItem();
		Fx.glow(world, player.getPos().add(0, 1.0, 0), RED, 3.5F, 10);
		Fx.shockwave(world, player.getPos(), RED, 1.0F, 6.0F, 10);
		Fx.screen(player, RelicNet.ScreenFxPayload.VIGNETTE, 0xB0FF1020, 70);
	}

	@Override
	public boolean invulnerable() {
		return true;
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		player.setVelocity(Vec3d.ZERO);
		player.velocityModified = true;
		player.fallDistance = 0.0F;
		if (finishAt < 0 && tick >= 6 && (tick - 6) % BladeConfig.FURY_INTERVAL == 0) {
			LivingEntity next = nextTarget(player);
			if (next == null || hits >= BladeConfig.FURY_HITS) {
				finishAt = tick + 4;
			} else {
				strike(player, world, next);
			}
		}
		// 붉은 기운
		world.spawnParticles(new DustParticleEffect(RED, 1.2F), player.getX(), player.getY() + 1, player.getZ(), 3, 0.4, 0.6, 0.4,
				0.0);
		if (finishAt > 0 && tick >= finishAt) {
			finish(player, world);
			return false;
		}
		return tick < 80;
	}

	private LivingEntity nextTarget(ServerPlayerEntity player) {
		List<LivingEntity> list = Targets.enemiesAround(player, player.getPos(), BladeConfig.FURY_RANGE);
		for (LivingEntity e : list) {
			if (!struck.contains(e.getUuid())) {
				return e;
			}
		}
		// 모두 한 번씩 베었으면 가장 가까운 적을 다시
		return list.isEmpty() ? null : list.get(0);
	}

	private void strike(ServerPlayerEntity player, ServerWorld world, LivingEntity target) {
		Vec3d from = player.getPos();
		Vec3d toTarget = target.getPos().subtract(from);
		Vec3d flat = new Vec3d(toTarget.x, 0, toTarget.z);
		Vec3d dir = flat.lengthSquared() < 1.0E-4 ? player.getRotationVector() : flat.normalize();
		// 대상의 뒤쪽으로 지나쳐 선다
		double back = target.getWidth() / 2 + 0.9;
		Vec3d land = target.getPos().add(dir.multiply(back));
		float yaw = (float) (MathHelper.atan2(-dir.x, dir.z) * MathHelper.DEGREES_PER_RADIAN) + 180.0F;
		// 잔상 선
		for (int i = 0; i <= 12; i++) {
			Vec3d p = from.lerp(land, i / 12.0).add(0, 1.0, 0);
			world.spawnParticles(new DustParticleEffect(i % 2 == 0 ? RED : 0x2A0008, 1.6F), p.x, p.y, p.z, 2, 0.08, 0.3, 0.08, 0.0);
		}
		Fx.streak(world, from.add(0, 1.0, 0), land.add(0, 1.0, 0), RED, 1.6F, 8);
		Fx.blade(world, from.add(0, 1.2, 0), new Vec3d(0, 1, 0), RED, 2.0F, 8);
		player.networkHandler.requestTeleport(land.x, target.getY(), land.z, yaw, 10.0F);
		target.timeUntilRegen = 0;
		target.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.FURY_HIT_DAMAGE);
		if (!Targets.isBoss(target)) {
			target.takeKnockback(0.3, dir.x, dir.z);
		}
		struck.add(target.getUuid());
		hits++;
		Vec3d c = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.4, 0.3, 0.5);
		Fx.slash(world, c, dir, hits % 2 == 0 ? RED : 0xFFFFFF, 3.0F, (hits % 2 == 0 ? 1 : -1) * (25 + world.getRandom().nextInt(25)), 6, 0.6);
		world.playSound(null, c.x, c.y, c.z, RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 1.0F, 0.8F + hits * 0.08F);
		Motion slash = hits % 2 == 1 ? Motion.LV2_SLASH_1 : Motion.LV2_SLASH_2;
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), slash.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.3F, 4));
	}

	private void finish(ServerPlayerEntity player, ServerWorld world) {
		Vec3d c = player.getPos();
		int killed = 0;
		for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(BladeConfig.FURY_FINISH_RADIUS),
				e -> (Targets.isEnemy(e, player) || struck.contains(e.getUuid()))
						&& e.getPos().distanceTo(c) <= BladeConfig.FURY_FINISH_RADIUS)) {
			e.timeUntilRegen = 0;
			e.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.FURY_FINISH_DAMAGE);
			if (!Targets.isBoss(e)) {
				Vec3d away = e.getPos().subtract(c);
				e.takeKnockback(1.1, -away.x, -away.z);
				e.addVelocity(0, 0.35, 0);
			}
			killed += e.isAlive() ? 0 : 1;
		}
		// 회전 베기 고리
		for (int ring = 0; ring < 2; ring++) {
			double r = 1.5 + ring * 2.2;
			for (int i = 0; i < 28; i++) {
				double a = i / 28.0 * MathHelper.TAU;
				world.spawnParticles(new DustParticleEffect(ring == 0 ? 0xFFFFFF : RED, 1.8F), c.x + Math.cos(a) * r, c.y + 1.0,
						c.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 1, c.z, 2, 0.5, 0.2, 0.5, 0);
		for (int k = 0; k < 2; k++) {
			float base = player.getYaw() + k * 180;
			Phantoms.Ghost spin = Fx.slash(world, c.add(0, 1.0, 0), player.getRotationVector(), k == 0 ? RED : 0xFFFFFF,
					BladeConfig.FURY_FINISH_RADIUS * 1.6F, k == 0 ? 0 : 10, 10, 0);
			spin.step = g -> g.rot = Fx.flat(base + 420 * g.progress(), 0);
		}
		Fx.shockwave(world, c, RED, 1.0F, BladeConfig.FURY_FINISH_RADIUS * 2.2F, 10);
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0x80FF2030, 8);
		world.playSound(null, c.x, c.y + 1, c.z, RelicSounds.EVOLVE_BURST, SoundCategory.PLAYERS, 1.0F, 1.3F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.LV2_SLASH_3.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.9F, 14));
		int h = hits;
		ItemStack blade = BladeCombat.heldBlade(player);
		if (!blade.isEmpty()) {
			BladeCombat.award(player, blade, 0, log -> log.add(CombatLog.Stat.HITS, h));
		}
	}
}
