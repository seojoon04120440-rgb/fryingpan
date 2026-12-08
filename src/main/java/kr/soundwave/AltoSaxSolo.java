package kr.soundwave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 알토 색소폰 궁극기 알토 브라스 피날레 (7.5초): 그루비한 알토 솔로.
 * 엇박 리프(4틱마다 좌우로 구슬) → 블루스 벤드(8틱마다 큰 구슬 + 앞으로 퍼지는 고리) → 16분음표 런(2틱마다 앞쪽 적을 쫓아가
 * 터지고 옆 적에게 옮겨 붙는 구슬) → 트릴(좁혀 드는 고리) → 알티시모(큰 폭발 + 앞쪽 적마다 구슬).
 * 연주자와 들은 파티원: 계속 회복 + 재생 + 신속(이동 속도) + 성급함(공격 속도), 그리고 공명 효율 상승
 * (솔로 구슬은 공명 2겹, 둘레 적의 공명이 1초마다 한 겹씩 증폭).
 */
public final class AltoSaxSolo {
	private static final class Show {
		final ServerWorld world;
		final PlayerEntity player;
		final int start;
		final boolean performance;
		final List<WaveFx.Fx> rings = new ArrayList<>();

		Show(ServerWorld world, PlayerEntity player, int start, boolean performance) {
			this.world = world;
			this.player = player;
			this.start = start;
			this.performance = performance;
		}
	}

	private static final List<Show> SHOWS = new ArrayList<>();

	private AltoSaxSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(AltoSaxSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SHOWS.clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!AltoSaxSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < AltoSaxSkills.soloReady(player, AltoSaxSkills.performing(player))) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = AltoSaxSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		AltoSaxSkills.startSolo(player, now, performance);
		AltoSaxSkills.play(world, player, AltoSaxSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.ALTO_SOLO);
		show.rings.add(WaveFx.field(world, () -> player.getPos().add(0.0, 0.1, 0.0), (float) AltoSaxConfig.SOLO_RANGE,
				AltoSaxConfig.SOLO_TICKS));
		buff(show);
		AltoSaxSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!AltoSaxSkills.holding(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= AltoSaxConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				AltoSaxSkills.sync(player);
			}
			if (t % 20 == 10 && !show.performance) {
				for (LivingEntity target : GuitarSkills.targets(show.world, player, player.getPos(), AltoSaxConfig.SOLO_RANGE)) {
					if (Resonance.stacks(target) > 0) {
						Resonance.add(target, 1);
						Vec3d c = target.getBoundingBox().getCenter();
						show.world.spawnParticles(WaveFx.PALE, c.x, c.y + 0.6, c.z, 4, 0.2, 0.2, 0.2, 0.0);
					}
				}
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 신속 + 성급함 II */
	private static void buff(Show show) {
		for (PlayerEntity p : AltoSaxSkills.listeners(show.player)) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 1, true, true));
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = player.getPos();
		Vec3d bell = AltoSaxSkills.bell(player);
		if (t == AltoSaxConfig.SOLO_FINALE) {
			Instruments.heal(world, player, AltoSaxConfig.HEAL_SOLO_FINALE, true);
		} else if (t % 16 == 0 && t < AltoSaxConfig.SOLO_TRILL_END) {
			Instruments.heal(world, player, AltoSaxConfig.HEAL_SOLO_BAR, true);
		} else if (t % 4 == 0) {
			Instruments.heal(world, player, AltoSaxConfig.HEAL_SOLO_TICK, true);
		}
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		if (t < AltoSaxConfig.SOLO_RIFF_END) {
			if (t % 4 == 0) { // 엇박 리프: 좌우로 번갈아
				orb(show, (t / 4 % 2 == 0 ? -1 : 1) * 22.0F, 1.8, AltoSaxConfig.SOLO_ORB_DAMAGE, 1.6, 0);
			}
			if (t % 8 == 0) {
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 0.8F, 6.0F, 8, new Quaternionf());
			}
		} else if (t < AltoSaxConfig.SOLO_BEND_END) {
			if (t % 8 == 0) { // 블루스 벤드: 큰 구슬 + 앞으로 퍼지는 고리
				WaveFx.ring(world, bell, 0.6F, 7.0F, 10, ViolinSkills.facing(look));
				orb(show, 0.0F, 1.5, AltoSaxConfig.SOLO_BIG_DAMAGE, 2.6, 1);
			}
		} else if (t < AltoSaxConfig.SOLO_RUN_END) {
			if (t % 2 == 0) { // 16분음표 런: 적을 쫓아 연쇄로 터진다
				int k = (t - AltoSaxConfig.SOLO_BEND_END) / 2;
				orb(show, MathHelper.sin(k * 0.9F) * 30.0F, 1.8, AltoSaxConfig.SOLO_ORB_DAMAGE, 1.6, 2);
			}
			if ((t - AltoSaxConfig.SOLO_BEND_END) % 16 == 0) {
				WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 1.0F, 12.0F, 10, new Quaternionf());
			}
		} else if (t < AltoSaxConfig.SOLO_TRILL_END) {
			if (t % 3 == 0) { // 트릴: 바깥에서 좁혀 드는 고리
				float k = (t - AltoSaxConfig.SOLO_RUN_END) / (float) (AltoSaxConfig.SOLO_TRILL_END - AltoSaxConfig.SOLO_RUN_END);
				WaveFx.ring(world, home.add(0.0, 0.2 + k * 1.8, 0.0), (float) AltoSaxConfig.SOLO_RANGE * 1.4F, 1.2F, 6,
						new Quaternionf());
				world.spawnParticles(ParticleTypes.END_ROD, bell.x, bell.y, bell.z, 2 + (int) (k * 6), 0.3, 0.3, 0.3, 0.03);
			}
		} else if (t == AltoSaxConfig.SOLO_FINALE) { // 알티시모: 큰 폭발 + 앞쪽 적마다 구슬
			WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) AltoSaxConfig.SOLO_RANGE * 1.8F, 18, new Quaternionf());
			WaveFx.ring(world, bell, 1.0F, 12.0F, 14, ViolinSkills.facing(look));
			if (show.performance) {
				WaveFx.sparkle(world, bell, 3.0, 2);
				return;
			}
			Vec3d front = bell.add(look.multiply(2.5)).add(0.0, 0.4, 0.0);
			WaveFx.burst(world, front, 3.2, 5, true);
			for (LivingEntity target : GuitarSkills.targets(world, player, front, 3.8)) {
				if (ViolinSkills.strike(world, player, target, AltoSaxConfig.SOLO_FINALE_DAMAGE, 2)) {
					GuitarSkills.push(target, home, 1.2F);
					target.addVelocity(0.0, 0.4, 0.0);
					target.velocityModified = true;
				}
			}
			List<LivingEntity> ahead = GuitarSkills.targets(world, player, home, AltoSaxConfig.SOLO_RANGE).stream()
					.filter(e -> e.getPos().subtract(home).normalize().dotProduct(look) > 0.4)
					.sorted(Comparator.comparingDouble(e -> e.squaredDistanceTo(home))).limit(12).toList();
			for (LivingEntity target : ahead) {
				ViolinSkills.Orb orb = ViolinSkills.launch(world, player, bell,
						target.getBoundingBox().getCenter().subtract(bell).normalize().multiply(1.6), 20, 2.0,
						AltoSaxConfig.SOLO_FINALE_DAMAGE, 2, true);
				if (orb != null) {
					orb.homing = target;
					orb.turn = 0.5F;
					orb.chain = 1;
				}
			}
		}
	}

	/** 벨에서 앞쪽으로 구슬 하나 (가장 가까운 앞쪽 적을 쫓는다, chain 번 옆 적에게 옮겨 붙는다). 공연 모드는 음표만. */
	private static void orb(Show show, float spread, double speed, float damage, double radius, int chain) {
		PlayerEntity player = show.player;
		Vec3d bell = AltoSaxSkills.bell(player);
		Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(player.getPitch(), -20.0F, 20.0F), player.getYaw() + spread);
		if (show.performance) {
			Vec3d at = bell.add(dir.multiply(1.5));
			show.world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, show.world.random.nextDouble());
			return;
		}
		Vec3d look = player.getRotationVec(1.0F);
		LivingEntity target = GuitarSkills.targets(show.world, player, player.getEyePos(), AltoSaxConfig.SOLO_RANGE).stream()
				.filter(e -> e.getEyePos().subtract(player.getEyePos()).normalize().dotProduct(look) > 0.3)
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player))).orElse(null);
		ViolinSkills.Orb orb = ViolinSkills.launch(show.world, player, bell, dir.multiply(speed), 22, radius, damage, 2,
				radius > 2.0);
		if (orb != null) {
			orb.homing = target;
			orb.chain = chain;
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		AltoSaxSkills.endSolo(show.player);
		if (early) {
			Instruments.stop(show.player, AltoSaxSounds.SOLO);
		}
		AltoSaxSkills.sync(show.player);
	}
}
