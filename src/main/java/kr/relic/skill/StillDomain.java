package kr.relic.skill;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.CombatLog;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.fx.Phantoms;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.4 패링·기동 궁극기 [정적의 영역]: 5초 동안 둘레 9블록의 적이 거의 멈추고 날아오는 투사체가 느려진다.
 * 그동안 주인을 노린 공격은 방향과 상관없이 모두 자동으로 받아친다(반격). 끝나는 순간 영역 안의 모든 적을 한 번에 벤다
 * (8 + 받아친 횟수당 3). 주인은 신속 II 로 자유롭게 움직이고 공격할 수 있다.
 */
public class StillDomain extends SkillSession {
	private static final int CYAN = 0x7FF6FF;
	private final Vec3d center;
	private int counters;

	public StillDomain(ServerPlayerEntity player, int slot) {
		super(slot);
		this.center = player.getPos();
		ServerWorld world = player.getServerWorld();
		world.playSound(null, center.x, center.y + 1, center.z, RelicSounds.ULT_TEMPO, SoundCategory.PLAYERS, 1.3F, 1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_TEMPO.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.25F, 8));
		Fx.circle(world, Phantoms.Kind.CLOCK, center, CYAN, BladeConfig.TEMPO_RADIUS * 2.1F, BladeConfig.TEMPO_TICKS, -0.25F);
		Fx.circle(world, Phantoms.Kind.RUNE, center.add(0, 0.02, 0), 0xFFFFFF, 3.2F, BladeConfig.TEMPO_TICKS, 1.0F);
		Fx.glow(world, center.add(0, 1.2, 0), CYAN, 4.0F, 8);
		Fx.screen(player, RelicNet.ScreenFxPayload.TIMESTOP, 0x707FF6FF, BladeConfig.TEMPO_TICKS);
	}

	public int counters() {
		return counters;
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		double r = BladeConfig.TEMPO_RADIUS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 10, 1, false, false, true));
		for (LivingEntity e : Targets.enemiesAround(player, center, r)) {
			if (Targets.isBoss(e)) {
				e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 6, 2, false, false));
				continue;
			}
			e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 6, 6, false, false));
			e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 6, 2, false, false));
			e.setVelocity(e.getVelocity().multiply(0.2, 1.0, 0.2));
			e.velocityModified = true;
		}
		for (ProjectileEntity p : world.getEntitiesByClass(ProjectileEntity.class, new Box(center, center).expand(r),
				p -> p.getOwner() != player)) {
			p.setVelocity(p.getVelocity().multiply(0.8));
			p.velocityModified = true;
		}
		// 영역 경계: 시계 눈금처럼 도는 고리
		if (tick % 3 == 0) {
			int n = 36;
			for (int i = 0; i < n; i++) {
				double a = i / (double) n * MathHelper.TAU + tick * 0.02;
				boolean mark = i % 3 == 0;
				world.spawnParticles(new DustParticleEffect(mark ? 0xFFFFFF : CYAN, mark ? 1.4F : 0.9F), center.x + Math.cos(a) * r,
						center.y + 0.15, center.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
			}
		}
		if (tick % 20 == 0) {
			world.playSound(null, center.x, center.y + 1, center.z, RelicSounds.VOICE_BLIP, SoundCategory.PLAYERS, 0.8F, 0.5F);
		}
		if (tick >= BladeConfig.TEMPO_TICKS) {
			flash(player, world);
			return false;
		}
		return true;
	}

	/** 영역 안에서 주인을 노린 공격: 전부 받아친다 */
	@Override
	public boolean allowDamage(ServerPlayerEntity player, DamageSource source, float amount) {
		if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		Entity attacker = source.getAttacker();
		Entity direct = source.getSource();
		if (attacker == null && direct == null) {
			return true; // 낙하·불 등은 그대로
		}
		ServerWorld world = player.getServerWorld();
		counters++;
		if (direct instanceof ProjectileEntity projectile) {
			projectile.discard();
		}
		if (attacker instanceof LivingEntity living && living.squaredDistanceTo(player) < 49) {
			living.timeUntilRegen = 0;
			living.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.PARRY_COUNTER_DAMAGE);
			if (!Targets.isBoss(living)) {
				living.takeKnockback(0.6, player.getX() - living.getX(), player.getZ() - living.getZ());
			}
		}
		Vec3d s = player.getEyePos().add(player.getRotationVector().multiply(0.8));
		Fx.spark(world, s, 0xFFFFFF, 1.4F, 4);
		world.spawnParticles(ParticleTypes.CRIT, s.x, s.y, s.z, 12, 0.2, 0.2, 0.2, 0.4);
		world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), RelicSounds.PARRY_CLANG, SoundCategory.PLAYERS, 1.0F,
				1.3F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.LV2_PARRY.ordinal(), false));
		ItemStack blade = BladeCombat.heldBlade(player);
		if (!blade.isEmpty()) {
			BladeCombat.award(player, blade, kr.relic.blade.BladeConfig.XP_PERFECT_PARRY,
					log -> log.add(CombatLog.Stat.PARRIES).add(CombatLog.Stat.PERFECT_PARRIES));
		}
		return false;
	}

	private void flash(ServerPlayerEntity player, ServerWorld world) {
		float damage = BladeConfig.TEMPO_FLASH_DAMAGE + counters * BladeConfig.TEMPO_FLASH_PER_COUNTER;
		Vec3d eye = player.getPos().add(0, 1.2, 0);
		for (LivingEntity e : Targets.enemiesAround(player, center, BladeConfig.TEMPO_RADIUS + 1)) {
			e.timeUntilRegen = 0;
			e.damage(world, world.getDamageSources().playerAttack(player), damage);
			Vec3d c = e.getBoundingBox().getCenter();
			for (int i = 0; i <= 10; i++) {
				Vec3d p = eye.lerp(c, i / 10.0);
				world.spawnParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
			Fx.slash(world, c, c.subtract(eye), 0xFFFFFF, 2.6F, world.getRandom().nextInt(80) - 40, 6, 0);
		}
		Phantoms.Ghost big = Fx.slash(world, eye, player.getRotationVector(), CYAN, BladeConfig.TEMPO_RADIUS * 2.2F, 0, 9, 0);
		float base = player.getYaw();
		big.step = g -> g.rot = Fx.flat(base + 360 * g.progress(), 0);
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xC0FFFFFF, 8);
		world.playSound(null, eye.x, eye.y, eye.z, RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 1.3F, 0.6F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_TEMPO_FLASH.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.8F, 12));
	}
}
