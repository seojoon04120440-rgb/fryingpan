package kr.relic.skill;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.Motion;
import kr.relic.blade.StyleMeter;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.fx.Fx;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

/**
 * 추락 참격 (Lv.2+): 떨어지는 중에 웅크리면 검을 아래로 세워 내리꽂힌다. 땅에 닿는 순간 둘레 3.5블록에
 * 4 + 떨어진 높이당 1.2 (최대 18) 피해와 띄우기. 낙하 피해는 받지 않는다.
 */
public class Plunge extends SkillSession {
	private final int color;
	private float dropped;

	public Plunge(ServerPlayerEntity player, int slot) {
		super(slot);
		this.dropped = player.fallDistance;
		this.color = DashSlash.colorOf(BladeProgress.get(player.getMainHandStack()), 0xFF4030);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.PLUNGE.ordinal(), false));
		player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(), RelicSounds.DASH, SoundCategory.PLAYERS,
				0.9F, 0.6F);
	}

	@Override
	public boolean allowDamage(ServerPlayerEntity player, DamageSource source, float amount) {
		return !source.isIn(DamageTypeTags.IS_FALL);
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		if (!player.isOnGround() && tick < 60) {
			dropped = Math.max(dropped, player.fallDistance);
			player.setVelocity(player.getVelocity().x * 0.6, -1.6, player.getVelocity().z * 0.6);
			player.velocityModified = true;
			if (tick % 2 == 0) {
				Fx.streak(world, player.getPos().add(0, 2.2, 0), player.getPos().add(0, 0.6, 0), color, 0.9F, 4);
			}
			return true;
		}
		land(player, blade, dropped);
		return false;
	}

	/** 땅에 닿았다 (테스트도 바로 부른다) */
	public static void land(ServerPlayerEntity player, ItemStack blade, float dropped) {
		ServerWorld world = player.getServerWorld();
		player.fallDistance = 0.0F;
		BladeData data = BladeProgress.get(blade);
		int color = DashSlash.colorOf(data, 0xFF4030);
		float damage = Math.min(BladeConfig.PLUNGE_MAX, BladeConfig.PLUNGE_BASE + dropped * BladeConfig.PLUNGE_PER_BLOCK);
		Vec3d c = player.getPos();
		int hits = 0;
		for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(BladeConfig.PLUNGE_RADIUS, 1.5,
				BladeConfig.PLUNGE_RADIUS), e -> Targets.isSwingTarget(e, player) && e.getPos().distanceTo(c) <= BladeConfig.PLUNGE_RADIUS + 0.5)) {
			if (e.damage(world, world.getDamageSources().playerAttack(player), damage)) {
				hits++;
				if (!Targets.isBoss(e)) {
					Vec3d away = e.getPos().subtract(c);
					e.takeKnockback(0.6, -away.x, -away.z);
					e.addVelocity(0, 0.45, 0);
				}
			}
		}
		BlockState ground = world.getBlockState(player.getBlockPos().down());
		if (!ground.isAir()) {
			world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 40, 1.2, 0.1, 1.2, 0.2);
		}
		Fx.shockwave(world, c, color, 0.8F, BladeConfig.PLUNGE_RADIUS * 2.4F, 9);
		Fx.slash(world, c.add(0, 1.0, 0), player.getRotationVector(), color, 3.0F, 90, 6, 0);
		Fx.glow(world, c.add(0, 0.4, 0), color, 3.0F, 6);
		world.playSound(null, c.x, c.y, c.z, RelicSounds.STONE_CRACK, SoundCategory.PLAYERS, 1.2F, 0.7F);
		world.playSound(null, c.x, c.y, c.z, RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 1.0F, 0.6F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.PLUNGE_LAND.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(Math.min(1.0F, 0.3F + dropped * 0.06F), 10));
		StyleMeter.add(player, StyleMeter.Act.PLUNGE);
		int h = hits;
		BladeData after = BladeCombat.award(player, blade, 2 + hits * 2, log -> log.add(kr.relic.blade.CombatLog.Stat.HITS, h));
		DialogueManager.say(player, after, DialogueTrigger.PLUNGE);
	}
}
