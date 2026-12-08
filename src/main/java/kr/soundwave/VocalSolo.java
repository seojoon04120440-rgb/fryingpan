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
 * 보컬 궁극기 심포닉 보컬 피날레 (7.5초). 들고 다니면 먼저 그 자리에 마이크 스탠드를 세운다.
 * 코러스 + 비트박스(박마다 넓은 바닥 고리, 엇박 큰 구슬) → 리드 선율(구슬 + 연쇄 구슬, 반 마디 큰 폭발) → 멜리스마 런(좁혀 드는 고리)
 * → 최고음 (거대한 폭발 + 앞으로 넓게 연쇄 폭발). 일렉기타·베이스보다 넓은 영역 (반경 18).
 * 연주자와 들은 파티원: 계속 회복 + 재생 + 힘(공격력) + 저항(사기), 둘레 적 공명 1초마다 증폭.
 */
public final class VocalSolo {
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

	private VocalSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(VocalSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SHOWS.clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!VocalSkills.holding(player) || playing(player) || player.isUsingItem()
				|| now < VocalSkills.soloReady(player, VocalSkills.performing(player))) {
			return false;
		}
		if (!VocalSkills.standing(player) && !VocalSkills.deploy(world, player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = VocalSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		VocalSkills.startSolo(player, now, performance);
		VocalSkills.play(world, player, VocalSounds.SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VOCAL_SOLO);
		show.rings.add(WaveFx.field(world, () -> VocalSkills.floor(player).add(0.0, 0.1, 0.0), (float) VocalConfig.SOLO_RANGE * 2.0F,
				VocalConfig.SOLO_TICKS));
		buff(show);
		VocalSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!VocalSkills.holding(player) || !VocalSkills.standing(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= VocalConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			if (t > 0) {
				step(show, t);
			}
			if (t % 10 == 0) {
				buff(show);
				VocalSkills.sync(player);
			}
			if (t % 20 == 10 && !show.performance) {
				for (LivingEntity target : GuitarSkills.targets(show.world, player, player.getPos(), VocalConfig.SOLO_RANGE)) {
					if (Resonance.stacks(target) > 0) {
						Resonance.add(target, 1);
						Vec3d c = target.getBoundingBox().getCenter();
						show.world.spawnParticles(WaveFx.PALE, c.x, c.y + 0.6, c.z, 4, 0.2, 0.2, 0.2, 0.0);
					}
				}
			}
		}
	}

	/** 연주자와 들은 파티원: 재생 + 힘(공격력) + 저항(사기) */
	private static void buff(Show show) {
		for (PlayerEntity p : VocalSkills.listeners(show.player)) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 0, true, true));
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = VocalSkills.floor(player);
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d deck = home.add(look.multiply(0.9)).add(0.0, 1.0, 0.0);
		if (t == VocalConfig.SOLO_FINALE) {
			Instruments.heal(world, player, VocalConfig.HEAL_SOLO_FINALE, true);
		} else if (t % 16 == 0 && t < VocalConfig.SOLO_RUN_END) {
			Instruments.heal(world, player, VocalConfig.HEAL_SOLO_BAR, true);
		} else if (t % 4 == 0) {
			Instruments.heal(world, player, VocalConfig.HEAL_SOLO_TICK, true);
		}
		if (t < VocalConfig.SOLO_CHOIR_END) {
			if (t % 8 == 0) { // 박마다 비트박스 킥: 넓은 바닥 고리
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, 10.0F, 9, new Quaternionf());
			} else if (t % 8 == 4) { // 엇박 코러스: 큰 구슬
				orb(show, (t / 8 % 2 == 0 ? -1 : 1) * 18.0F, 1.6, VocalConfig.SOLO_BIG_DAMAGE, 2.4, 1);
			}
		} else if (t < VocalConfig.SOLO_VERSE_END) {
			if (t % 2 == 0) { // 리드 선율: 앞쪽 적을 쫓는 구슬
				orb(show, MathHelper.sin(t * 0.7F) * 28.0F, 2.0, VocalConfig.SOLO_ORB_DAMAGE, 1.4, 0);
			}
			if (t % 8 == 0) {
				WaveFx.ring(world, deck, 0.6F, 5.0F, 7, ViolinSkills.facing(look));
			}
		} else if (t < VocalConfig.SOLO_MELODY_END) {
			if (t % 4 == 0) { // 선율: 연쇄 구슬
				orb(show, MathHelper.sin(t * 0.5F) * 32.0F, 1.8, VocalConfig.SOLO_ORB_DAMAGE, 1.6, 2);
			}
			if ((t - VocalConfig.SOLO_VERSE_END) % 16 == 0) { // 반 마디 큰 폭발
				WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 1.0F, 14.0F, 10, new Quaternionf());
				if (!show.performance) {
					Vec3d front = deck.add(look.multiply(3.0));
					WaveFx.burst(world, front, 2.4, 4, true);
					for (LivingEntity target : GuitarSkills.targets(world, player, front, 3.0)) {
						ViolinSkills.strike(world, player, target, VocalConfig.SOLO_BIG_DAMAGE, 1);
					}
				}
			}
		} else if (t < VocalConfig.SOLO_RUN_END) {
			if (t % 3 == 0) { // 멜리스마 런: 좁혀 드는 고리, 둘레에 공명
				float k = (t - VocalConfig.SOLO_MELODY_END) / (float) (VocalConfig.SOLO_RUN_END - VocalConfig.SOLO_MELODY_END);
				WaveFx.ring(world, home.add(0.0, 0.2 + k * 2.0, 0.0), (float) VocalConfig.SOLO_RANGE * 2.0F, 1.5F, 6,
						new Quaternionf());
				world.spawnParticles(ParticleTypes.END_ROD, deck.x, deck.y + 0.5, deck.z, 3 + (int) (k * 8), 0.4, 0.2, 0.4, 0.04);
				if (!show.performance) {
					for (LivingEntity target : GuitarSkills.targets(world, player, home, VocalConfig.SOLO_RANGE)) {
						ViolinSkills.strike(world, player, target, 1.0F, t % 6 == 0 ? 1 : 0);
					}
				}
			}
		} else if (t >= VocalConfig.SOLO_FINALE && t <= VocalConfig.SOLO_FINALE + 24) {
			int k = t - VocalConfig.SOLO_FINALE;
			if (k == 0) { // 최고음: 거대한 폭발
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 2.0F, (float) VocalConfig.SOLO_RANGE * 3.0F, 18, new Quaternionf());
				WaveFx.ring(world, deck, 1.0F, 16.0F, 14, ViolinSkills.facing(look));
				if (show.performance) {
					WaveFx.sparkle(world, deck, 3.5, 2);
					return;
				}
				WaveFx.burst(world, home.add(0.0, 1.0, 0.0), 5.0, 7, true);
				for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 1.0, 0.0), 7.0)) {
					if (ViolinSkills.strike(world, player, target, VocalConfig.SOLO_FINALE_DAMAGE, 2)) {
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
					if (ViolinSkills.strike(world, player, target, VocalConfig.SOLO_CHAIN_DAMAGE, 1)) {
						GuitarSkills.push(target, at, 0.8F);
						target.addVelocity(0.0, 0.4, 0.0);
						target.velocityModified = true;
					}
				}
			} else if (k % 8 == 0) { // 최고음 뒤 박마다 고리
				WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, 12.0F, 9, new Quaternionf());
			}
		}
	}

	/** 스탠드 앞에서 구슬 하나 (가장 가까운 앞쪽 적을 쫓는다, chain 번 옆 적에게 옮겨 붙는다). 공연 모드는 음표만. */
	private static void orb(Show show, float spread, double speed, float damage, double radius, int chain) {
		PlayerEntity player = show.player;
		Vec3d from = VocalSkills.floor(player).add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(1.2)).add(0.0, 1.3, 0.0);
		Vec3d dir = Vec3d.fromPolar(MathHelper.clamp(player.getPitch(), -20.0F, 20.0F), player.getYaw() + spread);
		if (show.performance) {
			Vec3d at = from.add(dir.multiply(1.5));
			show.world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, show.world.random.nextDouble());
			return;
		}
		Vec3d look = player.getRotationVec(1.0F);
		LivingEntity target = GuitarSkills.targets(show.world, player, player.getEyePos(), VocalConfig.SOLO_RANGE).stream()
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
		VocalSkills.endSolo(show.player);
		if (early) {
			Instruments.stop(show.player, VocalSounds.SOLO);
		}
		VocalSkills.sync(show.player);
	}
}
