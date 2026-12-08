package kr.soundwave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import kr.soundwave.party.Party;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 알토 색소폰: 밴드 프런트의 브라스. 넥 스트랩으로 몸 앞에 걸고 두 손으로 쥐어 분다.
 * 좌클릭 스타카토 브라스 샷(앞으로 빠르고 경쾌한 하얀 구슬, 공명 스택), 우클릭 탭 브라스 블래스트(앞 가까이 하얀 고리로
 * 다가온 적을 세게 밀쳐 내고 파티원 즉시 회복), 우클릭 홀드 오버블로우 → 떼면 앞으로 꿰뚫으며 적을 밀어내는 하얀 선율 파동,
 * [H] 알토 브라스 피날레 (AltoSaxSolo). 하얀 구슬·선 파동은 바이올린과 같은 것을 쓴다 (ViolinSkills.shoot / beam).
 */
public final class AltoSaxSkills {
	public static final class State {
		public int note;
		int lastNote = -10000;
		int blastReady;
		int waveReady;
		public int charge;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private AltoSaxSkills() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (AltoSaxSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, AltoSaxSounds.STACCATO[on ? 3 : 0], 1.0F, 1.0F);
		sync(player);
		return true;
	}

	/** 벨 입구 (몸 앞 오른쪽 아래) */
	static Vec3d bell(PlayerEntity player) {
		return Inspect.around(player, -0.35, 1.0, 0.55);
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: 스타카토 A4→C5→D5→E5. 앞으로 빠르고 경쾌한 하얀 구슬, 4번째는 둣 강화탄 (크게 터지고 공명 2겹). */
	public static boolean staccato(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.isUsingItem() || now - s.lastNote < AltoSaxConfig.STACCATO_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > AltoSaxConfig.STACCATO_KEEP) {
			s.note = 0;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		int i = s.note;
		s.note = (i + 1) % AltoSaxSounds.STACCATO.length;
		boolean doit = i == AltoSaxSounds.STACCATO.length - 1;
		play(world, player, AltoSaxSounds.STACCATO[i], doit ? 2.0F : 1.6F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.ALTO_STACCATO + i);
		Vec3d at = bell(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 0.3, at.z, 1, 0.1, 0.1, 0.1, i / 4.0);
			if (doit) {
				ViolinSkills.stage(world, player, 2.0F);
			}
			sync(player);
			return true;
		}
		world.spawnParticles(WaveFx.PALE, at.x, at.y, at.z, 3, 0.15, 0.15, 0.15, 0.0);
		ViolinSkills.shoot(world, player, player.getRotationVec(1.0F), AltoSaxConfig.STACCATO_SPEED, AltoSaxConfig.STACCATO_RANGE,
				doit ? AltoSaxConfig.DOIT_RADIUS : AltoSaxConfig.STACCATO_RADIUS,
				doit ? AltoSaxConfig.DOIT_DAMAGE : AltoSaxConfig.STACCATO_DAMAGE, doit ? 2 : 1, doit);
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭

	/** 우클릭 탭: 브라스 블래스트. 앞 가까이에 하얀 고리를 터뜨려 다가온 적을 세게 밀쳐 내고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean blast(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.blastReady) {
			return false;
		}
		s.blastReady = now + AltoSaxConfig.BLAST_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, AltoSaxSounds.BLAST, 2.2F, 1.0F);
		Instruments.heal(world, player, AltoSaxConfig.HEAL_BLAST, true);
		GuitarSkills.anim(player, GuitarAnim.ALTO_BLAST);
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d at = GuitarSkills.aimPoint(world, player, AltoSaxConfig.BLAST_AHEAD);
		float size = (float) AltoSaxConfig.BLAST_RADIUS * 2.0F;
		WaveFx.ring(world, at, 0.6F, size * 1.3F, 8, ViolinSkills.facing(look));
		WaveFx.ring(world, at.add(look.multiply(0.8)), 0.4F, size, 7, ViolinSkills.facing(look));
		WaveFx.ring(world, player.getPos().add(0.0, 0.12, 0.0), 0.6F, size, 9, new Quaternionf());
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 0.5, at.z, 3, 0.6, 0.3, 0.6, world.random.nextDouble());
			sync(player);
			return true;
		}
		WaveFx.burst(world, at, AltoSaxConfig.BLAST_RADIUS * 0.45, 3, true);
		Vec3d from = player.getPos();
		for (LivingEntity target : GuitarSkills.targets(world, player, at, AltoSaxConfig.BLAST_RADIUS,
				GuitarSkills.aimed(world, player, AltoSaxConfig.BLAST_AHEAD + AltoSaxConfig.BLAST_RADIUS))) {
			if (ViolinSkills.strike(world, player, target, AltoSaxConfig.BLAST_DAMAGE, 1)) {
				GuitarSkills.push(target, from, AltoSaxConfig.BLAST_KNOCKBACK);
				target.addVelocity(0.0, 0.35, 0.0);
				target.velocityModified = true;
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 오버블로우. 숨을 몰아넣어 에너지를 모은다 (벨 앞에 하얀 고리가 감긴다). */
	public static void overblow(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || heldTicks < AltoSaxConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - AltoSaxConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.charge = 0;
			Inspect.cancel(player);
		}
		if (t % 60 == 0) {
			Instruments.hum(world, player, AltoSaxSounds.CHARGE, 1.5F, 1.0F, healOf(AltoSaxSounds.CHARGE));
		}
		if (t % AltoSaxConfig.CHARGE_INTERVAL != 0) {
			return;
		}
		if (s.charge < AltoSaxConfig.CHARGE_MAX) {
			s.charge++;
			sync(player);
		}
		Vec3d c = bell(player);
		float k = s.charge / (float) AltoSaxConfig.CHARGE_MAX;
		WaveFx.ring(world, c, 1.8F + 1.6F * k, 0.3F, 6, ViolinSkills.facing(player.getRotationVec(1.0F)));
		world.spawnParticles(WaveFx.PALE, c.x, c.y, c.z, 2 + s.charge, 0.35, 0.3, 0.35, 0.0);
		if (s.charge == AltoSaxConfig.CHARGE_MAX && t % 12 == 0) {
			world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.04);
		}
	}

	/** 우클릭을 떼는 순간: 모은 숨을 앞으로 꿰뚫으며 적을 밀어내는 하얀 선율 파동으로 내뿜는다. */
	public static int wave(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.waveReady) {
			return 0;
		}
		s.waveReady = now + AltoSaxConfig.WAVE_COOLDOWN;
		Inspect.cancel(player);
		int charge = s.charge;
		s.charge = 0;
		play(world, player, AltoSaxSounds.WAVE, 2.3F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.ALTO_WAVE);
		int hits = ViolinSkills.beam(world, player, player.getEyePos().add(0.0, -0.4, 0.0), player.getRotationVec(1.0F),
				AltoSaxConfig.WAVE_LENGTH + charge * AltoSaxConfig.WAVE_LENGTH_PER, AltoSaxConfig.WAVE_WIDTH,
				AltoSaxConfig.WAVE_DAMAGE + charge * AltoSaxConfig.WAVE_DAMAGE_PER,
				charge >= AltoSaxConfig.CHARGE_MAX / 2 ? 2 : 1, DistortionGuitarItem.performance(player.getMainHandStack()),
				AltoSaxConfig.WAVE_PUSH + charge * AltoSaxConfig.WAVE_PUSH_PER);
		sync(player);
		return hits;
	}

	// ------------------------------------------------------------------ 공통

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == AltoSaxSounds.CHARGE) {
			return AltoSaxConfig.HEAL_CHARGE;
		}
		if (sound == AltoSaxSounds.WAVE || sound == AltoSaxSounds.INSPECT) {
			return AltoSaxConfig.HEAL_BIG;
		}
		if (sound == AltoSaxSounds.SOLO || sound == AltoSaxSounds.BLAST) {
			return 0.0F; // 블래스트는 따로 크게, 솔로는 틱마다
		}
		return AltoSaxConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 128 = 알토 색소폰) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean flowing = now - s.lastNote <= AltoSaxConfig.STACCATO_KEEP;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, AltoSaxConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(flowing ? s.note : 0, s.charge,
				(performing(player) ? 2 : 0) | 128, Math.max(0, s.blastReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + AltoSaxConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + AltoSaxConfig.SOLO_TICKS) : now + AltoSaxConfig.SOLO_COOLDOWN;
	}

	static void endSolo(PlayerEntity player) {
		state(player).soloStart = -1;
	}

	static int soloReady(PlayerEntity player, boolean performance) {
		State s = state(player);
		return performance ? s.stageReady : s.soloReady;
	}

	static List<PlayerEntity> listeners(PlayerEntity player) {
		List<PlayerEntity> list = new ArrayList<>(Party.nearbyAllies(player, Instruments.HEAR_RANGE));
		list.add(player);
		return list;
	}
}
