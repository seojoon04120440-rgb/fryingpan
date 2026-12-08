package kr.soundwave;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 보컬 (스테이지 마이크): 일렉기타·베이스보다 넓은 중·원거리 광역. 들고 다닐 때는 핸드헬드 마이크로 노래하며 좌클릭마다
 * 앞으로 넓게 퍼지는 하얀 구슬 셋(공명). 우클릭으로 그 자리에 마이크 스탠드를 세우고 그 앞에 서면: 좌클릭 보컬 연타(넓은
 * 부채꼴 구슬, 4타째 앞쪽 광역 강화 폭발 + 공명 2겹), 우클릭 탭 샤우트(둘레 넓은 하얀 고리: 밀쳐 내기 + 파티원 즉시 회복),
 * 우클릭 홀드 하이노트(앞쪽 넓게 공명을 쌓으며 모으기) → 떼면 앞쪽 넓은 폭을 휩쓰는 고밀도 파동 세 줄.
 * 세운 동안 받는 피해가 줄고 잘 밀려나지 않는다. 점프·웅크리기·다른 아이템이면 바로 핸드헬드로 돌아온다.
 */
public final class VocalSkills {
	static final Identifier STANDING = SoundwaveMod.id("vocal_standing");

	public static final class State {
		public int sing;
		public int note;
		int lastNote = -10000;
		int singReady;
		int shoutReady;
		int releaseReady;
		int deployReady;
		int pulses;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private VocalSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(VocalSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** 세운 마이크 스탠드 앞에 서 있는가 */
	public static boolean standing(PlayerEntity player) {
		return player.getVehicle() instanceof VocalStandEntity;
	}

	public static VocalStandEntity stand(PlayerEntity player) {
		return player.getVehicle() instanceof VocalStandEntity stand ? stand : null;
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			boolean on = standing(player);
			if (on && !holding(player)) {
				retract(player.getServerWorld(), player);
				on = false;
			}
			EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (knock != null && on != knock.hasModifier(STANDING)) {
				if (on) {
					knock.addTemporaryModifier(new EntityAttributeModifier(STANDING, VocalConfig.STAND_KNOCKBACK_RESISTANCE,
							EntityAttributeModifier.Operation.ADD_VALUE));
				} else {
					knock.removeModifier(STANDING);
				}
			}
			if (on && player.age % 10 == 0) {
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 15, 0, true, false, true));
			}
		}
	}

	// ------------------------------------------------------------------ 펼치기·거두기

	/** 우클릭(들고 다닐 때): 그 자리에 마이크 스탠드를 세우고 그 앞에 선다. */
	public static boolean deploy(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.hasVehicle() || now < s.deployReady) {
			return false;
		}
		if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
			player.sendMessage(Text.translatable("message.soundwave.vocal_ground").formatted(Formatting.GRAY), true);
			return false;
		}
		if (!StageMountEntity.roomFor(world, player.getPos(), player.getYaw(), 1.2, 1.0)) {
			player.sendMessage(Text.translatable("message.soundwave.no_room").formatted(Formatting.GRAY), true);
			return false;
		}
		VocalStandEntity stand = new VocalStandEntity(SoundwaveMod.VOCAL_STAND, world);
		stand.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), 0.0F);
		if (!world.spawnEntity(stand)) {
			return false;
		}
		if (!player.startRiding(stand, true)) {
			stand.discard();
			return false;
		}
		Inspect.cancel(player);
		s.deployReady = now + VocalConfig.DEPLOY_COOLDOWN;
		s.note = 0;
		play(world, player, VocalSounds.HIGH_CHARGE, 1.0F, 1.0F);
		WaveFx.ring(world, stand.getPos().add(0.0, 0.1, 0.0), 0.6F, 4.0F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 10, 0.9, 0.2, 0.9, 0.02);
		sync(player);
		return true;
	}

	/** 스탠드를 거두어 핸드헬드로 돌아온다 (점프, 웅크리기, 다른 아이템). */
	public static boolean retract(ServerWorld world, PlayerEntity player) {
		VocalStandEntity stand = stand(player);
		if (stand == null) {
			return false;
		}
		player.stopRiding();
		stand.discard();
		state(player).deployReady = GuitarSkills.now(world) + VocalConfig.DEPLOY_COOLDOWN;
		world.playSoundFromEntity(null, player, VocalSounds.NOTE[0], SoundCategory.PLAYERS, 0.8F, 0.5F);
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 8, 0.7, 0.3, 0.7, 0.02);
		sync(player);
		return true;
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (VocalSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, VocalSounds.NOTE[on ? 2 : 0], 1.0F, 1.0F);
		sync(player);
		return true;
	}

	static void stage(ServerWorld world, PlayerEntity player, float size) {
		Vec3d at = floor(player).add(0.0, 0.12, 0.0);
		WaveFx.ring(world, at, 0.6F, size * 1.4F, 9, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, (int) (3 + size * 2), 0.8, 0.2, 0.8, 0.03);
		world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 2.3, at.z, 1, 0.5, 0.2, 0.5, world.random.nextDouble());
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: 스탠드 앞이면 보컬 연타, 아니면 핸드헬드로 노래 */
	public static boolean note(ServerWorld world, PlayerEntity player) {
		return standing(player) ? verse(world, player) : sing(world, player);
	}

	/** 들고 다닐 때 좌클릭: A4→C5→D5→E5 를 부르며 앞으로 넓게 퍼지는 하얀 구슬 셋 */
	public static boolean sing(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || standing(player) || player.isUsingItem() || now < s.singReady) {
			return false;
		}
		s.singReady = now + VocalConfig.SING_INTERVAL;
		Inspect.cancel(player);
		int i = s.sing;
		s.sing = (i + 1) % VocalSounds.NOTE.length;
		play(world, player, VocalSounds.NOTE[i], 1.5F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VOCAL_SING);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			Vec3d at = player.getEyePos().add(player.getRotationVec(1.0F).multiply(1.2)).add(0.0, -0.4, 0.0);
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, i / 4.0);
			sync(player);
			return true;
		}
		fan(world, player, VocalConfig.SING_SHOTS, VocalConfig.SING_SPREAD, VocalConfig.SING_SPEED, VocalConfig.SING_RANGE,
				VocalConfig.SING_RADIUS, VocalConfig.SING_DAMAGE, 1);
		sync(player);
		return true;
	}

	/** 스탠드에서 좌클릭: 음계가 이어지는 보컬 연타 (넓은 부채꼴 구슬). 4타째는 앞쪽 광역 강화 폭발 + 공명 2겹. */
	public static boolean verse(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || player.isUsingItem() || now - s.lastNote < VocalConfig.NOTE_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > VocalConfig.NOTE_KEEP) {
			s.note = 0;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		int i = s.note;
		s.note = (i + 1) % VocalSounds.NOTE.length;
		boolean power = i == VocalSounds.NOTE.length - 1;
		play(world, player, VocalSounds.NOTE[i], power ? 2.0F : 1.6F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VOCAL_NOTE + i);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, power ? 3.0F : 1.6F);
			sync(player);
			return true;
		}
		fan(world, player, VocalConfig.NOTE_SHOTS, VocalConfig.NOTE_SPREAD, VocalConfig.NOTE_SPEED, VocalConfig.NOTE_RANGE,
				VocalConfig.NOTE_RADIUS, VocalConfig.NOTE_DAMAGE, 1);
		if (power) { // 4타째: 앞쪽 넓은 광역 강화 폭발
			Vec3d at = GuitarSkills.aimPoint(world, player, VocalConfig.FINALE_AHEAD);
			WaveFx.burst(world, at, VocalConfig.FINALE_RADIUS * 0.6, 5, true);
			WaveFx.ring(world, floor(player).add(0.0, 0.12, 0.0), 0.6F, (float) VocalConfig.FINALE_RADIUS * 2.0F, 9,
					new Quaternionf());
			for (LivingEntity target : GuitarSkills.targets(world, player, at, VocalConfig.FINALE_RADIUS)) {
				strike(world, player, target, VocalConfig.FINALE_DAMAGE, 2);
			}
		}
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭 (펼쳐서)

	/** 우클릭 탭: 샤우트. 둘레 넓은 반경에 하얀 고리가 터져 다수의 적을 밀쳐 내고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean shout(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.shoutReady) {
			return false;
		}
		s.shoutReady = now + VocalConfig.SHOUT_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, VocalSounds.SHOUT, 2.4F, 1.0F);
		Instruments.heal(world, player, VocalConfig.HEAL_SHOUT, true);
		GuitarSkills.anim(player, GuitarAnim.VOCAL_SHOUT);
		Vec3d home = floor(player);
		float size = (float) VocalConfig.SHOUT_RADIUS * 2.0F;
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, size * 1.2F, 10, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 1.4, 0.0), 0.8F, size, 9, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 1.6, 0.0), 0.6F, size * 0.8F, 8, new Quaternionf().rotationX((float) (Math.PI / 2)));
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.0F);
			sync(player);
			return true;
		}
		WaveFx.burst(world, home.add(0.0, 1.5, 0.0), 1.6, 3, true);
		for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 1.0, 0.0), VocalConfig.SHOUT_RADIUS)) {
			if (strike(world, player, target, VocalConfig.SHOUT_DAMAGE, 1)) {
				GuitarSkills.push(target, home, VocalConfig.SHOUT_KNOCKBACK);
				target.addVelocity(0.0, 0.3, 0.0);
				target.velocityModified = true;
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 하이노트. 앞쪽 넓은 범위의 적에게 공명이 쌓이며 에너지가 모인다. */
	public static void highNote(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || !standing(player) || heldTicks < VocalConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - VocalConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.pulses = 0;
			Inspect.cancel(player);
		}
		if (t % 60 == 0) { // 3초짜리 소리: 다 끝날 때마다 (겹쳐 쌓이지 않게)
			Instruments.hum(world, player, VocalSounds.HIGH_CHARGE, 1.5F, 1.0F, healOf(VocalSounds.HIGH_CHARGE));
		}
		if (t % VocalConfig.HIGH_INTERVAL != 0) {
			return;
		}
		s.pulses++;
		Vec3d home = floor(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			if (s.pulses % 2 == 0) {
				stage(world, player, 1.4F);
			}
			return;
		}
		WaveFx.ring(world, home.add(0.0, 0.2 + (s.pulses % 4) * 0.4, 0.0), (float) VocalConfig.HIGH_RADIUS * 2.0F, 1.0F,
				5, new Quaternionf());
		Vec3d ahead = home.add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(VocalConfig.HIGH_RADIUS * 0.6));
		for (LivingEntity target : GuitarSkills.targets(world, player, ahead, VocalConfig.HIGH_RADIUS)) {
			strike(world, player, target, VocalConfig.HIGH_DAMAGE, s.pulses % 2 == 1 ? 1 : 0);
		}
	}

	/** 우클릭을 떼는 순간: 하이노트 방출. 앞쪽 넓은 폭을 휩쓰는 고밀도 하얀 파동 세 줄 (오래 모을수록 멀리·세게). */
	public static int release(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.releaseReady) {
			return 0;
		}
		s.releaseReady = now + VocalConfig.RELEASE_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, VocalSounds.HIGH_RELEASE, 2.6F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.VOCAL_RELEASE);
		int pulses = Math.min(VocalConfig.HIGH_MAX, s.pulses);
		s.pulses = 0;
		boolean show = DistortionGuitarItem.performance(player.getMainHandStack());
		Vec3d from = player.getEyePos().add(0.0, -0.3, 0.0);
		double length = VocalConfig.RELEASE_LENGTH + pulses * VocalConfig.RELEASE_LENGTH_PER;
		float damage = VocalConfig.RELEASE_DAMAGE + pulses * VocalConfig.RELEASE_DAMAGE_PER;
		float pitch = Math.max(-20.0F, Math.min(20.0F, player.getPitch()));
		int hits = 0;
		for (int k = -1; k <= 1; k++) {
			hits += ViolinSkills.beam(world, player, from, Vec3d.fromPolar(pitch, player.getYaw() + k * VocalConfig.RELEASE_SPREAD),
					length, VocalConfig.RELEASE_WIDTH, damage, pulses >= VocalConfig.HIGH_MAX / 2 ? 2 : 1, show, 0.6F);
		}
		WaveFx.ring(world, floor(player).add(0.0, 0.12, 0.0), 1.0F, (float) length, 12, new Quaternionf());
		sync(player);
		return hits;
	}

	/** 시선 둘레 부채꼴로 count 발 (spread 도 간격) 의 하얀 구슬 */
	static void fan(ServerWorld world, PlayerEntity player, int count, float spread, double speed, int range, double radius,
			float damage, int stacks) {
		float pitch = Math.max(-20.0F, Math.min(20.0F, player.getPitch()));
		for (int k = 0; k < count; k++) {
			float a = (k - (count - 1) / 2.0F) * spread;
			ViolinSkills.shoot(world, player, Vec3d.fromPolar(pitch, player.getYaw() + a), speed, range, radius, damage, stacks,
					false);
		}
	}

	// ------------------------------------------------------------------ 공통

	/** 보컬로 때린다: 맞으면 공명 스택 (일렉기타·베이스가 터뜨린다) */
	static boolean strike(ServerWorld world, PlayerEntity owner, LivingEntity target, float amount, int stacks) {
		if (!GuitarSkills.hit(world, owner, target, GuitarSkills.SONIC, amount)) {
			return false;
		}
		if (stacks > 0) {
			Resonance.add(target, stacks);
		}
		return true;
	}

	static Vec3d floor(PlayerEntity player) {
		VocalStandEntity stand = stand(player);
		return stand != null ? stand.getPos() : player.getPos();
	}

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == VocalSounds.HIGH_CHARGE) {
			return VocalConfig.HEAL_HIGH;
		}
		if (sound == VocalSounds.HIGH_RELEASE || sound == VocalSounds.INSPECT) {
			return VocalConfig.HEAL_BIG;
		}
		if (sound == VocalSounds.SOLO || sound == VocalSounds.SHOUT) {
			return 0.0F; // 코드 스탭은 따로 크게, 솔로는 마디마다
		}
		return VocalConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 512 = 보컬, 16 = 스탠드) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean on = standing(player);
		boolean flowing = now - s.lastNote <= VocalConfig.NOTE_KEEP;
		int next = on ? (flowing ? s.note : 0) : s.sing;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, VocalConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(next, on && flowing ? s.note : 0,
				(performing(player) ? 2 : 0) | 512 | (on ? 16 : 0), Math.max(0, s.shoutReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + VocalConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + VocalConfig.SOLO_TICKS) : now + VocalConfig.SOLO_COOLDOWN;
	}

	static void endSolo(PlayerEntity player) {
		state(player).soloStart = -1;
	}

	static int soloReady(PlayerEntity player, boolean performance) {
		State s = state(player);
		return performance ? s.stageReady : s.soloReady;
	}

	/** 들은 파티원 목록 (솔로 버프용) */
	static List<PlayerEntity> listeners(PlayerEntity player) {
		List<PlayerEntity> list = new ArrayList<>(Party.nearbyAllies(player, Instruments.HEAR_RANGE));
		list.add(player);
		return list;
	}

}
