package kr.relic.skill;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.CombatLog;
import kr.relic.blade.Motion;
import kr.relic.blade.StyleMeter;
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.fx.Fx;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 발도 일섬 (Lv.2+): 우클릭(패링 자세)을 1.5초 이상 누르고 있다가 떼면, 앞 8블록 직선을 한 번에 벤다.
 * 9 + 단계당 1.5 피해, 짧게 앞으로 미끄러진다. 패링으로 받아낸 뒤 그대로 차지해서 쏘는 흐름을 노린 기술.
 */
public final class IaiSlash {
	private IaiSlash() {
	}

	public static int fire(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		BladeData data = BladeProgress.get(blade);
		int color = DashSlash.colorOf(data, 0xFFFFFF);
		float yaw = player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		Vec3d dir = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
		Vec3d start = player.getPos().add(0, 1.0, 0);
		Vec3d end = start.add(dir.multiply(BladeConfig.IAI_RANGE));
		float damage = BladeConfig.IAI_DAMAGE + data.level() * BladeConfig.IAI_PER_LEVEL;
		Set<UUID> hit = new HashSet<>();
		for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, new Box(start, end).expand(1.3),
				e -> Targets.isSwingTarget(e, player))) {
			if (BladeCombatAccess.distanceToSegment(e.getBoundingBox().getCenter(), start, end) > 1.3 + e.getWidth() / 2) {
				continue;
			}
			e.timeUntilRegen = 0;
			if (e.damage(world, world.getDamageSources().playerAttack(player), damage)) {
				hit.add(e.getUuid());
				Vec3d c = e.getBoundingBox().getCenter();
				Fx.slash(world, c, dir, 0xFFFFFF, 2.0F, world.getRandom().nextInt(60) - 30, 5, 0);
			}
		}
		player.setVelocity(dir.x * 0.9, 0.05, dir.z * 0.9);
		player.velocityModified = true;
		Fx.streak(world, start, end, color, 1.2F, 8);
		Fx.slash(world, start.add(dir.multiply(1.5)), dir, color, 3.2F, -8, 7, BladeConfig.IAI_RANGE - 2.5);
		Fx.screen(player, RelicNet.ScreenFxPayload.FLASH, 0x50FFFFFF, 4);
		world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 1.2F, 1.5F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.IAI.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.35F, 6));
		StyleMeter.add(player, StyleMeter.Act.IAI);
		int n = hit.size();
		BladeData after = BladeCombat.award(player, blade, 3 + n * 3, log -> log.add(CombatLog.Stat.HITS, n));
		DialogueManager.say(player, after, DialogueTrigger.IAI);
		return n;
	}

	/** BladeCombat 의 선분 거리 계산을 빌려 쓴다 */
	static final class BladeCombatAccess {
		static double distanceToSegment(Vec3d p, Vec3d a, Vec3d b) {
			Vec3d ab = b.subtract(a);
			double len = ab.lengthSquared();
			if (len < 1.0E-6) {
				return p.distanceTo(a);
			}
			double t = MathHelper.clamp(p.subtract(a).dotProduct(ab) / len, 0.0, 1.0);
			return p.distanceTo(a.add(ab.multiply(t)));
		}
	}
}
