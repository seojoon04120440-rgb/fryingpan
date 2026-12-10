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
import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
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
 * Lv.3 전방 대시 참격 (웅크리고 우클릭): 바라보는 방향(수평)으로 약 7블록 돌진하며 길 위의 대상을 한 번씩 벤다.
 * 돌진하는 동안 무적. 벽에 막히면 멈춘다. 플레이어 움직임은 클라이언트가 계산하므로 서버가 매 틱 속도를 보내 밀어 준다.
 */
public class DashSlash extends SkillSession {
	private final Vec3d dir;
	private final Set<UUID> hit = new HashSet<>();
	private final int color;
	private Vec3d last;

	public DashSlash(ServerPlayerEntity player, int slot) {
		super(slot);
		float yaw = player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		this.dir = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
		BladeData data = BladeProgress.get(player.getMainHandStack());
		this.color = colorOf(data);
		this.last = player.getPos();
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getY() + 1, player.getZ(), RelicSounds.DASH, SoundCategory.PLAYERS, 1.0F,
				1.0F);
		RelicNet.sendToSelfAndTracking(player, new RelicNet.MotionPayload(player.getId(), Motion.LV3_DASH.ordinal(), false));
		RelicNet.send(player, new RelicNet.ShakePayload(0.18F, 6));
		player.stopUsingItem();
		kr.relic.fx.Fx.glow(world, player.getPos().add(0, 1.0, 0), color, 2.2F, 6);
		kr.relic.fx.Fx.shockwave(world, player.getPos(), color, 0.6F, 3.0F, 6);
	}

	/** 단계·분기의 색 (Lv.3 청록, Lv.4+ 분기 색) */
	public static int colorOf(BladeData data) {
		return colorOf(data, 0x45E8FF);
	}

	/** Lv.3 미만이면 fallback */
	public static int colorOf(BladeData data, int fallback) {
		if (data.path().isPresent() && data.level() >= 4) {
			return data.path().get().color;
		}
		return data.level() >= 3 ? 0x45E8FF : fallback;
	}

	@Override
	public boolean invulnerable() {
		return true;
	}

	@Override
	protected boolean step(ServerPlayerEntity player, ItemStack blade) {
		ServerWorld world = player.getServerWorld();
		if (tick <= BladeConfig.DASH_TICKS) {
			double up = player.isOnGround() ? 0.05 : Math.min(0.0, player.getVelocity().y);
			player.setVelocity(dir.x * BladeConfig.DASH_SPEED, up, dir.z * BladeConfig.DASH_SPEED);
			player.velocityModified = true;
			player.fallDistance = 0.0F;
		}
		// 잔상
		Vec3d now = player.getPos();
		for (int i = 0; i <= 4; i++) {
			Vec3d p = last.lerp(now, i / 4.0).add(0, 1.0, 0);
			world.spawnParticles(new DustParticleEffect(color, 1.4F), p.x, p.y, p.z, 2, 0.15, 0.4, 0.15, 0.0);
		}
		world.spawnParticles(ParticleTypes.END_ROD, now.x, now.y + 1.0, now.z, 2, 0.2, 0.3, 0.2, 0.02);
		if (now.squaredDistanceTo(last) > 0.04) {
			kr.relic.fx.Fx.streak(world, last.add(0, 1.0, 0), now.add(0, 1.0, 0), color, 1.4F, 6);
		}
		// 길 위의 대상 (한 번씩)
		for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class,
				player.getBoundingBox().union(player.getBoundingBox().offset(last.subtract(now))).expand(BladeConfig.DASH_HIT_RADIUS),
				e -> Targets.isSwingTarget(e, player) && !hit.contains(e.getUuid()))) {
			hit.add(target.getUuid());
			if (target.damage(world, world.getDamageSources().playerAttack(player), BladeConfig.DASH_DAMAGE)) {
				target.takeKnockback(0.45, -dir.z * (hit.size() % 2 == 0 ? 1 : -1), dir.x * (hit.size() % 2 == 0 ? 1 : -1));
				Vec3d c = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				world.spawnParticles(new DustParticleEffect(color, 1.8F), c.x, c.y, c.z, 10, 0.3, 0.4, 0.3, 0.0);
				world.playSound(null, c.x, c.y, c.z, RelicSounds.WAVE_SLASH, SoundCategory.PLAYERS, 0.7F, 1.4F);
				kr.relic.fx.Fx.slash(world, c, dir, color, 2.4F, world.getRandom().nextBoolean() ? 30 : -30, 6, 0);
				kr.relic.blade.StyleMeter.add(player, kr.relic.blade.StyleMeter.Act.DASH);
				kr.relic.blade.BladeCombat.bond(player, player.getMainHandStack(), kr.relic.blade.Bond.DASH_HIT);
			}
		}
		last = now;
		boolean blocked = tick > 2 && player.horizontalCollision;
		return tick < BladeConfig.DASH_TICKS + 2 && !blocked;
	}

	@Override
	protected void end(ServerPlayerEntity player, boolean cancelled) {
		// 미끄러지지 않게 멈춘다
		player.setVelocity(dir.x * 0.15, Math.min(0.0, player.getVelocity().y), dir.z * 0.15);
		player.velocityModified = true;
		BladeCombat.markDashEnd(player);
		kr.relic.fx.Fx.slash(player.getServerWorld(), player.getPos().add(dir.multiply(0.8)).add(0, 1.0, 0), dir, color, 2.8F, 0, 6, 1.0);
		ItemStack blade = BladeCombat.heldBlade(player);
		if (blade.isEmpty()) {
			return;
		}
		int hits = hit.size();
		BladeData data = BladeCombat.award(player, blade, 2 + hits * 2,
				log -> log.add(CombatLog.Stat.DASHES).add(CombatLog.Stat.HITS, hits));
		DialogueManager.say(player, data, DialogueTrigger.DASH);
	}
}
