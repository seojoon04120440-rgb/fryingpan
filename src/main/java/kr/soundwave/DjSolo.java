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
 * DJ 궁극기 헤드라이너 라이브 드롭 (7.5초). 들고 다니면 먼저 그 자리에 컨트롤러를 펼친다.
 * 비트(박마다 둘레 고리, 엇박마다 큰 구슬) → 스크래치(2틱마다 앞쪽 적을 쫓는 구슬) → 신스 리드(4틱마다 연쇄 구슬 + 반 마디 큰 폭발)
 * → 빌드업(좁혀 드는 고리, 끌어당김) → 드롭(거대한 폭발 + 앞으로 연쇄 폭발 + 박마다 쿵).
 * 연주자와 들은 파티원: 계속 회복 + 재생 + 신속(이동 속도) + 성급함 II(공격 속도), 둘레 적 공명 1초마다 증폭.
 */
public final class DjSolo {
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

	private DjSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DjSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SHOWS.clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!DjSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < DjSkills.soloReady(player, DjSkills.performing(player))) {
			return false;
		}
		if (!DjSkills.standing(player) && !DjSkills.deploy(world, player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = DjSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		DjSkills.startSolo(player, now, performance);
		DjSkills.play(world, player, DjSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.DJ_SOLO);
		show.rings.add(WaveFx.field(world, () -> DjSkills.floor(player).add(0.0, 0.1, 0.0), (float) DjConfig.SOLO_RANGE * 2.0F,
				DjConfig.SOLO_TICKS));
		buff(show);
		DjSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!DjSkills.holding(player) || !DjSkills.standing(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= DjConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				DjSkills.sync(player);
			}
			if (t % 20 == 10 && !show.performance) {
				for (LivingEntity target : GuitarSkills.targets(show.world, player, player.getPos(), DjConfig.SOLO_RANGE)) {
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
		for (PlayerEntity p : DjSkills.listeners(show.player)) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 1, true, true));
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = DjSkills.floor(player);
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d deck = home.add(look.multiply(0.9)).add(0.0, 1.0, 0.0);
		if (t == DjConfig.SOLO_DROP) {
			Instruments.heal(world, player, DjConfig.HEAL_SOLO_FINALE, true);
		} else if (t % 16 == 0 && t < DjConfig.SOLO_BUILD_END) {
			Instruments.heal(world, player, DjConfig.HEAL_SOLO_BAR, true);
		} else if (t % 4 == 0) {
			Instruments.heal(world, player, DjConfig.HEAL_SOLO_TICK, true);
		}
		if (t < DjConfig.SOLO_BEAT_END) {
			if (t % 8 == 0) { // 박마다 킥: 바닥 고리
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, 10.0F, 9, new Quaternionf());
			} else if (t % 8 == 4) { // 엇박 화음: 큰 구슬
				orb(show, (t / 8 % 2 == 0 ? -1 : 1) * 18.0F, 1.6, DjConfig.SOLO_BIG_DAMAGE, 2.4, 1);
			}
		} else if (t < DjConfig.SOLO_SCRATCH_END) {
			if (t % 2 == 0) { // 스크래치: 앞쪽 적을 쫓는 구슬
				orb(show, MathHelper.sin(t * 0.7F) * 28.0F, 2.0, DjConfig.SOLO_ORB_DAMAGE, 1.4, 0);
			}
			if (t % 8 == 0) {
				WaveFx.ring(world, deck, 0.6F, 5.0F, 7, ViolinSkills.facing(look));
			}
		} else if (t < DjConfig.SOLO_LEAD_END) {
			if (t % 4 == 0) { // 신스 리드: 연쇄 구슬
				orb(show, MathHelper.sin(t * 0.5F) * 32.0F, 1.8, DjConfig.SOLO_ORB_DAMAGE, 1.6, 2);
			}
			if ((t - DjConfig.SOLO_SCRATCH_END) % 16 == 0) { // 반 마디 큰 폭발
				WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 1.0F, 14.0F, 10, new Quaternionf());
				if (!show.performance) {
					Vec3d front = deck.add(look.multiply(3.0));
					WaveFx.burst(world, front, 2.4, 4, true);
					for (LivingEntity target : GuitarSkills.targets(world, player, front, 3.0)) {
						ViolinSkills.strike(world, player, target, DjConfig.SOLO_BIG_DAMAGE, 1);
					}
				}
			}
		} else if (t < DjConfig.SOLO_BUILD_END) {
			if (t % 3 == 0) { // 빌드업: 좁혀 드는 고리 + 끌어당김
				float k = (t - DjConfig.SOLO_LEAD_END) / (float) (DjConfig.SOLO_BUILD_END - DjConfig.SOLO_LEAD_END);
				WaveFx.ring(world, home.add(0.0, 0.2 + k * 2.0, 0.0), (float) DjConfig.SOLO_RANGE * 2.0F, 1.5F, 6,
						new Quaternionf());
				world.spawnParticles(ParticleTypes.END_ROD, deck.x, deck.y + 0.5, deck.z, 3 + (int) (k * 8), 0.4, 0.2, 0.4, 0.04);
				if (!show.performance) {
					for (LivingEntity target : GuitarSkills.targets(world, player, home, DjConfig.SOLO_RANGE)) {
						target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 2));
						Vec3d pull = home.subtract(target.getPos()).multiply(1.0, 0.0, 1.0);
						if (pull.lengthSquared() > 9.0) {
							target.addVelocity(pull.normalize().multiply(0.1));
							target.velocityModified = true;
						}
					}
				}
			}
		} else if (t >= DjConfig.SOLO_DROP && t <= DjConfig.SOLO_DROP + 24) {
			int k = t - DjConfig.SOLO_DROP;
			if (k == 0) { // 드롭: 거대한 폭발
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) DjConfig.SOLO_RANGE * 3.0F, 18, new Quaternionf());
				WaveFx.ring(world, deck, 1.0F, 16.0F, 14, ViolinSkills.facing(look));
				if (show.performance) {
					WaveFx.sparkle(world, deck, 3.5, 2);
					return;
				}
				WaveFx.burst(world, home.add(0.0, 1.0, 0.0), 5.0, 7, true);
				for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 1.0, 0.0), 7.0)) {
					if (ViolinSkills.strike(world, player, target, DjConfig.SOLO_DROP_DAMAGE, 2)) {
						GuitarSkills.push(target, home, 1.2F);
						target.addVelocity(0.0, 0.5, 0.0);
						target.velocityModified = true;
					}
				}
			}
			if (k <= 10 && k % 2 == 0 && !show.performance) { // 앞으로 연쇄 폭발 6번
				Vec3d at = home.add(look.multiply(2.5 + k * 1.1)).add(0.0, 1.0, 0.0);
				WaveFx.burst(world, at, 2.6, 4, true);
				for (LivingEntity target : GuitarSkills.targets(world, player, at, 3.0)) {
					if (ViolinSkills.strike(world, player, target, DjConfig.SOLO_CHAIN_DAMAGE, 1)) {
						GuitarSkills.push(target, at, 0.8F);
						target.addVelocity(0.0, 0.4, 0.0);
						target.velocityModified = true;
					}
				}
			} else if (k % 8 == 0) { // 드롭 뒤 박마다 쿵
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, 12.0F, 9, new Quaternionf());
			}
		}
	}

	/** 덱 앞에서 구슬 하나 (가장 가까운 앞쪽 적을 쫓는다, chain 번 옆 적에게 옮겨 붙는다). 공연 모드는 음표만. */
	private static void orb(Show show, float spread, double speed, float damage, double radius, int chain) {
		PlayerEntity player = show.player;
		Vec3d from = DjSkills.floor(player).add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(1.2)).add(0.0, 1.3, 0.0);
		Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(player.getPitch(), -20.0F, 20.0F), player.getYaw() + spread);
		if (show.performance) {
			Vec3d at = from.add(dir.multiply(1.5));
			show.world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, show.world.random.nextDouble());
			return;
		}
		Vec3d look = player.getRotationVec(1.0F);
		LivingEntity target = GuitarSkills.targets(show.world, player, player.getEyePos(), DjConfig.SOLO_RANGE).stream()
				.filter(e -> e.getEyePos().subtract(player.getEyePos()).normalize().dotProduct(look) > 0.3)
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player))).orElse(null);
		ViolinSkills.Orb orb = ViolinSkills.launch(show.world, player, from, dir.multiply(speed), 22, radius, damage, 1,
				radius > 2.0);
		if (orb != null) {
			orb.homing = target;
			orb.chain = chain;
		}
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		DjSkills.endSolo(show.player);
		if (early) {
			Instruments.stop(show.player, DjSounds.SOLO);
		}
		DjSkills.sync(show.player);
	}
}
