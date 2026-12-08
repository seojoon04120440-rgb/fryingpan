package kr.soundwave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import kr.soundwave.party.Party;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 풀 드럼 세트. 이동 중에는 두 스틱만 들고 다니며 좌클릭으로 스틱을 맞부딪쳐 가까운 박자 파동을 낸다.
 * 우클릭으로 그 자리에 세트를 펼치고 의자에 앉으면: 좌클릭 킥 → 하이햇 → 스네어 → 하이햇 그루브, 우클릭 탭 크래시 브레이크,
 * 우클릭 홀드 드럼 롤(둔화 + 공명 스택) → 떼면 더블 킥 & 심벌 초크. 앉아 있으면 받는 피해가 줄고 잘 밀려나지 않는다.
 * 패시브 템포 마스터: 북을 칠 때마다 들은 파티원(과 자신)이 빨라진다 (이동·공격 속도). 드럼에 맞은 적에게는 공명 스택이 쌓여
 * 일렉기타·베이스가 터뜨릴 수 있다.
 */
public final class DrumSkills {
	public static final int KICK = 0;
	public static final int HAT = 1;
	public static final int SNARE = 2;
	static final Identifier SEATED = SoundwaveMod.id("drum_seated");

	/** 플레이어마다의 드럼 연주 상태 */
	public static final class State {
		public int beat;
		public int bars;
		int lastBeat = -10000;
		int clashReady;
		int crashReady;
		int chokeReady;
		int deployReady;
		int lastTempo = -10000;
		int rolls;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	private record Later(ServerWorld world, int due, Runnable action) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Later> LATER = new ArrayList<>();

	private DrumSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DrumSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			LATER.clear();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.FULL_DRUM_KIT);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** 펼친 세트의 의자에 앉아 있는가 */
	public static boolean seated(PlayerEntity player) {
		return player.getVehicle() instanceof DrumSeatEntity;
	}

	public static DrumSeatEntity seat(PlayerEntity player) {
		return player.getVehicle() instanceof DrumSeatEntity seat ? seat : null;
	}

	/** 나중에 (delay 틱 뒤) 할 일: 앞으로 타고 나가는 킥 충격파 같은 것 */
	static void later(ServerWorld world, int delay, Runnable action) {
		LATER.add(new Later(world, GuitarSkills.now(world) + delay, action));
	}

	private static void tick(MinecraftServer server) {
		for (Later later : List.copyOf(LATER)) {
			if (GuitarSkills.now(later.world) >= later.due) {
				LATER.remove(later);
				later.action.run();
			}
		}
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			boolean seated = seated(player);
			if (seated && !holding(player)) { // 다른 아이템으로 바꾸면 세트를 거둔다.
				retract(player.getServerWorld(), player);
				seated = false;
			}
			EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (knock != null && seated != knock.hasModifier(SEATED)) {
				if (seated) {
					knock.addTemporaryModifier(new EntityAttributeModifier(SEATED, DrumConfig.SEAT_KNOCKBACK_RESISTANCE,
							EntityAttributeModifier.Operation.ADD_VALUE));
				} else {
					knock.removeModifier(SEATED);
				}
			}
			if (seated && player.age % 10 == 0) {
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 15, 0, true, false, true));
			}
		}
	}

	// ------------------------------------------------------------------ 세트 펼치기·거두기

	/** 우클릭(서 있을 때): 그 자리에 세트를 펼치고 의자에 앉는다. */
	public static boolean deploy(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.hasVehicle() || now < s.deployReady) {
			return false;
		}
		if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
			player.sendMessage(Text.translatable("message.soundwave.drum_ground").formatted(Formatting.GRAY), true);
			return false;
		}
		float yaw = player.getYaw();
		if (!StageMountEntity.roomFor(world, player.getPos(), yaw, 1.6, 1.0)) {
			player.sendMessage(Text.translatable("message.soundwave.no_room").formatted(Formatting.GRAY), true);
			return false;
		}
		DrumSeatEntity seat = new DrumSeatEntity(SoundwaveMod.DRUM_SEAT, world);
		seat.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), yaw, 0.0F);
		if (!world.spawnEntity(seat)) {
			return false;
		}
		if (!player.startRiding(seat, true)) {
			seat.discard();
			return false;
		}
		Inspect.cancel(player);
		s.deployReady = now + DrumConfig.DEPLOY_COOLDOWN;
		s.beat = 0;
		play(world, player, DrumSounds.TOM, 1.2F, 0.8F);
		world.playSoundFromEntity(null, player, DrumSounds.STICK, net.minecraft.sound.SoundCategory.PLAYERS, 1.0F, 1.0F);
		WaveFx.ring(world, seat.getPos().add(0.0, 0.1, 0.0), 0.6F, 4.0F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, seat.getX(), seat.getY() + 0.4, seat.getZ(), 10, 0.9, 0.2, 0.9, 0.02);
		sync(player);
		return true;
	}

	/** 의자에서 일어나 세트를 거둔다 (점프, 웅크리기, 다른 아이템). */
	public static boolean retract(ServerWorld world, PlayerEntity player) {
		DrumSeatEntity seat = seat(player);
		if (seat == null) {
			return false;
		}
		player.stopRiding();
		seat.discard();
		state(player).deployReady = GuitarSkills.now(world) + DrumConfig.DEPLOY_COOLDOWN;
		world.playSoundFromEntity(null, player, DrumSounds.STICK, net.minecraft.sound.SoundCategory.PLAYERS, 0.9F, 1.2F);
		world.spawnParticles(ParticleTypes.END_ROD, seat.getX(), seat.getY() + 0.5, seat.getZ(), 8, 0.7, 0.3, 0.7, 0.02);
		sync(player);
		return true;
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (DrumSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, on ? DrumSounds.HIHAT : DrumSounds.SNARE, 1.0F, 1.0F);
		sync(player);
		return true;
	}

	/** 공연 모드의 빛: 세트 둘레로 하얀 고리가 낮게 퍼진다 (아무도 다치지 않는다). */
	static void stage(ServerWorld world, PlayerEntity player, float size) {
		Vec3d at = floor(player).add(0.0, 0.12, 0.0);
		WaveFx.ring(world, at, 0.6F, size * 1.4F, 9, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, (int) (3 + size * 2), 0.7, 0.2, 0.7, 0.03);
		world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 2.2, at.z, 1, 0.5, 0.2, 0.5, world.random.nextDouble());
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: 앉아 있으면 그루브 한 박, 서 있으면 스틱 맞부딪치기 */
	public static boolean beat(ServerWorld world, PlayerEntity player) {
		return seated(player) ? groove(world, player) : clash(world, player);
	}

	/** 서 있을 때 좌클릭: 두 스틱을 맞부딪쳐 몸 앞에 작은 박자 파동 */
	public static boolean clash(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || seated(player) || player.isUsingItem() || now < s.clashReady) {
			return false;
		}
		s.clashReady = now + DrumConfig.CLASH_INTERVAL;
		Inspect.cancel(player);
		play(world, player, DrumSounds.STICK, 1.5F, 0.95F + world.random.nextFloat() * 0.1F);
		GuitarSkills.anim(player, GuitarAnim.CLASH);
		tempo(world, player);
		Vec3d at = GuitarSkills.aimPoint(world, player, DrumConfig.CLASH_DISTANCE).add(0.0, 0.2, 0.0);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.04);
			sync(player);
			return true;
		}
		Vec3d look = player.getRotationVec(1.0F);
		WaveFx.burst(world, at, DrumConfig.CLASH_RADIUS * 0.6, 3, false);
		WaveFx.ring(world, at, 0.4F, (float) DrumConfig.CLASH_RADIUS * 2.0F, 7,
				new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) look.x, (float) look.y, (float) look.z));
		LivingEntity aim = GuitarSkills.aimed(world, player, DrumConfig.CLASH_DISTANCE + DrumConfig.CLASH_RADIUS);
		for (LivingEntity target : GuitarSkills.targets(world, player, at, DrumConfig.CLASH_RADIUS, aim)) {
			if (strike(world, player, target, DrumConfig.CLASH_DAMAGE, 1)) {
				GuitarSkills.push(target, player.getPos(), DrumConfig.CLASH_KNOCKBACK);
			}
		}
		sync(player);
		return true;
	}

	/** 앉아서 좌클릭: 킥 → 하이햇 → 스네어 → 하이햇 */
	public static boolean groove(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !seated(player) || player.isUsingItem() || now - s.lastBeat < DrumConfig.BEAT_INTERVAL) {
			return false;
		}
		if (now - s.lastBeat > DrumConfig.GROOVE_KEEP) {
			s.beat = 0;
		}
		Inspect.cancel(player);
		s.lastBeat = now;
		int index = s.beat;
		s.beat = (index + 1) % 4;
		if (s.beat == 0) {
			s.bars++;
		}
		int kind = index == 0 ? KICK : index == 2 ? SNARE : HAT;
		boolean perf = DistortionGuitarItem.performance(player.getMainHandStack());
		tempo(world, player);
		switch (kind) {
			case KICK -> {
				play(world, player, DrumSounds.KICK, 2.0F, 1.0F);
				GuitarSkills.anim(player, GuitarAnim.KICK);
				if (perf) {
					stage(world, player, 2.6F);
				} else {
					kickWave(world, player, DrumConfig.KICK_DAMAGE, DrumConfig.KICK_LENGTH, 1);
				}
			}
			case SNARE -> {
				play(world, player, DrumSounds.SNARE, 1.9F, 1.0F);
				GuitarSkills.anim(player, GuitarAnim.SNARE);
				if (perf) {
					stage(world, player, 2.0F);
				} else {
					snare(world, player);
				}
			}
			default -> {
				play(world, player, DrumSounds.HIHAT, 1.3F, 0.97F + world.random.nextFloat() * 0.06F);
				GuitarSkills.anim(player, GuitarAnim.HIHAT);
				if (perf) {
					Vec3d at = kitPoint(player, 0.55, 1.0, 0.35);
					world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.1, 0.05, 0.1, 0.02);
				} else {
					hat(world, player);
				}
			}
		}
		sync(player);
		return true;
	}

	/** 킥: 발밑에서 앞으로 지면을 타고 나가는 충격파 (한 번에 한 번만 맞는다) */
	static void kickWave(ServerWorld world, PlayerEntity player, float damage, double length, int stacks) {
		Vec3d dir = flatLook(player);
		Vec3d base = floor(player);
		Set<LivingEntity> struck = new HashSet<>();
		int steps = (int) Math.ceil(length / 1.5);
		WaveFx.ring(world, base.add(0.0, 0.1, 0.0), 0.5F, 3.0F, 7, new Quaternionf());
		for (int i = 1; i <= steps; i++) {
			double d = i * 1.5;
			int delay = i - 1;
			later(world, delay, () -> {
				if (!player.isAlive()) {
					return;
				}
				Vec3d at = base.add(dir.multiply(d));
				WaveFx.burst(world, at.add(0.0, 0.45, 0.0), DrumConfig.KICK_WIDTH * 0.55, 3, false);
				WaveFx.ring(world, at.add(0.0, 0.1, 0.0), 0.4F, (float) DrumConfig.KICK_WIDTH * 2.2F, 6, new Quaternionf());
				world.spawnParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 2, 0.3, 0.02, 0.3, 0.01);
				for (LivingEntity target : GuitarSkills.targets(world, player, at.add(0.0, 0.6, 0.0), DrumConfig.KICK_WIDTH)) {
					if (struck.add(target) && strike(world, player, target, damage, stacks)) {
						target.takeKnockback(DrumConfig.KICK_KNOCKBACK, -dir.x, -dir.z);
						target.addVelocity(0.0, 0.18, 0.0);
						target.velocityModified = true;
					}
				}
			});
		}
	}

	/** 스네어: 세트 앞 가까이에서 음파 구슬이 터지며 강하게 밀어낸다. */
	static void snare(ServerWorld world, PlayerEntity player) {
		Vec3d at = floor(player).add(flatLook(player).multiply(1.4)).add(0.0, 0.9, 0.0);
		WaveFx.burst(world, at, DrumConfig.SNARE_RADIUS * 0.6, 4, true);
		WaveFx.ring(world, floor(player).add(0.0, 0.1, 0.0), 0.8F, (float) DrumConfig.SNARE_RADIUS * 2.4F, 8,
				new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.4, 0.3, 0.4, 0.08);
		LivingEntity aim = GuitarSkills.aimed(world, player, DrumConfig.SNARE_RADIUS + 1.4);
		for (LivingEntity target : GuitarSkills.targets(world, player, at, DrumConfig.SNARE_RADIUS, aim)) {
			if (strike(world, player, target, DrumConfig.SNARE_DAMAGE, 1)) {
				GuitarSkills.push(target, floor(player), DrumConfig.SNARE_KNOCKBACK);
			}
		}
	}

	/** 하이햇: 오른쪽 앞(하이햇 쪽)에 작고 빠른 고주파 고리 */
	static void hat(ServerWorld world, PlayerEntity player) {
		Vec3d at = kitPoint(player, 0.55, 1.0, 0.9);
		WaveFx.burst(world, at, DrumConfig.HIHAT_RADIUS * 0.4, 2, false);
		WaveFx.ring(world, at, 0.3F, (float) DrumConfig.HIHAT_RADIUS * 1.6F, 5, new Quaternionf());
		for (LivingEntity target : GuitarSkills.targets(world, player, at, DrumConfig.HIHAT_RADIUS)) {
			strike(world, player, target, DrumConfig.HIHAT_DAMAGE, 1);
		}
	}

	// ------------------------------------------------------------------ 우클릭 (앉아서)

	/** 우클릭 탭: 크래시 브레이크. 세트 둘레 사방으로 큰 음파 구슬이 터지고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean crash(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !seated(player) || now < s.crashReady) {
			return false;
		}
		s.crashReady = now + DrumConfig.CRASH_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, DrumSounds.CRASH, 2.2F, 1.0F);
		world.playSoundFromEntity(null, player, DrumSounds.KICK, net.minecraft.sound.SoundCategory.PLAYERS, 1.6F, 1.0F);
		Instruments.heal(world, player, DrumConfig.HEAL_CRASH, true);
		GuitarSkills.anim(player, GuitarAnim.CRASH);
		DrumSeatEntity seat = seat(player);
		if (seat != null) {
			seat.hitCrash();
		}
		tempo(world, player);
		Vec3d home = floor(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.0F);
			WaveFx.sparkle(world, home.add(0.0, 1.6, 0.0), 2.5, 2);
			sync(player);
			return true;
		}
		Vec3d c = home.add(0.0, 1.0, 0.0);
		WaveFx.burst(world, c, DrumConfig.CRASH_RADIUS * 0.7, 6, true);
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) DrumConfig.CRASH_RADIUS * 2.4F, 12, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 1.6, 0.0), 0.6F, (float) DrumConfig.CRASH_RADIUS * 1.6F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 0.6, c.z, 20, 1.6, 0.6, 1.6, 0.1);
		for (LivingEntity target : GuitarSkills.targets(world, player, c, DrumConfig.CRASH_RADIUS)) {
			if (strike(world, player, target, DrumConfig.CRASH_DAMAGE, 1)) {
				GuitarSkills.push(target, home, DrumConfig.CRASH_KNOCKBACK);
				target.addVelocity(0.0, 0.25, 0.0);
				target.velocityModified = true;
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 스네어 드럼 롤. 둘레의 적이 느려지고 공명 스택이 쌓인다. */
	public static void roll(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || !seated(player) || heldTicks < DrumConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - DrumConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.rolls = 0;
			Inspect.cancel(player);
		}
		if (t % 20 == 0) {
			Instruments.hum(world, player, DrumSounds.ROLL, 1.6F, 1.0F, healOf(DrumSounds.ROLL));
			tempo(world, player);
		}
		if (t % DrumConfig.ROLL_INTERVAL != 0) {
			return;
		}
		s.rolls++;
		Vec3d home = floor(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			if (s.rolls % 2 == 0) {
				stage(world, player, 1.3F);
			}
			return;
		}
		// 바깥에서 세트 쪽으로 빠르게 좁혀 드는 고리
		WaveFx.ring(world, home.add(0.0, 0.15, 0.0), (float) DrumConfig.ROLL_RADIUS * 2.0F, 1.0F, 5, new Quaternionf());
		Vec3d at = kitPoint(player, 0.15, 0.9, 0.5);
		world.spawnParticles(WaveFx.PALE, at.x, at.y, at.z, 3, 0.2, 0.05, 0.2, 0.0);
		for (LivingEntity target : GuitarSkills.targets(world, player, home, DrumConfig.ROLL_RADIUS)) {
			if (strike(world, player, target, DrumConfig.ROLL_DAMAGE, s.rolls % 2 == 0 ? 1 : 0)) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, DrumConfig.ROLL_SLOW_TICKS, 1));
			}
		}
	}

	/** 우클릭을 떼는 순간: 더블 킥 & 심벌 초크. 세트 둘레로 거대한 충격파. 롤을 오래 칠수록 세다. */
	public static int choke(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !seated(player) || now < s.chokeReady) {
			return 0;
		}
		s.chokeReady = now + DrumConfig.CHOKE_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, DrumSounds.CHOKE, 2.4F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.CHOKE);
		DrumSeatEntity seat = seat(player);
		if (seat != null) {
			seat.hitCrash();
			seat.hitRide();
		}
		tempo(world, player);
		int rolls = s.rolls;
		s.rolls = 0;
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.5F);
			return 0;
		}
		Vec3d home = floor(player);
		float damage = Math.min(DrumConfig.CHOKE_MAX_DAMAGE, DrumConfig.CHOKE_DAMAGE * (1.0F + rolls * DrumConfig.CHOKE_PER_ROLL));
		WaveFx.burst(world, home.add(0.0, 0.9, 0.0), DrumConfig.CHOKE_RADIUS * 0.55, 7, true);
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) DrumConfig.CHOKE_RADIUS * 2.4F, 14, new Quaternionf());
		// 더블 킥의 두 번째 박: 한 박 늦게 한 번 더 퍼진다.
		later(world, 3, () -> WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 0.8F, (float) DrumConfig.CHOKE_RADIUS * 2.0F,
				12, new Quaternionf()));
		world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.3, home.z, 28, 2.4, 0.1, 2.4, 0.1);
		int hits = 0;
		for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 0.8, 0.0), DrumConfig.CHOKE_RADIUS)) {
			if (strike(world, player, target, damage, 1)) {
				GuitarSkills.push(target, home, DrumConfig.CHOKE_KNOCKBACK);
				target.addVelocity(0.0, 0.4, 0.0);
				target.velocityModified = true;
				hits++;
			}
		}
		return hits;
	}

	// ------------------------------------------------------------------ 공통

	/** 드럼으로 때린다: 맞으면 공명 스택이 쌓인다 (일렉기타·베이스가 터뜨린다). */
	static boolean strike(ServerWorld world, PlayerEntity owner, LivingEntity target, float amount, int stacks) {
		if (!GuitarSkills.hit(world, owner, target, GuitarSkills.SONIC, amount)) {
			return false;
		}
		if (stacks > 0) {
			Resonance.add(target, stacks);
		}
		return true;
	}

	/** 패시브 템포 마스터: 들은 파티원과 자신에게 신속 I·성급함 I (자주 걸지 않는다) */
	static void tempo(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (now - s.lastTempo < DrumConfig.TEMPO_GAP && now >= s.lastTempo) {
			return;
		}
		s.lastTempo = now;
		List<PlayerEntity> listeners = new ArrayList<>(Party.nearbyAllies(player, Instruments.HEAR_RANGE));
		listeners.add(player);
		for (PlayerEntity p : listeners) {
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, DrumConfig.TEMPO_TICKS, 0, true, true));
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, DrumConfig.TEMPO_TICKS, 0, true, true));
		}
	}

	/** 세트가 놓인 바닥 (앉아 있지 않으면 발밑) */
	static Vec3d floor(PlayerEntity player) {
		DrumSeatEntity seat = seat(player);
		return seat != null ? seat.getPos() : player.getPos();
	}

	/** 세트가 보는 쪽(앉아 있지 않으면 시선)의 수평 방향 */
	static Vec3d flatLook(PlayerEntity player) {
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d flat = new Vec3d(look.x, 0.0, look.z);
		if (flat.lengthSquared() < 1.0E-4) {
			DrumSeatEntity seat = seat(player);
			return Vec3d.fromPolar(0.0F, seat != null ? seat.getYaw() : player.getYaw());
		}
		return flat.normalize();
	}

	/** 세트가 보는 방향 (도, 앉아 있지 않으면 몸 방향) */
	static float flatYaw(PlayerEntity player) {
		DrumSeatEntity seat = seat(player);
		return seat != null ? seat.getYaw() : player.getBodyYaw();
	}

	/** 세트를 기준으로 드러머의 왼쪽 left, 위 up, 앞 forward 블록 떨어진 곳 */
	static Vec3d kitPoint(PlayerEntity player, double left, double up, double forward) {
		DrumSeatEntity seat = seat(player);
		if (seat == null) {
			return Inspect.around(player, left, up, forward);
		}
		Vec3d f = Vec3d.fromPolar(0.0F, seat.getYaw());
		Vec3d l = new Vec3d(f.z, 0.0, -f.x);
		return seat.getPos().add(l.multiply(left)).add(f.multiply(forward)).add(0.0, up, 0.0);
	}

	/** 드럼 소리: 소리마다 들은 파티원이 회복되는 양 */
	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == DrumSounds.ROLL) {
			return DrumConfig.HEAL_ROLL;
		}
		if (sound == DrumSounds.CHOKE || sound == DrumSounds.STICK_COUNT) {
			return DrumConfig.HEAL_BIG;
		}
		if (sound == DrumSounds.SOLO || sound == DrumSounds.CRASH) {
			return 0.0F; // 크래시는 따로 크게, 솔로는 마디마다
		}
		return DrumConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 8 = 드럼, 16 = 앉아 있음) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean flowing = now - s.lastBeat <= DrumConfig.GROOVE_KEEP;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, DrumConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(flowing ? s.beat : 0, flowing ? s.beat : 0,
				(performing(player) ? 2 : 0) | 8 | (seated(player) ? 16 : 0), Math.max(0, s.crashReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	/** 솔로 시작 (기타·베이스와 같은 규칙: 공연 솔로는 전투 대기를 줄이지 않는다) */
	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + DrumConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + DrumConfig.SOLO_TICKS) : now + DrumConfig.SOLO_COOLDOWN;
	}

	static void endSolo(PlayerEntity player) {
		state(player).soloStart = -1;
	}

	static int soloReady(PlayerEntity player, boolean performance) {
		State s = state(player);
		return performance ? s.stageReady : s.soloReady;
	}

	public static void clear() {
		LATER.clear();
	}
}
