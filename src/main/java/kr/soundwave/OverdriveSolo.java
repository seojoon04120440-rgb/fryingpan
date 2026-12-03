package kr.soundwave;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 궁극기 오버드라이브 솔로: 백색 교향곡. 약 7초 동안 실제 속주 솔로가 울리고,
 * 8분음표 박자마다 주변 곳곳에서 하얀 음파 구슬이 터진다. 다이브 봄 동안 적을 끌어당기고,
 * 마지막 풀 코드에 맞춰 초대형 순백 구체가 폭발한다.
 */
public final class OverdriveSolo {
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

	private OverdriveSolo() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(OverdriveSolo::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SHOWS.clear());
	}

	public static boolean playing(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		if (!GuitarSkills.holding(player) || playing(player) || now < GuitarSkills.soloReady(player)) {
			return false;
		}
		Inspect.cancel(player);
		boolean performance = GuitarSkills.performing(player);
		Show show = new Show(world, player, now, performance);
		SHOWS.add(show);
		// 공연 모드는 솔로가 끝나면 바로 다시 칠 수 있다.
		GuitarSkills.setSolo(player, now, now + (performance ? GuitarConfig.SOLO_TICKS : GuitarConfig.SOLO_COOLDOWN));
		GuitarSkills.play(world, player, GuitarSounds.OVERDRIVE_SOLO, 3.0F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SOLO);
		// 시전자 둘레에 순백의 주파수 파동 고리와 공명 결계
		float range = (float) GuitarConfig.SOLO_RANGE * 2.0F;
		show.rings.add(WaveFx.field(world, () -> player.getPos().add(0.0, 0.1, 0.0), range, GuitarConfig.SOLO_TICKS));
		show.rings.add(WaveFx.field(world, () -> player.getPos().add(0.0, 1.1, 0.0), 3.2F, GuitarConfig.SOLO_TICKS));
		WaveFx.ring(world, player.getPos().add(0.0, 1.0, 0.0), 1.0F, range, 12, new Quaternionf());
		GuitarSkills.sync(player);
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!GuitarSkills.holding(player) || player.getWorld() != show.world) {
				stop(show, true);
				continue;
			}
			if (t >= GuitarConfig.SOLO_TICKS) {
				stop(show, false);
				continue;
			}
			step(show, t);
			if (t % 10 == 0) {
				GuitarSkills.sync(player);
			}
		}
	}

	private static void step(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = player.getPos();
		// 솔로를 들은 파티원: 마디마다 회복, 피날레에 크게 회복 (공연 모드도 같다)
		if (t > 0 && t < GuitarConfig.SOLO_SHRED_END && t % (GuitarConfig.SOLO_BEAT * 4) == 0) {
			Instruments.heal(world, player, GuitarConfig.HEAL_SOLO_BAR, true);
		} else if (t == GuitarConfig.SOLO_FINALE) {
			Instruments.heal(world, player, GuitarConfig.HEAL_SOLO_FINALE, true);
		}
		if (show.performance) {
			stage(show, t);
			return;
		}
		if (t > 0 && t < GuitarConfig.SOLO_SHRED_END && t % GuitarConfig.SOLO_BEAT == 0) {
			// 속주: 8분음표마다 구슬, 마디의 첫 박(16틱)마다 큰 구슬
			boolean down = t % (GuitarConfig.SOLO_BEAT * 4) == 0;
			double radius = down ? 3.0 : 1.9;
			Vec3d at = beatSpot(world, player, t);
			WaveFx.burst(world, at, radius, down ? 4 : 2, false);
			for (LivingEntity target : GuitarSkills.targets(world, player, at, radius)) {
				if (GuitarSkills.hit(world, player, target, GuitarSkills.SONIC,
						down ? GuitarConfig.SOLO_DOWNBEAT_DAMAGE : GuitarConfig.SOLO_BEAT_DAMAGE)) {
					GuitarSkills.push(target, at, down ? 0.45F : 0.2F);
					Resonance.add(target, 1);
				}
			}
		} else if (t >= GuitarConfig.SOLO_SHRED_END && t < GuitarConfig.SOLO_DIVE_END) {
			// 와미바 다이브 봄: 음이 곤두박질치며 주변 적을 시전자 쪽으로 빨아들인다.
			if (t % 3 == 0) {
				float k = (t - GuitarConfig.SOLO_SHRED_END) / (float) (GuitarConfig.SOLO_DIVE_END - GuitarConfig.SOLO_SHRED_END);
				float d = (float) GuitarConfig.SOLO_RANGE * 2.0F * (1.0F - k * 0.8F);
				WaveFx.ring(world, home.add(0.0, 0.6 + k, 0.0), d, d * 0.25F, 6, new Quaternionf());
			}
			for (LivingEntity target : GuitarSkills.targets(world, player, home, GuitarConfig.SOLO_RANGE)) {
				Vec3d pull = home.subtract(target.getPos());
				if (pull.lengthSquared() > 2.5 && !target.isSpectator()) {
					target.addVelocity(pull.normalize().multiply(0.09));
					target.velocityModified = true;
				}
			}
		} else if (t == GuitarConfig.SOLO_FINALE) {
			// 피날레: 초대형 순백 구체가 시전자를 중심으로 터진다.
			Vec3d c = home.add(0.0, 1.0, 0.0);
			double radius = GuitarConfig.SOLO_FINALE_RADIUS;
			GuitarSkills.detonate(world, player, home, radius, 0.0F);
			WaveFx.burst(world, c, radius, 8, true);
			WaveFx.ring(world, c, 2.0F, (float) radius * 3.2F, 18, new Quaternionf());
			for (LivingEntity target : GuitarSkills.targets(world, player, c, radius)) {
				if (GuitarSkills.hit(world, player, target, GuitarSkills.SONIC, GuitarConfig.SOLO_FINALE_DAMAGE)) {
					GuitarSkills.push(target, home, 1.6F);
					target.addVelocity(0.0, 0.45, 0.0);
				}
			}
		}
	}

	/** 공연 모드: 박자에 맞춘 빛의 무대 (피해·끌어당김 없음) */
	private static void stage(Show show, int t) {
		ServerWorld world = show.world;
		PlayerEntity player = show.player;
		Vec3d home = player.getPos();
		if (t > 0 && t < GuitarConfig.SOLO_SHRED_END && t % GuitarConfig.SOLO_BEAT == 0) {
			boolean down = t % (GuitarConfig.SOLO_BEAT * 4) == 0;
			double a = t * 0.9;
			double r = 2.0 + (t / GuitarConfig.SOLO_BEAT % 3);
			Vec3d at = home.add(Math.cos(a) * r, 0.2, Math.sin(a) * r);
			WaveFx.ring(world, at, 0.3F, down ? 3.2F : 1.8F, 8, new Quaternionf());
			world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, at.x, at.y + 0.6, at.z, down ? 8 : 3,
					0.3, 0.5, 0.3, 0.05);
			if (down) {
				world.spawnParticles(net.minecraft.particle.ParticleTypes.NOTE, home.x, home.y + 2.4, home.z, 3, 0.8,
						0.3, 0.8, world.random.nextDouble());
			}
		} else if (t >= GuitarConfig.SOLO_SHRED_END && t < GuitarConfig.SOLO_DIVE_END && t % 3 == 0) {
			float k = (t - GuitarConfig.SOLO_SHRED_END) / (float) (GuitarConfig.SOLO_DIVE_END - GuitarConfig.SOLO_SHRED_END);
			float d = 9.0F * (1.0F - k * 0.8F);
			WaveFx.ring(world, home.add(0.0, 0.6 + k, 0.0), d, d * 0.25F, 6, new Quaternionf());
		} else if (t == GuitarConfig.SOLO_FINALE) {
			Vec3d c = home.add(0.0, 1.0, 0.0);
			WaveFx.ring(world, c, 1.0F, 14.0F, 18, new Quaternionf());
			WaveFx.ring(world, c, 1.0F, 10.0F, 16, new Quaternionf().rotationX((float) (Math.PI / 2)));
			WaveFx.sparkle(world, c, 3.5, 2);
		}
	}

	/** 공연 모드로 바꾸면 남은 솔로 대기를 공연 모드 기준(솔로 길이)으로 줄인다. */
	static void shortenCooldown(ServerWorld world, PlayerEntity player) {
		int now = GuitarSkills.now(world);
		int ready = GuitarSkills.soloReady(player);
		int start = Math.max(GuitarSkills.soloStart(player), ready - GuitarConfig.SOLO_COOLDOWN);
		if (ready > now) {
			GuitarSkills.setSolo(player, GuitarSkills.soloStart(player), Math.min(ready, start + GuitarConfig.SOLO_TICKS));
		}
	}

	/** 박자마다 터질 자리: 범위 안의 적을 돌아가며 노리고, 없으면 시전자 둘레 곳곳 */
	private static Vec3d beatSpot(ServerWorld world, PlayerEntity player, int t) {
		List<LivingEntity> foes = GuitarSkills.targets(world, player, player.getPos(), GuitarConfig.SOLO_RANGE);
		if (!foes.isEmpty()) {
			LivingEntity target = foes.get((t / GuitarConfig.SOLO_BEAT) % foes.size());
			return target.getPos().add(0.0, target.getHeight() * 0.5, 0.0);
		}
		double angle = t * 0.9 + world.random.nextDouble();
		double r = 3.0 + world.random.nextDouble() * (GuitarConfig.SOLO_RANGE - 4.0);
		return player.getPos().add(Math.cos(angle) * r, 0.8 + world.random.nextDouble() * 1.6, Math.sin(angle) * r);
	}

	private static void stop(Show show, boolean early) {
		SHOWS.remove(show);
		show.rings.forEach(WaveFx.Fx::kill);
		GuitarSkills.setSolo(show.player, -1, -1);
		if (early) { // 기타를 내려놓으면 솔로도 멈춘다.
			StopSoundS2CPacket packet = new StopSoundS2CPacket(GuitarSounds.OVERDRIVE_SOLO.id(), SoundCategory.PLAYERS);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(show.player)) {
				viewer.networkHandler.sendPacket(packet);
			}
			if (show.player instanceof ServerPlayerEntity self) {
				self.networkHandler.sendPacket(packet);
			}
		}
		GuitarSkills.sync(show.player);
	}

	public static void clear() {
		SHOWS.clear();
	}
}
