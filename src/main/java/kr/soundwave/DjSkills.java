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
 * DJ 컨트롤러 & 런치패드. 들고 다닐 때는 왼손에 8x8 런치패드를 받쳐 들고 좌클릭으로 런치패드 샘플 샷(앞으로 빠른 하얀 구슬탄, 공명).
 * 우클릭으로 그 자리에 스탠드 위 듀얼 조그 DJ 컨트롤러를 펼치고 그 앞에 서면: 좌클릭 비트 루프 레이어링(구슬 연사, 4번째 루프
 * 완성마다 강화 파동 + 공명 2겹), 우클릭 탭 턴테이블 스크래치(덱 둘레 앞쪽 하얀 고리 파동: 밀쳐 내기 + 파티원 즉시 회복),
 * 우클릭 홀드 빌드업(필터 스윕: 둘레 적을 끌어당기며 둔화 + 공명) → 떼면 비트 드롭(대형 하얀 구슬 폭발).
 * 펼친 동안 받는 피해가 줄고 잘 밀려나지 않는다. 점프·웅크리기·다른 아이템이면 바로 런치패드로 돌아온다.
 * 하얀 구슬탄은 바이올린과 같은 것을 쓴다 (ViolinSkills.shoot).
 */
public final class DjSkills {
	static final Identifier STANDING = SoundwaveMod.id("dj_standing");

	public static final class State {
		public int tap;
		public int pad;
		int lastNote = -10000;
		int tapReady;
		int scratchReady;
		int dropReady;
		int deployReady;
		int pulses;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private DjSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DjSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** 펼친 DJ 컨트롤러 앞에 서 있는가 */
	public static boolean standing(PlayerEntity player) {
		return player.getVehicle() instanceof DjStandEntity;
	}

	public static DjStandEntity stand(PlayerEntity player) {
		return player.getVehicle() instanceof DjStandEntity stand ? stand : null;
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
					knock.addTemporaryModifier(new EntityAttributeModifier(STANDING, DjConfig.STAND_KNOCKBACK_RESISTANCE,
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

	/** 우클릭(들고 다닐 때): 그 자리에 스탠드 위 DJ 컨트롤러를 펼치고 그 앞에 선다. */
	public static boolean deploy(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.hasVehicle() || now < s.deployReady) {
			return false;
		}
		if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
			player.sendMessage(Text.translatable("message.soundwave.dj_ground").formatted(Formatting.GRAY), true);
			return false;
		}
		if (!StageMountEntity.roomFor(world, player.getPos(), player.getYaw(), 1.2, 1.0)) {
			player.sendMessage(Text.translatable("message.soundwave.no_room").formatted(Formatting.GRAY), true);
			return false;
		}
		DjStandEntity stand = new DjStandEntity(SoundwaveMod.DJ_STAND, world);
		stand.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), 0.0F);
		if (!world.spawnEntity(stand)) {
			return false;
		}
		if (!player.startRiding(stand, true)) {
			stand.discard();
			return false;
		}
		Inspect.cancel(player);
		s.deployReady = now + DjConfig.DEPLOY_COOLDOWN;
		s.pad = 0;
		play(world, player, DjSounds.BUILDUP, 1.0F, 1.0F);
		WaveFx.ring(world, stand.getPos().add(0.0, 0.1, 0.0), 0.6F, 4.0F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 10, 0.9, 0.2, 0.9, 0.02);
		sync(player);
		return true;
	}

	/** 컨트롤러를 거두어 런치패드로 돌아온다 (점프, 웅크리기, 다른 아이템). */
	public static boolean retract(ServerWorld world, PlayerEntity player) {
		DjStandEntity stand = stand(player);
		if (stand == null) {
			return false;
		}
		player.stopRiding();
		stand.discard();
		state(player).deployReady = GuitarSkills.now(world) + DjConfig.DEPLOY_COOLDOWN;
		world.playSoundFromEntity(null, player, DjSounds.PAD[0], SoundCategory.PLAYERS, 0.8F, 0.5F);
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 8, 0.7, 0.3, 0.7, 0.02);
		sync(player);
		return true;
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (DjSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, DjSounds.PAD[on ? 2 : 0], 1.0F, 1.0F);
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

	/** 좌클릭: 펼쳤으면 비트 루프, 아니면 런치패드 샘플 샷 */
	public static boolean note(ServerWorld world, PlayerEntity player) {
		return standing(player) ? pad(world, player) : tap(world, player);
	}

	/** 들고 다닐 때 좌클릭: 런치패드 샘플 샷 (킥 → 클랩 → 찹 → 코드), 앞으로 빠르고 경쾌한 하얀 구슬탄 */
	public static boolean tap(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || standing(player) || player.isUsingItem() || now < s.tapReady) {
			return false;
		}
		s.tapReady = now + DjConfig.TAP_INTERVAL;
		Inspect.cancel(player);
		int i = s.tap;
		s.tap = (i + 1) % DjSounds.PAD.length;
		play(world, player, DjSounds.PAD[i], 1.5F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.DJ_TAP);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			Vec3d at = player.getEyePos().add(player.getRotationVec(1.0F).multiply(1.2)).add(0.0, -0.4, 0.0);
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, i / 4.0);
			sync(player);
			return true;
		}
		ViolinSkills.shoot(world, player, player.getRotationVec(1.0F), DjConfig.TAP_SPEED, DjConfig.TAP_RANGE,
				DjConfig.TAP_RADIUS, DjConfig.TAP_DAMAGE, 1, false);
		sync(player);
		return true;
	}

	/** 펼쳐서 좌클릭: 비트 루프 레이어링 (킥 → 킥+클랩 → 찹 → 코드 샷). 4번째(루프 완성)는 강화 파동 (크게 터지고 공명 2겹). */
	public static boolean pad(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || player.isUsingItem() || now - s.lastNote < DjConfig.PAD_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > DjConfig.PAD_KEEP) {
			s.pad = 0;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		int i = s.pad;
		s.pad = (i + 1) % DjSounds.PAD.length;
		boolean power = i == DjSounds.PAD.length - 1;
		play(world, player, DjSounds.PAD[i], power ? 2.0F : 1.6F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.DJ_PAD + i);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, power ? 3.0F : 1.6F);
			sync(player);
			return true;
		}
		ViolinSkills.shoot(world, player, player.getRotationVec(1.0F), DjConfig.PAD_SPEED, DjConfig.PAD_RANGE,
				power ? DjConfig.LOOP_RADIUS : DjConfig.PAD_RADIUS,
				power ? DjConfig.LOOP_DAMAGE : DjConfig.PAD_DAMAGE, power ? 2 : 1, power);
		if (power) {
			WaveFx.ring(world, floor(player).add(0.0, 0.12, 0.0), 0.6F, 5.0F, 8, new Quaternionf());
		}
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭 (펼쳐서)

	/** 우클릭 탭: 턴테이블 스크래치. 덱 둘레 앞쪽에 하얀 고리 파동이 터져 다가온 적을 밀쳐 내고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean scratch(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.scratchReady) {
			return false;
		}
		s.scratchReady = now + DjConfig.SCRATCH_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, DjSounds.SCRATCH, 2.2F, 1.0F);
		Instruments.heal(world, player, DjConfig.HEAL_SCRATCH, true);
		GuitarSkills.anim(player, GuitarAnim.DJ_SCRATCH);
		Vec3d home = floor(player);
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d front = home.add(look.multiply(1.6)).add(0.0, 1.1, 0.0);
		float size = (float) DjConfig.SCRATCH_RADIUS * 2.0F;
		WaveFx.ring(world, front, 0.6F, size, 8, ViolinSkills.facing(look));
		WaveFx.ring(world, home.add(0.0, 0.9, 0.0), 0.8F, size * 1.1F, 9, new Quaternionf());
		WaveFx.ring(world, front, 0.4F, size * 0.7F, 6, new Quaternionf().rotationZ((float) (Math.PI / 2)));
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 3.5F);
			sync(player);
			return true;
		}
		for (LivingEntity target : GuitarSkills.targets(world, player, front, DjConfig.SCRATCH_RADIUS)) {
			if (strike(world, player, target, DjConfig.SCRATCH_DAMAGE, 1)) {
				GuitarSkills.push(target, home, DjConfig.SCRATCH_KNOCKBACK);
				target.addVelocity(0.0, 0.3, 0.0);
				target.velocityModified = true;
			}
		}
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 빌드업 (필터 스윕). 둘레의 적을 덱 쪽으로 끌어당기며 느리게 하고 공명 에너지(스택)가 쌓인다. */
	public static void buildup(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || !standing(player) || heldTicks < DjConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - DjConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.pulses = 0;
			Inspect.cancel(player);
		}
		if (t % 60 == 0) { // 3초짜리 소리: 다 끝날 때마다 (겹쳐 쌓이지 않게)
			Instruments.hum(world, player, DjSounds.BUILDUP, 1.5F, 1.0F, healOf(DjSounds.BUILDUP));
		}
		if (t % DjConfig.BUILD_INTERVAL != 0) {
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
		WaveFx.ring(world, home.add(0.0, 0.2 + (s.pulses % 4) * 0.4, 0.0), (float) DjConfig.BUILD_RADIUS * 2.0F, 1.0F,
				5, new Quaternionf());
		for (LivingEntity target : GuitarSkills.targets(world, player, home, DjConfig.BUILD_RADIUS)) {
			if (strike(world, player, target, DjConfig.BUILD_DAMAGE, s.pulses % 2 == 0 ? 1 : 0)) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
				// 맞은 반동(밀려남)을 지우고 덱 쪽으로 끌어당긴다
				Vec3d pull = home.subtract(target.getPos()).multiply(1.0, 0.0, 1.0);
				if (pull.lengthSquared() > 4.0) {
					Vec3d dir = pull.normalize().multiply(DjConfig.BUILD_PULL);
					target.setVelocity(dir.x, target.getVelocity().y, dir.z);
					target.velocityModified = true;
				}
			}
		}
	}

	/** 우클릭을 떼는 순간: 비트 드롭. 모은 에너지를 대형 하얀 구슬 폭발로 터뜨려 광역을 친다 (오래 끌어올릴수록 세다). */
	public static int drop(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.dropReady) {
			return 0;
		}
		s.dropReady = now + DjConfig.DROP_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, DjSounds.DROP, 2.4F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.DJ_DROP);
		int pulses = s.pulses;
		s.pulses = 0;
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.5F);
			return 0;
		}
		Vec3d home = floor(player);
		float damage = Math.min(DjConfig.DROP_MAX_DAMAGE, DjConfig.DROP_DAMAGE * (1.0F + pulses * DjConfig.DROP_PER_PULSE));
		WaveFx.burst(world, home.add(0.0, 1.0, 0.0), DjConfig.DROP_RADIUS * 0.55, 7, true);
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) DjConfig.DROP_RADIUS * 2.4F, 14, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 1.2, 0.0), 0.8F, (float) DjConfig.DROP_RADIUS * 1.8F, 12,
				new Quaternionf().rotationX((float) (Math.PI / 2)));
		world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.5, home.z, 28, 2.4, 0.3, 2.4, 0.1);
		int hits = 0;
		for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 0.9, 0.0), DjConfig.DROP_RADIUS)) {
			if (strike(world, player, target, damage, 1)) {
				GuitarSkills.push(target, home, DjConfig.DROP_KNOCKBACK);
				target.addVelocity(0.0, 0.4, 0.0);
				target.velocityModified = true;
				hits++;
			}
		}
		return hits;
	}

	// ------------------------------------------------------------------ 공통

	/** DJ 로 때린다: 맞으면 공명 스택 (일렉기타·베이스가 터뜨린다) */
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
		DjStandEntity stand = stand(player);
		return stand != null ? stand.getPos() : player.getPos();
	}

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == DjSounds.BUILDUP) {
			return DjConfig.HEAL_BUILD;
		}
		if (sound == DjSounds.DROP || sound == DjSounds.INSPECT) {
			return DjConfig.HEAL_BIG;
		}
		if (sound == DjSounds.SOLO || sound == DjSounds.SCRATCH) {
			return 0.0F; // 코드 스탭은 따로 크게, 솔로는 마디마다
		}
		return DjConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 256 = DJ, 16 = 펼침) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean on = standing(player);
		boolean flowing = now - s.lastNote <= DjConfig.PAD_KEEP;
		int next = on ? (flowing ? s.pad : 0) : s.tap;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, DjConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(next, on && flowing ? s.pad : 0,
				(performing(player) ? 2 : 0) | 256 | (on ? 16 : 0), Math.max(0, s.scratchReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + DjConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + DjConfig.SOLO_TICKS) : now + DjConfig.SOLO_COOLDOWN;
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
