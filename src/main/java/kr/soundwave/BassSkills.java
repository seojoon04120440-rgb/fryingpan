package kr.soundwave;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
 * 4현 헤비 베이스: 좌클릭 그루브 베이스라인, 우클릭 탭 슬랩 & 팝, 우클릭 홀드 슬랩 연타 파동 → 떼면 서브 드롭.
 * 맞은 적은 서브 진동(둔화·약화)에 걸리고, 공명 스택(다른 악기가 남긴)이 있으면 합주 공명 폭발이 터진다.
 * 기타의 공통 판정(적 고르기, 조준, 피해, 밀치기)을 그대로 쓴다.
 */
public final class BassSkills {
	/** 플레이어마다의 베이스 연주 상태 */
	public static final class State {
		public int note;
		public int groove;
		public boolean subOctave;
		int lastNote = -10000;
		int slapReady;
		int dropReady;
		/** 전투 솔로를 다시 칠 수 있는 틱 (모드를 바꿔도 줄지 않는다) */
		int soloReady;
		/** 공연 솔로(음악만)를 다시 칠 수 있는 틱 */
		int stageReady;
		int soloStart = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private BassSkills() {
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.HEAVY_BASS);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (BassSolo.playing(player)) { // 솔로 도중에는 바꿀 수 없다 (시작할 때의 모드로 끝까지 친다)
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, BassSounds.GROOVES[on ? 2 : 0], 0.8F, 1.0F);
		sync(player);
		return true;
	}

	/** 공연 모드의 빛: 발밑에서 하얀 고리가 낮게 퍼진다 (아무도 다치지 않는다). */
	static void stage(ServerWorld world, PlayerEntity player, float size) {
		Vec3d at = player.getPos().add(0.0, 0.12, 0.0);
		WaveFx.ring(world, at, 0.6F, size * 1.4F, 9, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 0.4, at.z, (int) (3 + size * 2), 0.6, 0.15, 0.6, 0.03);
		world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 2.3, at.z, 1, 0.5, 0.2, 0.5, world.random.nextDouble());
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: E1→G1→A1→C2→D2→B1 그루브. 몸 앞 지면에서 하얀 음파 구슬과 저주파 충격파 고리가 터진다. */
	public static boolean groove(ServerWorld world, PlayerEntity player) {
		if (!holding(player) || player.isUsingItem()) {
			return false;
		}
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (now - s.lastNote < BassConfig.GROOVE_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > BassConfig.GROOVE_KEEP) { // 흐름이 끊기면 처음 음부터
			s.groove = 0;
			s.note = 0;
			s.subOctave = false;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		s.groove = Math.min(BassConfig.MAX_GROOVE, s.groove + 1);
		int index = s.note;
		boolean sub = s.subOctave && index == 0;
		s.subOctave = index == BassSounds.GROOVES.length - 1;
		s.note = (index + 1) % BassSounds.GROOVES.length;

		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			play(world, player, BassSounds.GROOVES[index], sub ? 2.2F : 1.7F, 1.0F);
			stage(world, player, sub ? 5.0F : 2.4F);
			GuitarSkills.anim(player, sub ? GuitarAnim.GROOVE_BIG : GuitarAnim.GROOVE);
			sync(player);
			return true;
		}
		double radius = (sub ? BassConfig.SUB_RADIUS : BassConfig.GROOVE_RADIUS) + s.groove * BassConfig.GROOVE_RADIUS_STEP;
		float damage = (sub ? BassConfig.SUB_DAMAGE : BassConfig.GROOVE_DAMAGE) * (1.0F + s.groove * BassConfig.GROOVE_DAMAGE_STEP);
		Vec3d ground = ground(player, sub ? 1.0 : BassConfig.GROOVE_FORWARD);
		LivingEntity aim = GuitarSkills.aimed(world, player, BassConfig.GROOVE_FORWARD + radius + 1.0);
		play(world, player, BassSounds.GROOVES[index], sub ? 2.4F : 1.7F, 1.0F);
		WaveFx.burst(world, ground.add(0.0, 0.7, 0.0), radius * 0.75, sub ? 7 : 4, sub);
		WaveFx.ring(world, ground.add(0.0, 0.12, 0.0), 0.8F, (float) radius * 2.2F, sub ? 14 : 9, new Quaternionf());
		if (sub) {
			WaveFx.ring(world, ground.add(0.0, 0.12, 0.0), 0.5F, (float) radius * 1.5F, 10, new Quaternionf());
		}
		float knock = sub ? BassConfig.SUB_KNOCKBACK : BassConfig.GROOVE_KNOCKBACK;
		for (LivingEntity target : GuitarSkills.targets(world, player, ground.add(0.0, 0.8, 0.0), radius, aim)) {
			if (strike(world, player, target, damage, sub)) {
				GuitarSkills.push(target, player.getPos(), knock);
				if (sub) {
					target.addVelocity(0.0, BassConfig.SUB_LIFT, 0.0);
					target.velocityModified = true;
				}
			}
		}
		GuitarSkills.anim(player, sub ? GuitarAnim.GROOVE_BIG : GuitarAnim.GROOVE);
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭

	/** 우클릭 탭: 슬랩 & 팝. 앞쪽에 고압 백색 구체가 터져 방어를 깨뜨리고 공명 스택을 바로 터뜨린다. */
	public static boolean slap(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.slapReady) {
			return false;
		}
		s.slapReady = now + BassConfig.SLAP_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, BassSounds.SLAP_POP, 1.9F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SLAP);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 2.0F);
			sync(player);
			return true;
		}
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d center = GuitarSkills.aimPoint(world, player, BassConfig.SLAP_DISTANCE);
		LivingEntity aim = GuitarSkills.aimed(world, player, BassConfig.SLAP_DISTANCE + BassConfig.SLAP_RADIUS);
		WaveFx.burst(world, center, BassConfig.SLAP_RADIUS, 5, true);
		WaveFx.ring(world, center, 0.6F, (float) BassConfig.SLAP_RADIUS * 2.4F, 8,
				new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) look.x, (float) look.y, (float) look.z));
		world.spawnParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 12, 0.4, 0.4, 0.4, 0.12);
		for (LivingEntity target : GuitarSkills.targets(world, player, center, BassConfig.SLAP_RADIUS, aim)) {
			if (strike(world, player, target, BassConfig.SLAP_DAMAGE, true)) {
				GuitarSkills.push(target, player.getPos(), BassConfig.SLAP_KNOCKBACK);
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 박자마다 슬랩 연타 파동. 주변 적을 진동으로 끌어당긴다. */
	public static void pulse(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || heldTicks < BassConfig.TAP_TICKS
				|| (heldTicks - BassConfig.TAP_TICKS) % BassConfig.PULSE_INTERVAL != 0) {
			return;
		}
		int beat = (heldTicks - BassConfig.TAP_TICKS) / BassConfig.PULSE_INTERVAL;
		Inspect.cancel(player);
		play(world, player, BassSounds.SLAP_HIT, 1.4F, 0.97F + world.random.nextFloat() * 0.06F);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			if (beat % 2 == 0) {
				stage(world, player, 1.4F);
			}
			return;
		}
		Vec3d home = player.getPos();
		// 바깥에서 안으로 좁혀 드는 고리: 끌어당기는 진동
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), (float) BassConfig.PULSE_RANGE * 2.0F, 1.2F, 6, new Quaternionf());
		LivingEntity aim = GuitarSkills.aimed(world, player, BassConfig.PULSE_RANGE);
		for (LivingEntity target : GuitarSkills.targets(world, player, home, BassConfig.PULSE_RANGE, aim)) {
			if (strike(world, player, target, BassConfig.PULSE_DAMAGE, false)) {
				Vec3d pull = home.subtract(target.getPos());
				if (pull.horizontalLengthSquared() > 2.25) {
					Vec3d v = new Vec3d(pull.x, 0.0, pull.z).normalize().multiply(BassConfig.PULSE_PULL);
					target.setVelocity(v.x, Math.min(target.getVelocity().y, 0.1), v.z);
				} else {
					target.setVelocity(0.0, Math.min(target.getVelocity().y, 0.1), 0.0);
				}
				target.velocityModified = true;
			}
		}
	}

	/** 우클릭을 떼는 순간: 서브 드롭. 초저음 폭발로 주변 적을 띄우며 밀어낸다. */
	public static int subDrop(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || now < s.dropReady) {
			return 0;
		}
		s.dropReady = now + BassConfig.DROP_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, BassSounds.SUB_DROP, 2.4F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SUB_DROP);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.0F);
			return 0;
		}
		Vec3d home = player.getPos();
		WaveFx.burst(world, home.add(0.0, 0.8, 0.0), BassConfig.DROP_RADIUS * 0.6, 6, true);
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) BassConfig.DROP_RADIUS * 2.4F, 14, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 0.5, 0.0), 0.6F, (float) BassConfig.DROP_RADIUS * 1.5F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.3, home.z, 24, 2.0, 0.1, 2.0, 0.08);
		int launched = 0;
		LivingEntity aim = GuitarSkills.aimed(world, player, BassConfig.DROP_RADIUS);
		for (LivingEntity target : GuitarSkills.targets(world, player, home, BassConfig.DROP_RADIUS, aim)) {
			if (strike(world, player, target, BassConfig.DROP_DAMAGE, true)) {
				GuitarSkills.push(target, home, BassConfig.DROP_KNOCKBACK);
				target.addVelocity(0.0, BassConfig.DROP_LIFT, 0.0);
				target.velocityModified = true;
				launched++;
			}
		}
		return launched;
	}

	// ------------------------------------------------------------------ 공통

	/** 몸 앞 distance 블록 지면 (수평 방향) */
	static Vec3d ground(PlayerEntity player, double distance) {
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d flat = new Vec3d(look.x, 0.0, look.z);
		if (flat.lengthSquared() < 1.0E-4) {
			return player.getPos();
		}
		return player.getPos().add(flat.normalize().multiply(distance));
	}

	/**
	 * 베이스로 때린다: 맞으면 서브 진동이 걸리고, 공명 스택이 있던 적이면 합주 공명 폭발이 터진다.
	 * @param strong 슬랩·서브 옥타브·서브 드롭: 방어를 더 깨뜨리는 강한 진동
	 */
	static boolean strike(ServerWorld world, PlayerEntity owner, LivingEntity target, float amount, boolean strong) {
		boolean resonating = Resonance.stacks(target) > 0;
		if (!GuitarSkills.hit(world, owner, target, GuitarSkills.SONIC, amount)) {
			return false;
		}
		Vibration.apply(target, strong ? BassConfig.VIBRATION_STRONG_TICKS : BassConfig.VIBRATION_TICKS, strong);
		if (resonating) {
			ensemble(world, owner, target);
		}
		return true;
	}

	/** 합주 공명 폭발: 대상의 공명 스택을 모두 꺼내 그 둘레의 적에게 방어구 무시 피해 */
	public static int ensemble(ServerWorld world, PlayerEntity owner, LivingEntity target) {
		int stacks = Resonance.consume(target);
		if (stacks <= 0) {
			return 0;
		}
		Vec3d at = target.getPos().add(0.0, target.getHeight() * 0.5, 0.0);
		double radius = BassConfig.ENSEMBLE_RADIUS + stacks * 0.3;
		WaveFx.burst(world, at, radius, 4, stacks >= GuitarConfig.MAX_RESONANCE);
		WaveFx.ring(world, target.getPos().add(0.0, 0.12, 0.0), 0.6F, (float) radius * 2.2F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10 + stacks * 3, 0.5, 0.5, 0.5, 0.2);
		int hits = 0;
		List<LivingEntity> around = GuitarSkills.targets(world, owner, at, radius);
		for (LivingEntity other : around) {
			if (GuitarSkills.hit(world, owner, other, GuitarSkills.RESONANCE, stacks * BassConfig.ENSEMBLE_PER_STACK)) {
				GuitarSkills.push(other, at, 0.3F + stacks * 0.08F);
				hits++;
			}
		}
		if (target.isAlive() && !around.contains(target)) {
			// 조준한 동물처럼 범위 대상이 아니어도 스택을 가진 그 대상은 맞는다.
			GuitarSkills.hit(world, owner, target, GuitarSkills.RESONANCE, stacks * BassConfig.ENSEMBLE_PER_STACK);
			hits++;
		}
		return hits;
	}

	/** 베이스 소리: 소리마다 들은 파티원이 회복되는 양 (솔로는 박자마다 따로) */
	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == BassSounds.SLAP_HIT) {
			return BassConfig.HEAL_PULSE;
		}
		if (sound == BassSounds.SUB_DROP || sound == BassSounds.CHECK_SLAP) {
			return BassConfig.HEAL_BIG;
		}
		if (sound == BassSounds.SLAP_SOLO) {
			return 0.0F;
		}
		return BassConfig.HEAL_NOTE; // 그루브, 슬랩 & 팝, 튜닝
	}

	/** 화면 표시 갱신 (flags 4 = 베이스) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		int groove = now - s.lastNote > BassConfig.GROOVE_KEEP ? 0 : s.groove;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, BassConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(groove == 0 ? 0 : s.note, groove,
				(s.subOctave && groove > 0 ? 1 : 0) | (performing(player) ? 2 : 0) | 4, Math.max(0, s.slapReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	/**
	 * 솔로 시작: 전투 솔로는 전투 대기(BassConfig.SOLO_COOLDOWN)를 건다. 공연 솔로는 음악만이라 공연 대기(솔로 길이)만 걸고,
	 * 전투 대기는 줄이지 않는다. J 로 모드를 오가도 두 대기는 그대로라 전투 솔로 대기를 건너뛸 수 없다.
	 */
	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + BassConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + BassConfig.SOLO_TICKS) : now + BassConfig.SOLO_COOLDOWN;
	}

	static void endSolo(PlayerEntity player) {
		state(player).soloStart = -1;
	}

	/** 지금 모드에서 솔로를 다시 칠 수 있는 틱 */
	static int soloReady(PlayerEntity player, boolean performance) {
		State s = state(player);
		return performance ? s.stageReady : s.soloReady;
	}
}
