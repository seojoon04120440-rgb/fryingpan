package kr.relic.skill;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.Motion;
import kr.relic.fx.Fx;
import kr.relic.fx.Phantoms;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

/**
 * Lv.5 공허 두 번째 궁극기 [사건의 지평선] (웅크리고 X): 8초 동안 주인 둘레 6블록이 공허의 경계가 된다.
 * 안에 든 적은 0.5초마다 1.5씩 빨려 나가고(그 절반을 주인이 회복), 날아드는 투사체는 삼켜져 충전이 된다.
 * 끝나면 모은 것을 한꺼번에 터뜨린다 (8 + 충전당 0.3).
 */
public class EventHorizon extends SkillSession {
	private static final int VIOLET = 0xB060FF;
	private int charge;
	private int eaten;

	public EventHorizon(ServerPlayerEntity player, int slot, int charge) {
		super(slot);
		this.charge = charge;
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.ULT_ABSORB, SoundCategory.PLAYERS, 1.5F, 0.7F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.ULT2_ABSORB.ordinal(), false));
		Fx.screen(player, RelicNet.ScreenFxPayload.PULSE, 0xA08030FF, BladeConfig.HORIZON_TICKS);
		Phantoms.Ghost rim = Fx.circle(world, Phantoms.Kind.RUNE, player.getPos(), VIOLET, BladeConfig.HORIZON_RADIUS * 2.1F,
				BladeConfig.HORIZON_TICKS, 3.0F);
		rim.step = g -> {
			g.pos = player.getPos().add(0, 0.06, 0);
			g.rot = new org.joml.Quaternionf().rotationX((float) (-Math.PI / 2)).rotateZ(3.0F * 2 * (float) Math.PI * g.progress());
		};
		Phantoms.Ghost core = Phantoms.spawn(world, Phantoms.Kind.VOID, 0xFFFFFF, player.getPos().add(0, 3.2, 0), new org.joml.Quaternionf(),
				1.6F, BladeConfig.HORIZON_TICKS, true);
		core.step = g -> g.pos = player.getPos().add(0, 3.2 + 0.15 * Math.sin(g.age * 0.2), 0);
		ItemStack blade = BladeCombat.heldBlade(player);
		if (!blade.isEmpty()) {
			BladeProgress.set(blade, BladeProgress.get(blade).withCharge(0));
		}
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		Vec3d c = player.getPos();
		double r = BladeConfig.HORIZON_RADIUS;
		for (ProjectileEntity p : world.getEntitiesByClass(ProjectileEntity.class, player.getBoundingBox().expand(r),
				p -> p.getOwner() != player && p.getPos().distanceTo(c) <= r)) {
			Fx.spark(world, p.getPos(), VIOLET, 1.0F, 4);
			p.discard();
			charge += 3;
			eaten++;
		}
		// 지평선 안쪽으로 끌어당긴다 (보스 제외)
		for (LivingEntity e : Targets.enemiesAround(player, c, r + 2)) {
			Vec3d pull = c.subtract(e.getPos());
			if (!Targets.isBoss(e) && pull.lengthSquared() > 2.25) {
				e.addVelocity(pull.normalize().multiply(0.07));
				e.velocityModified = true;
			}
		}
		if (tick % 10 == 0) {
			DamageSource source = world.getDamageSources().indirectMagic(player, player);
			float drained = 0;
			for (LivingEntity e : Targets.enemiesAround(player, c, r)) {
				float before = e.getHealth();
				e.timeUntilRegen = 0;
				e.damage(world, source, BladeConfig.HORIZON_DRAIN);
				e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 12, 1, false, false));
				drained += Math.max(0, before - e.getHealth());
				Fx.streak(world, e.getBoundingBox().getCenter(), c.add(0, 1.2, 0), VIOLET, 0.4F, 6);
			}
			if (drained > 0) {
				player.heal(drained * 0.5F);
				charge += Math.round(drained);
			}
		}
		if (tick >= BladeConfig.HORIZON_TICKS) {
			burst(player, world);
			return false;
		}
		return true;
	}

	private void burst(ServerPlayerEntity player, ServerWorld world) {
		Vec3d c = player.getPos();
		float damage = BladeConfig.HORIZON_BURST + charge * 0.3F;
		DamageSource source = world.getDamageSources().indirectMagic(player, player);
		for (LivingEntity e : Targets.enemiesAround(player, c, BladeConfig.HORIZON_RADIUS + 1)) {
			e.timeUntilRegen = 0;
			e.damage(world, source, damage);
			if (!Targets.isBoss(e)) {
				Vec3d away = e.getPos().subtract(c);
				e.takeKnockback(1.2, -away.x, -away.z);
			}
		}
		Fx.glow(world, c.add(0, 1.2, 0), 0xE0B0FF, 10.0F, 10);
		Fx.shockwave(world, c, VIOLET, 1.0F, BladeConfig.HORIZON_RADIUS * 2.6F, 12);
		world.playSound(null, c.x, c.y + 1, c.z, RelicSounds.EVOLVE_BURST, SoundCategory.PLAYERS, 1.4F, 0.6F);
		RelicNet.send(player, new RelicNet.ShakePayload(0.9F, 14));
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0xB0B060FF, 10);
	}

	public int charge() {
		return charge;
	}

	public int eaten() {
		return eaten;
	}
}
