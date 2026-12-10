package kr.relic.skill;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.CombatLog;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.fx.Phantoms;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Lv.4 속성 흡수 궁극기 [공허 포식]: 조준한 곳(18블록)에 블랙홀. 3초 동안 둘레 7블록의 적을 빨아들이며 0.5초마다
 * 방어구 무시 2 피해, 끝에 붕괴하며 10 + 충전당 0.2 피해, 준 피해의 25% 만큼 주인 회복(최대 10). 충전은 모두 쓴다.
 * 던져 놓은 기술이라 무기를 바꿔 들어도 끝까지 간다.
 */
public class VoidDevour extends SkillSession {
	private static final int VIOLET = 0xB060FF;
	private final Vec3d center;
	private final int charge;
	private float dealt;

	public VoidDevour(ServerPlayerEntity player, int slot, int charge) {
		super(slot);
		this.charge = charge;
		this.center = aim(player);
		ServerWorld world = player.getServerWorld();
		world.playSound(null, center.x, center.y, center.z, RelicSounds.ULT_ABSORB, SoundCategory.PLAYERS, 1.4F, 1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT_ABSORB.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.3F, 10));
		Phantoms.Ghost core = Phantoms.spawn(world, Phantoms.Kind.VOID, 0xFFFFFF, center, new org.joml.Quaternionf(), 3.0F,
				BladeConfig.ABSORB_TICKS, true);
		core.fade = 6;
		core.step = g -> g.size = 3.0F + 0.35F * (float) Math.sin(g.age * 0.6);
		Phantoms.Ghost halo = Fx.glow(world, center, VIOLET, 7.0F, BladeConfig.ABSORB_TICKS);
		halo.fade = 8;
		for (int k = 0; k < 2; k++) {
			float tilt = k == 0 ? 0.5F : -0.7F;
			float spin = k == 0 ? 2.0F : -1.5F;
			Phantoms.Ghost ring = Phantoms.spawn(world, Phantoms.Kind.RUNE, VIOLET, center, new org.joml.Quaternionf(), 5.5F + k * 1.5F,
					BladeConfig.ABSORB_TICKS, false);
			ring.fade = 6;
			ring.step = g -> g.rot = new org.joml.Quaternionf().rotationX((float) (-Math.PI / 2) + tilt)
					.rotateZ(spin * (float) Math.PI * 2 * g.progress());
		}
		Fx.screen(player, RelicNet.ScreenFxPayload.PULSE, 0x909040FF, BladeConfig.ABSORB_TICKS);
		// 충전은 시작할 때 쓴다
		ItemStack blade = BladeCombat.heldBlade(player);
		if (!blade.isEmpty()) {
			BladeProgress.set(blade, BladeProgress.get(blade).withCharge(0));
		}
	}

	public Vec3d center() {
		return center;
	}

	/** 조준한 블록 앞 또는 최대 거리 */
	static Vec3d aim(ServerPlayerEntity player) {
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVector().multiply(BladeConfig.ABSORB_RANGE));
		BlockHitResult hit = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		Vec3d at = hit.getType() == HitResult.Type.MISS ? end : hit.getPos().subtract(player.getRotationVector().multiply(0.5));
		return at.add(0, 1.0, 0);
	}

	@Override
	public boolean survivesSwap() {
		return true;
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		DamageSource source = world.getDamageSources().indirectMagic(player, player);
		for (LivingEntity e : Targets.enemiesAround(player, center, BladeConfig.ABSORB_RADIUS)) {
			Vec3d pull = center.subtract(e.getBoundingBox().getCenter());
			double d = pull.length();
			if (!Targets.isBoss(e) && d > 0.6) {
				Vec3d v = pull.normalize().multiply(Math.min(0.45, 0.12 + 0.5 / Math.max(1.0, d)));
				e.setVelocity(e.getVelocity().multiply(0.6).add(v));
				e.velocityModified = true;
				e.fallDistance = 0.0F;
			}
			if (tick % 10 == 0) {
				e.timeUntilRegen = 0;
				float before = e.getHealth();
				e.damage(world, source, BladeConfig.ABSORB_TICK_DAMAGE);
				dealt += Math.max(0, before - e.getHealth());
			}
		}
		// 블랙홀: 검은 핵 + 빨려 드는 보랏빛 나선
		world.spawnParticles(new DustParticleEffect(0x050008, 2.6F), center.x, center.y, center.z, 6, 0.18, 0.18, 0.18, 0.0);
		for (int arm = 0; arm < 3; arm++) {
			double a = tick * 0.35 + arm * MathHelper.TAU / 3;
			double rr = 2.6 + Math.sin(tick * 0.2 + arm) * 0.8;
			world.spawnParticles(new DustParticleEffect(VIOLET, 1.1F), center.x + Math.cos(a) * rr, center.y + Math.sin(a * 0.5) * 0.4,
					center.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
		}
		world.spawnParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 8, 1.6, 1.0, 1.6, 0.6);
		if (tick % 15 == 0) {
			world.playSound(null, center.x, center.y, center.z, RelicSounds.BOOT_WAIT, SoundCategory.PLAYERS, 0.9F, 0.5F);
		}
		if (tick >= BladeConfig.ABSORB_TICKS) {
			collapse(player, world, source);
			return false;
		}
		return true;
	}

	private void collapse(ServerPlayerEntity player, ServerWorld world, DamageSource source) {
		float damage = BladeConfig.ABSORB_FINISH_DAMAGE + charge * BladeConfig.ABSORB_PER_CHARGE;
		for (LivingEntity e : Targets.enemiesAround(player, center, 4.5)) {
			e.timeUntilRegen = 0;
			float before = e.getHealth();
			e.damage(world, source, damage);
			dealt += Math.max(0, before - e.getHealth());
			if (!Targets.isBoss(e)) {
				Vec3d away = e.getPos().subtract(center);
				e.takeKnockback(1.0, -away.x, -away.z);
			}
		}
		player.heal(Math.min(10.0F, dealt * 0.25F));
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
		Fx.glow(world, center, 0xE0B0FF, 9.0F, 8);
		Fx.shockwave(world, center.subtract(0, 1.0, 0), VIOLET, 1.0F, 12.0F, 12);
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0x90B060FF, 8);
		world.spawnParticles(new DustParticleEffect(VIOLET, 2.0F), center.x, center.y, center.z, 60, 1.6, 1.2, 1.6, 0.0);
		world.playSound(null, center.x, center.y, center.z, RelicSounds.EVOLVE_BURST, SoundCategory.PLAYERS, 1.2F, 0.7F);
		RelicNet.send(player, new RelicNet.ShakePayload(0.7F, 14));
		ItemStack blade = BladeCombat.heldBlade(player);
		if (!blade.isEmpty()) {
			BladeCombat.award(player, blade, 0, log -> log.add(CombatLog.Stat.ABSORBS, 5));
		}
	}
}
