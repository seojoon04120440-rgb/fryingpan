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
 * 드럼은 스틱 돌리기(0~36틱) → 스틱으로 1-2-3-4 카운트(40·48·56·64틱) → 가벼운 반짝임.
 * 바이올린은 활에 송진 문지르기(4~28틱) → 개방현 G·D·A·E 튕기기(36·42·48·54틱) → A 현 한 번 긋기(60틱~), 84틱.
 * 알토 색소폰은 입에서 떼어 키를 하나씩 눌러 보고(6~22틱) → 마우스피스·리드 살피기(28~35틱) → 다시 물고 리드 확인(40틱)
 * → 테스트 톤 A4(50틱) → 옥타브 A5 + 짧은 릭(62틱~), 80틱.
 * 보컬은 마이크를 톡톡 두드리고 (4·9틱) '음-' → 발성 스케일 → '아-', 80틱. 스탠드 앞에서는 하지 않는다.
 * DJ 는 런치패드를 눈앞으로 들어 8x8 을 핑거 드러밍 (6틱부터 2틱마다 16타, 40틱 코드), 80틱. 펼친 덱 앞에서는 하지 않는다.
 * 피해는 없다. 좌클릭·우클릭·솔로를 쓰면 그 자리에서 끊기고 바로 그 동작으로 넘어간다.
 */
public final class Inspect {
	public static final int TUNE_AT = 24;
	public static final int TUNED_AT = 56;
	public static final int CHECK_AT = 61;
	public static final int LENGTH = 80;

	public static final int COUNT_AT = 40;

	public static final int SYNTH_CHECK_AT = 8;

	public static final int VIOLIN_LENGTH = 84;

	private record Show(ServerWorld world, PlayerEntity player, int start, boolean bass, boolean drum, boolean synth,
			boolean violin, boolean alto, boolean dj, boolean vocal) {
		boolean holding() {
			return this.vocal ? VocalSkills.holding(this.player) && !VocalSkills.standing(this.player)
					: this.dj ? DjSkills.holding(this.player) && !DjSkills.standing(this.player)
					: this.alto ? AltoSaxSkills.holding(this.player)
					: this.violin ? ViolinSkills.holding(this.player)
					: this.synth ? SynthSkills.holding(this.player) && !SynthSkills.standing(this.player)
					: this.drum ? DrumSkills.holding(this.player)
					: this.bass ? BassSkills.holding(this.player) : GuitarSkills.holding(this.player);
		}

		int length() {
			return this.violin ? VIOLIN_LENGTH : LENGTH;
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
				|| BassSolo.playing(player) || DrumSolo.playing(player) || SynthSolo.playing(player)
				|| ViolinSolo.playing(player) || AltoSaxSolo.playing(player) || DjSolo.playing(player)
				|| VocalSolo.playing(player) || SynthSkills.standing(player) || DjSkills.standing(player)
				|| VocalSkills.standing(player)) {
			return false;
		}
		boolean bass = BassSkills.holding(player);
		boolean drum = DrumSkills.holding(player);
		boolean synth = SynthSkills.holding(player);
		boolean violin = ViolinSkills.holding(player);
		boolean alto = AltoSaxSkills.holding(player);
		boolean dj = DjSkills.holding(player);
		boolean vocal = VocalSkills.holding(player);
		SHOWS.add(new Show(world, player, GuitarSkills.now(world), bass, drum, synth, violin, alto, dj, vocal));
		if (vocal) {
			VocalSkills.play(world, player, VocalSounds.INSPECT, 1.4F, 1.0F);
		} else if (dj) {
			DjSkills.play(world, player, DjSounds.INSPECT, 1.3F, 1.0F);
		} else if (violin) {
			ViolinSkills.play(world, player, ViolinSounds.TUNE, 1.3F, 1.0F);
		} else if (alto) {
			AltoSaxSkills.play(world, player, AltoSaxSounds.INSPECT, 1.4F, 1.0F);
		}
		GuitarSkills.anim(player, vocal ? GuitarAnim.VOCAL_INSPECT : dj ? GuitarAnim.DJ_INSPECT
				: alto ? GuitarAnim.ALTO_INSPECT
				: violin ? GuitarAnim.VIOLIN_INSPECT
				: synth ? GuitarAnim.SYNTH_INSPECT : drum ? GuitarAnim.DRUM_INSPECT
				: bass ? GuitarAnim.BASS_INSPECT : GuitarAnim.INSPECT);
		return true;
	}

	/** 전투 조작이 들어오면 바로 끊는다 (이미 울리던 튜닝·확인 소리도 멈춘다). */
	public static void cancel(PlayerEntity player) {
		for (Show show : List.copyOf(SHOWS)) {
			if (show.player == player) {
				SHOWS.remove(show);
				int t = GuitarSkills.now(show.world) - show.start;
				if (show.vocal) {
					stopSound(player, VocalSounds.INSPECT);
				} else if (show.dj) {
					stopSound(player, DjSounds.INSPECT);
				} else if (show.alto) {
					stopSound(player, AltoSaxSounds.INSPECT);
				} else if (show.violin) {
					stopSound(player, ViolinSounds.TUNE);
				} else if (show.synth) {
					if (t >= SYNTH_CHECK_AT) {
						stopSound(player, SynthSounds.CHECK);
					}
				} else if (show.drum) {
					if (t >= COUNT_AT) {
						stopSound(player, DrumSounds.STICK_COUNT);
					}
				} else if (t >= TUNE_AT) {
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
			if (!show.holding() || player.getWorld() != show.world || t > show.length()) {
				if (t <= show.length()) {
					cancel(player);
				} else {
					SHOWS.remove(show);
				}
				continue;
			}
			ServerWorld world = show.world;
			if (show.violin) {
				violin(world, player, t);
				continue;
			}
			if (show.alto) {
				alto(world, player, t);
				continue;
			}
			if (show.vocal) {
				if (t == 4 || t == 9) { // 마이크 톡톡
					Vec3d mic = around(player, -0.1, 1.45, 0.5);
					world.spawnParticles(WaveFx.PALE, mic.x, mic.y, mic.z, 2, 0.04, 0.04, 0.04, 0.0);
				} else if (t >= 20 && t <= 52 && t % 4 == 0) { // 발성 스케일: 음표
					Vec3d mouth = around(player, 0.0, 1.55, 0.45);
					world.spawnParticles(ParticleTypes.NOTE, mouth.x, mouth.y + 0.3, mouth.z, 1, 0.05, 0.05, 0.05, (t - 20) / 40.0);
				} else if (t == 58) {
					WaveFx.burst(world, around(player, 0.0, 1.5, 0.7), 0.6, 3, false);
				}
				continue;
			}
			if (show.dj) {
				if (t >= 6 && t <= 36 && t % 2 == 0) { // 패드를 두드릴 때마다 색 빛 대신 하얀 알갱이
					Vec3d pad = around(player, -0.05, 1.2, 0.55);
					world.spawnParticles(WaveFx.PALE, pad.x, pad.y, pad.z, 1, 0.08, 0.03, 0.08, 0.0);
				} else if (t == 40) {
					WaveFx.burst(world, around(player, -0.05, 1.2, 0.6), 0.6, 3, false);
				}
				continue;
			}
			if (show.synth) {
				if (t == SYNTH_CHECK_AT) {
					SynthSkills.play(world, player, SynthSounds.CHECK, 1.3F, 1.0F);
				} else if (t >= 29 && t <= 44 && t % 2 == 1) { // 패드를 두드릴 때마다 작은 빛
					Vec3d pad = around(player, -0.05, 1.15, 0.55);
					world.spawnParticles(WaveFx.PALE, pad.x, pad.y, pad.z, 2, 0.05, 0.03, 0.05, 0.0);
				}
				continue;
			}
			if (show.drum) {
				drum(world, player, t);
				continue;
			}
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

	/** 드럼: 스틱을 손가락 위로 돌리다가(휙 소리) 머리 위에서 스틱 카운트 1-2-3-4, 마지막에 가벼운 반짝임 */
	private static void drum(ServerWorld world, PlayerEntity player, int t) {
		if (t == 8 || t == 22) {
			Vec3d hands = around(player, 0.0, 1.3, 0.45);
			world.spawnParticles(ParticleTypes.END_ROD, hands.x, hands.y, hands.z, 2, 0.15, 0.05, 0.15, 0.01);
		} else if (t == COUNT_AT) {
			DrumSkills.play(world, player, DrumSounds.STICK_COUNT, 1.4F, 1.0F);
		}
		if (t >= COUNT_AT && t <= COUNT_AT + 24 && (t - COUNT_AT) % 8 == 0) {
			Vec3d top = around(player, 0.0, 2.25, 0.25);
			world.spawnParticles(WaveFx.PALE, top.x, top.y, top.z, 3 + (t - COUNT_AT) / 8, 0.06, 0.06, 0.06, 0.0);
		}
		if (t == COUNT_AT + 30) {
			WaveFx.burst(world, around(player, 0.0, 1.0, 0.55), 0.7, 3, false);
		}
	}

	/** 바이올린: 송진 가루가 날리고, 개방현을 튕길 때마다 활 앞에 작은 빛, 마지막에 가벼운 하얀 고리 */
	private static void violin(ServerWorld world, PlayerEntity player, int t) {
		if (t >= 4 && t <= 28 && t % 6 == 4) {
			Vec3d rosin = around(player, 0.12, 0.98, 0.45);
			world.spawnParticles(WaveFx.PALE, rosin.x, rosin.y, rosin.z, 3, 0.12, 0.03, 0.12, 0.0);
		} else if (t >= 36 && t <= 54 && (t - 36) % 6 == 0) {
			Vec3d string = ViolinSkills.bowPoint(player);
			world.spawnParticles(ParticleTypes.NOTE, string.x, string.y + 0.3, string.z, 1, 0.05, 0.05, 0.05,
					(t - 36) / 24.0);
		} else if (t == 62) {
			WaveFx.burst(world, ViolinSkills.bowPoint(player).add(0.0, 0.1, 0.0), 0.6, 3, false);
		}
	}

	/** 알토 색소폰: 키를 누를 때마다 작은 빛, 리드 확인·테스트 톤에 음표, 옥타브에서 가벼운 하얀 고리 */
	private static void alto(ServerWorld world, PlayerEntity player, int t) {
		if (t >= 6 && t <= 22 && (t - 6) % 4 == 0) {
			Vec3d keys = around(player, -0.1, 1.05, 0.5);
			world.spawnParticles(WaveFx.PALE, keys.x, keys.y, keys.z, 2, 0.05, 0.05, 0.05, 0.0);
		} else if (t == 40 || t == 50) {
			Vec3d bell = AltoSaxSkills.bell(player);
			world.spawnParticles(ParticleTypes.NOTE, bell.x, bell.y + 0.4, bell.z, 1, 0.05, 0.05, 0.05, t / 80.0);
		} else if (t == 62) {
			WaveFx.burst(world, AltoSaxSkills.bell(player).add(0.0, 0.2, 0.0), 0.6, 3, false);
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
