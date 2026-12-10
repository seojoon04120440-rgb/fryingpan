package kr.relic.skill;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.CombatLog;
import kr.relic.blade.EvolutionPath;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.3+ 타격 에너지 파동: 난타가 아닌 근접 적중마다 한 틱 뒤 맞은 대상에게 방어구 무시 추가 피해,
 * 둘레의 다른 대상에게 작은 피해. 처치하면 주인의 처치로 센다.
 * Lv.4 극딜은 치명타 파동 1.6배, 속성 흡수는 파동이 맞힐 때마다 회복 + 충전.
 */
public final class EnergyPulse {
	private EnergyPulse() {
	}

	/** BladeCombat.onAttack 이 부른다 (피해 처리 중이라 한 틱 미룸) */
	public static void schedule(ServerPlayerEntity player, LivingEntity target, boolean crit) {
		ServerTasks.later(1, () -> fire(player, target, crit));
	}

	public static void fire(ServerPlayerEntity player, LivingEntity target, boolean crit) {
		if (player.isRemoved() || !target.isAlive() || target.getWorld() != player.getWorld()) {
			return;
		}
		ItemStack stack = BladeCombat.heldBlade(player);
		if (stack.isEmpty() || !BladeProgress.get(stack).stage().has(BladeStage.Ability.PULSE_ON_HIT)) {
			return;
		}
		BladeData data = BladeProgress.get(stack);
		EvolutionPath path = data.level() >= BladeStage.ASCENDED.level ? data.pathOrLeaning() : null;
		ServerWorld world = player.getServerWorld();
		DamageSource source = world.getDamageSources().indirectMagic(player, player);
		float main = BladeConfig.PULSE_DAMAGE * (crit && path == EvolutionPath.FURY ? 1.6F : 1.0F);
		int hits = 0;
		int splash = 0;
		target.timeUntilRegen = 0;
		if (target.damage(world, source, main)) {
			hits++;
		}
		Vec3d c = target.getBoundingBox().getCenter();
		for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class, target.getBoundingBox().expand(BladeConfig.PULSE_RADIUS),
				e -> e != target && Targets.isSwingTarget(e, player) && e.getPos().distanceTo(target.getPos()) <= BladeConfig.PULSE_RADIUS)) {
			if (other.damage(world, source, BladeConfig.PULSE_SPLASH)) {
				hits++;
				splash++;
			}
		}
		// 파동 고리
		int color = DashSlash.colorOf(data);
		for (int i = 0; i < 16; i++) {
			double a = i / 16.0 * MathHelper.TAU;
			world.spawnParticles(new DustParticleEffect(color, 0.9F), c.x + Math.cos(a) * 1.1, c.y, c.z + Math.sin(a) * 1.1, 1, 0, 0,
					0, 0);
		}
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.2);
		kr.relic.fx.Phantoms.Ghost ring = kr.relic.fx.Phantoms.spawn(world, kr.relic.fx.Phantoms.Kind.RING, color, c,
				new org.joml.Quaternionf().rotationX((float) (-Math.PI / 2)), 0.5F, 5, false);
		ring.grow = BladeConfig.PULSE_RADIUS * 2 / 0.5F * 0.5F;
		ring.fade = 1;
		if (splash > 0) {
			kr.relic.blade.StyleMeter.add(player, kr.relic.blade.StyleMeter.Act.PULSE);
		}
		world.playSound(null, c.x, c.y, c.z, RelicSounds.PULSE, SoundCategory.PLAYERS, 0.55F, 0.9F + world.getRandom().nextFloat() * 0.3F);
		if (path == EvolutionPath.ABSORB && hits > 0) {
			player.heal(BladeConfig.ABSORB_LIFESTEAL);
			BladeProgress.set(stack, BladeProgress.get(stack).withCharge(data.charge() + 2 * hits));
		}
		// 흡수 성향: 파동이 둘레로 번진 만큼 (평범한 적중은 극딜 쪽으로 센다)
		if (splash > 0) {
			int absorbed = splash;
			BladeCombat.award(player, stack, 0, log -> log.add(CombatLog.Stat.ABSORBS, absorbed));
		}
	}
}
