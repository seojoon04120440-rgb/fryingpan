package kr.soundwave;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * [I] 자세히 보기: 1단계 둘러보기(0~24틱) → 2단계 튜닝(24~56틱, 56에 음이 맞음) → 3단계 한 번 치기(61틱~).
 * 피해는 없다. 좌클릭·우클릭·솔로를 쓰면 그 자리에서 끊기고 바로 그 동작으로 넘어간다.
 */
public final class Inspect {
	public static final int TUNE_AT = 24;
	public static final int TUNED_AT = 56;
	public static final int CHECK_AT = 61;
	public static final int LENGTH = 80;

	private record Show(ServerWorld world, PlayerEntity player, int start, boolean bass) {
		boolean holding() {
			return this.bass ? BassSkills.holding(this.player) : GuitarSkills.holding(this.player);
		}
	}

	private static final List<Show> SHOWS = new ArrayList<>();

	private Inspect() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Inspect::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SHOWS.clear());
	}

	public static boolean active(PlayerEntity player) {
		return SHOWS.stream().anyMatch(show -> show.player == player);
	}

	public static boolean start(ServerWorld world, PlayerEntity player) {
		if (!Instruments.holdingAny(player) || player.isUsingItem() || active(player) || OverdriveSolo.playing(player)
				|| BassSolo.playing(player)) {
			return false;
		}
		boolean bass = BassSkills.holding(player);
		SHOWS.add(new Show(world, player, GuitarSkills.now(world), bass));
		GuitarSkills.anim(player, bass ? GuitarAnim.BASS_INSPECT : GuitarAnim.INSPECT);
		return true;
	}

	/** 전투 조작이 들어오면 바로 끊는다 (이미 울리던 튜닝·확인 소리도 멈춘다). */
	public static void cancel(PlayerEntity player) {
		for (Show show : List.copyOf(SHOWS)) {
			if (show.player == player) {
				SHOWS.remove(show);
				int t = GuitarSkills.now(show.world) - show.start;
				if (t >= TUNE_AT) {
					stopSound(player, show.bass ? BassSounds.TUNE : GuitarSounds.TUNE);
					stopSound(player, show.bass ? BassSounds.CHECK_SLAP : GuitarSounds.CHECK_STRUM);
				}
			}
		}
	}

	private static void stopSound(PlayerEntity player, SoundEvent sound) {
		StopSoundS2CPacket packet = new StopSoundS2CPacket(sound.id(), SoundCategory.PLAYERS);
		for (ServerPlayerEntity viewer : PlayerLookup.tracking(player)) {
			viewer.networkHandler.sendPacket(packet);
		}
		if (player instanceof ServerPlayerEntity self) {
			self.networkHandler.sendPacket(packet);
		}
	}

	private static void tick(MinecraftServer server) {
		for (Show show : List.copyOf(SHOWS)) {
			PlayerEntity player = show.player;
			int t = GuitarSkills.now(show.world) - show.start;
			if (!show.holding() || player.getWorld() != show.world || t > LENGTH) {
				if (t <= LENGTH) {
					cancel(player);
				} else {
					SHOWS.remove(show);
				}
				continue;
			}
			ServerWorld world = show.world;
			if (t == TUNE_AT) {
				if (show.bass) {
					BassSkills.play(world, player, BassSounds.TUNE, 1.4F, 1.0F);
				} else {
					GuitarSkills.play(world, player, GuitarSounds.TUNE, 1.2F, 1.0F);
				}
			} else if (t == TUNED_AT) {
				// 음이 맞는 순간: 헤드에서 작은 반짝임 (베이스는 헤드가 더 멀다)
				Vec3d head = show.bass ? around(player, 0.87, 1.56, 0.46) : around(player, 0.75, 1.55, 0.5);
				world.spawnParticles(ParticleTypes.END_ROD, head.x, head.y, head.z, 5, 0.08, 0.08, 0.08, 0.02);
				world.spawnParticles(WaveFx.PALE, head.x, head.y, head.z, 6, 0.12, 0.12, 0.12, 0.0);
			} else if (t == CHECK_AT) {
				// 한 번 치기: 공격 판정 없이 가벼운 하얀 음파 구슬 잔광만
				if (show.bass) {
					BassSkills.play(world, player, BassSounds.CHECK_SLAP, 1.7F, 1.0F);
				} else {
					GuitarSkills.play(world, player, GuitarSounds.CHECK_STRUM, 1.5F, 1.0F);
				}
				WaveFx.burst(world, around(player, -0.05, 0.95, 0.55), 0.7, 3, false);
			}
		}
	}

	/** 몸을 기준으로 왼쪽 left, 위 up, 앞 forward 블록 떨어진 곳 */
	static Vec3d around(PlayerEntity player, double left, double up, double forward) {
		float yaw = player.getBodyYaw() * MathHelper.RADIANS_PER_DEGREE;
		double fx = -MathHelper.sin(yaw);
		double fz = MathHelper.cos(yaw);
		return player.getPos().add(fz * left + fx * forward, up, -fx * left + fz * forward);
	}

	public static void clear() {
		SHOWS.clear();
	}
}
