package kr.soundwave;

import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

/**
 * 스테이지 신디사이저. 들고 다닐 때는 왼손에 미니 건반을 받쳐 들고 좌클릭으로 앞으로 곧게 날아가는 작은 음파 구슬탄(공명 스택)을 쏜다.
 * 우클릭으로 그 자리에 X 스탠드와 61건반을 펼치고 그 앞에 서면: 좌클릭 스타카토 리프(4번째마다 강화 구슬탄 폭발 + 공명 2겹),
 * 우클릭 탭 코드 스탭(앞쪽 부채꼴 구슬탄 + 파티원 즉시 회복), 우클릭 홀드 글리산도(둘레 둔화 + 공명) → 떼면 광역 충격파.
 * 펼친 동안 받는 피해가 줄고 잘 밀려나지 않는다. 점프·웅크리기·다른 아이템이면 바로 미니 건반으로 돌아온다.
 */
public final class SynthSkills {
	static final Identifier STANDING = SoundwaveMod.id("synth_standing");

	public static final class State {
		public int mini;
		public int lead;
		int lastNote = -10000;
		int miniReady;
		int stabReady;
		int dropReady;
		int deployReady;
		int pulses;
		int soloReady;
		int stageReady;
		int soloStart = -1;
	}

	/** 날아가는 음파 구슬탄 */
	private static final class Shot {
		final ServerWorld world;
		final PlayerEntity owner;
		Vec3d pos;
		final Vec3d step;
		final int range;
		final double radius;
		final float damage;
		final int stacks;
		final boolean power;
		int age;
		WaveFx.Fx fx;
		LivingEntity aim;

		Shot(ServerWorld world, PlayerEntity owner, Vec3d pos, Vec3d step, int range, double radius, float damage,
				int stacks, boolean power) {
			this.world = world;
			this.owner = owner;
			this.pos = pos;
			this.step = step;
			this.range = range;
			this.radius = radius;
			this.damage = damage;
			this.stacks = stacks;
			this.power = power;
		}
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Shot> SHOTS = new ArrayList<>();

	private SynthSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SynthSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			SHOTS.clear();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH);
	}

	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** 펼친 건반 앞에 서 있는가 */
	public static boolean standing(PlayerEntity player) {
		return player.getVehicle() instanceof SynthStandEntity;
	}

	public static SynthStandEntity stand(PlayerEntity player) {
		return player.getVehicle() instanceof SynthStandEntity stand ? stand : null;
	}

	private static void tick(MinecraftServer server) {
		for (Shot shot : List.copyOf(SHOTS)) {
			fly(shot);
		}
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			boolean on = standing(player);
			if (on && !holding(player)) {
				retract(player.getServerWorld(), player);
				on = false;
			}
			EntityAttributeInstance knock = player.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (knock != null && on != knock.hasModifier(STANDING)) {
				if (on) {
					knock.addTemporaryModifier(new EntityAttributeModifier(STANDING, SynthConfig.STAND_KNOCKBACK_RESISTANCE,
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

	/** 우클릭(들고 다닐 때): 그 자리에 X 스탠드와 61건반을 펼치고 그 앞에 선다. */
	public static boolean deploy(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || player.hasVehicle() || now < s.deployReady) {
			return false;
		}
		if (!player.isOnGround() || player.isTouchingWater() || player.isInLava()) {
			player.sendMessage(Text.translatable("message.soundwave.synth_ground").formatted(Formatting.GRAY), true);
			return false;
		}
		if (!StageMountEntity.roomFor(world, player.getPos(), player.getYaw(), 1.2, 1.0)) {
			player.sendMessage(Text.translatable("message.soundwave.no_room").formatted(Formatting.GRAY), true);
			return false;
		}
		SynthStandEntity stand = new SynthStandEntity(SoundwaveMod.SYNTH_STAND, world);
		stand.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), 0.0F);
		if (!world.spawnEntity(stand)) {
			return false;
		}
		if (!player.startRiding(stand, true)) {
			stand.discard();
			return false;
		}
		Inspect.cancel(player);
		s.deployReady = now + SynthConfig.DEPLOY_COOLDOWN;
		s.lead = 0;
		play(world, player, SynthSounds.GLISSANDO, 1.0F, 1.0F);
		WaveFx.ring(world, stand.getPos().add(0.0, 0.1, 0.0), 0.6F, 4.0F, 10, new Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 10, 0.9, 0.2, 0.9, 0.02);
		sync(player);
		return true;
	}

	/** 건반을 접어 미니 건반으로 돌아온다 (점프, 웅크리기, 다른 아이템). */
	public static boolean retract(ServerWorld world, PlayerEntity player) {
		SynthStandEntity stand = stand(player);
		if (stand == null) {
			return false;
		}
		player.stopRiding();
		stand.discard();
		state(player).deployReady = GuitarSkills.now(world) + SynthConfig.DEPLOY_COOLDOWN;
		world.playSoundFromEntity(null, player, SynthSounds.MINI[0], SoundCategory.PLAYERS, 0.8F, 0.5F);
		world.spawnParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 0.9, stand.getZ(), 8, 0.7, 0.3, 0.7, 0.02);
		sync(player);
		return true;
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (SynthSolo.playing(player)) {
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, SynthSounds.MINI[on ? 2 : 0], 1.0F, 1.0F);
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

	/** 좌클릭: 펼쳤으면 스타카토 리프, 아니면 미니 건반 핑거링 */
	public static boolean note(ServerWorld world, PlayerEntity player) {
		return standing(player) ? lead(world, player) : mini(world, player);
	}

	/** 들고 다닐 때 좌클릭: 미니 건반 C5→E5→G5, 앞으로 곧게 날아가는 작은 음파 구슬탄 */
	public static boolean mini(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || standing(player) || player.isUsingItem() || now < s.miniReady) {
			return false;
		}
		s.miniReady = now + SynthConfig.MINI_INTERVAL;
		Inspect.cancel(player);
		int i = s.mini;
		s.mini = (i + 1) % SynthSounds.MINI.length;
		play(world, player, SynthSounds.MINI[i], 1.5F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SYNTH_PRESS);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			Vec3d at = player.getEyePos().add(player.getRotationVec(1.0F).multiply(1.2)).add(0.0, -0.4, 0.0);
			world.spawnParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, i / 3.0);
			sync(player);
			return true;
		}
		shoot(world, player, player.getRotationVec(1.0F), SynthConfig.MINI_SPEED, SynthConfig.MINI_RANGE,
				SynthConfig.MINI_RADIUS, SynthConfig.MINI_DAMAGE, 1, false);
		sync(player);
		return true;
	}

	/** 펼쳐서 좌클릭: A4→C5→E5→A5 스타카토 리프. 4번째 음은 강화 구슬탄 (크게 터지고 공명 2겹). */
	public static boolean lead(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || player.isUsingItem() || now - s.lastNote < SynthConfig.LEAD_INTERVAL) {
			return false;
		}
		if (now - s.lastNote > SynthConfig.LEAD_KEEP) {
			s.lead = 0;
		}
		Inspect.cancel(player);
		s.lastNote = now;
		int i = s.lead;
		s.lead = (i + 1) % SynthSounds.LEAD.length;
		boolean power = i == SynthSounds.LEAD.length - 1;
		play(world, player, SynthSounds.LEAD[i], power ? 2.0F : 1.6F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SYNTH_LEAD + i);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, power ? 3.0F : 1.6F);
			sync(player);
			return true;
		}
		shoot(world, player, player.getRotationVec(1.0F), SynthConfig.LEAD_SPEED, SynthConfig.LEAD_RANGE,
				power ? SynthConfig.POWER_RADIUS : SynthConfig.LEAD_RADIUS,
				power ? SynthConfig.POWER_DAMAGE : SynthConfig.LEAD_DAMAGE, power ? 2 : 1, power);
		if (power) {
			WaveFx.ring(world, floor(player).add(0.0, 0.12, 0.0), 0.6F, 5.0F, 8, new Quaternionf());
		}
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭 (펼쳐서)

	/** 우클릭 탭: 코드 스탭. 앞쪽 부채꼴로 구슬탄 5발을 쏘고, 들은 파티원은 바로 크게 회복된다. */
	public static boolean stab(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.stabReady) {
			return false;
		}
		s.stabReady = now + SynthConfig.STAB_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, SynthSounds.CHORD_STAB, 2.2F, 1.0F);
		Instruments.heal(world, player, SynthConfig.HEAL_STAB, true);
		GuitarSkills.anim(player, GuitarAnim.SYNTH_STAB);
		Vec3d home = floor(player);
		WaveFx.ring(world, home.add(0.0, 1.0, 0.0), 0.8F, 6.0F, 8, new Quaternionf());
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 3.5F);
			sync(player);
			return true;
		}
		fan(world, player, SynthConfig.STAB_SHOTS, SynthConfig.STAB_SPREAD, SynthConfig.STAB_RADIUS,
				SynthConfig.STAB_DAMAGE, false);
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 글리산도. 둘레의 적이 느려지고 공명 에너지(스택)가 쌓인다. */
	public static void gliss(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || !standing(player) || heldTicks < SynthConfig.TAP_TICKS) {
			return;
		}
		int t = heldTicks - SynthConfig.TAP_TICKS;
		State s = state(player);
		if (t == 0) {
			s.pulses = 0;
			Inspect.cancel(player);
		}
		if (t % 20 == 0) {
			Instruments.hum(world, player, SynthSounds.GLISSANDO, 1.5F, 1.0F, healOf(SynthSounds.GLISSANDO));
		}
		if (t % SynthConfig.GLISS_INTERVAL != 0) {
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
		WaveFx.ring(world, home.add(0.0, 0.2 + (s.pulses % 4) * 0.4, 0.0), (float) SynthConfig.GLISS_RADIUS * 2.0F, 1.0F,
				5, new Quaternionf());
		for (LivingEntity target : GuitarSkills.targets(world, player, home, SynthConfig.GLISS_RADIUS)) {
			if (strike(world, player, target, SynthConfig.GLISS_DAMAGE, s.pulses % 2 == 0 ? 1 : 0)) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
			}
		}
	}

	/** 우클릭을 떼는 순간: 모은 공명을 광역 순백 충격파로 내보낸다 (오래 훑을수록 세다). */
	public static int drop(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = GuitarSkills.now(world);
		if (!holding(player) || !standing(player) || now < s.dropReady) {
			return 0;
		}
		s.dropReady = now + SynthConfig.DROP_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, SynthSounds.DROP, 2.4F, 1.0F);
		GuitarSkills.anim(player, GuitarAnim.SYNTH_DROP);
		int pulses = s.pulses;
		s.pulses = 0;
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 4.5F);
			return 0;
		}
		Vec3d home = floor(player);
		float damage = Math.min(SynthConfig.DROP_MAX_DAMAGE, SynthConfig.DROP_DAMAGE * (1.0F + pulses * SynthConfig.DROP_PER_PULSE));
		WaveFx.burst(world, home.add(0.0, 1.0, 0.0), SynthConfig.DROP_RADIUS * 0.55, 7, true);
		WaveFx.ring(world, home.add(0.0, 0.12, 0.0), 1.0F, (float) SynthConfig.DROP_RADIUS * 2.4F, 14, new Quaternionf());
		WaveFx.ring(world, home.add(0.0, 1.2, 0.0), 0.8F, (float) SynthConfig.DROP_RADIUS * 1.8F, 12,
				new Quaternionf().rotationX((float) (Math.PI / 2)));
		world.spawnParticles(ParticleTypes.END_ROD, home.x, home.y + 0.5, home.z, 28, 2.4, 0.3, 2.4, 0.1);
		int hits = 0;
		for (LivingEntity target : GuitarSkills.targets(world, player, home.add(0.0, 0.9, 0.0), SynthConfig.DROP_RADIUS)) {
			if (strike(world, player, target, damage, 1)) {
				GuitarSkills.push(target, home, SynthConfig.DROP_KNOCKBACK);
				target.addVelocity(0.0, 0.4, 0.0);
				target.velocityModified = true;
				hits++;
			}
		}
		return hits;
	}

	// ------------------------------------------------------------------ 구슬탄

	/** 시선 방향 dir 으로 구슬탄 하나 */
	static void shoot(ServerWorld world, PlayerEntity player, Vec3d dir, double speed, int range, double radius,
			float damage, int stacks, boolean power) {
		Vec3d d = dir.normalize();
		Vec3d start = player.getEyePos().add(d.multiply(0.9)).add(0.0, -0.35, 0.0);
		Shot shot = new Shot(world, player, start, d.multiply(speed), range, radius, damage, stacks, power);
		shot.aim = GuitarSkills.aimed(world, player, speed * range);
		shot.fx = WaveFx.bolt(world, start, range + 2);
		SHOTS.add(shot);
		world.spawnParticles(ParticleTypes.END_ROD, start.x, start.y, start.z, power ? 8 : 4, 0.08, 0.08, 0.08, 0.06);
	}

	/** 시선 둘레 부채꼴로 count 발 (spread 도 간격) */
	static void fan(ServerWorld world, PlayerEntity player, int count, float spread, double radius, float damage,
			boolean power) {
		float yaw = player.getYaw();
		float pitch = Math.max(-20.0F, Math.min(20.0F, player.getPitch()));
		for (int k = 0; k < count; k++) {
			float a = (k - (count - 1) / 2.0F) * spread;
			shoot(world, player, Vec3d.fromPolar(pitch, yaw + a), SynthConfig.LEAD_SPEED, SynthConfig.LEAD_RANGE,
					radius, damage, 1, power);
		}
	}

	private static void fly(Shot shot) {
		shot.age++;
		Vec3d from = shot.pos;
		Vec3d to = from.add(shot.step);
		BlockHitResult wall = shot.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, shot.owner));
		if (wall.getType() == HitResult.Type.BLOCK) {
			to = wall.getPos();
		}
		LivingEntity struck = firstAlong(shot, from, to);
		if (struck != null) {
			explode(shot, struck.getPos().add(0.0, struck.getHeight() * 0.5, 0.0), struck);
			return;
		}
		shot.pos = to;
		if (shot.fx != null) {
			shot.fx.pos = to;
		}
		shot.world.spawnParticles(WaveFx.PALE, to.x, to.y, to.z, shot.power ? 3 : 1, 0.05, 0.05, 0.05, 0.0);
		if (wall.getType() == HitResult.Type.BLOCK || shot.age >= shot.range || !shot.owner.isAlive()) {
			explode(shot, to, null);
		}
	}

	private static void explode(Shot shot, Vec3d at, LivingEntity direct) {
		SHOTS.remove(shot);
		if (shot.fx != null) {
			shot.fx.kill();
		}
		WaveFx.burst(shot.world, at, shot.radius * (shot.power ? 0.8 : 0.6), shot.power ? 5 : 3, shot.power);
		if (shot.power) {
			WaveFx.ring(shot.world, at, 0.5F, (float) shot.radius * 2.4F, 8, new Quaternionf());
		}
		for (LivingEntity target : GuitarSkills.targets(shot.world, shot.owner, at, shot.radius, direct)) {
			strike(shot.world, shot.owner, target, shot.damage * (target == direct || shot.power ? 1.0F : 0.6F), shot.stacks);
		}
	}

	private static LivingEntity firstAlong(Shot shot, Vec3d from, Vec3d to) {
		Box box = new Box(from, to).expand(0.6);
		return shot.world.getEntitiesByClass(LivingEntity.class, box,
						e -> GuitarSkills.isFoe(shot.owner, e) || (e == shot.aim && e.isAlive())).stream()
				.filter(e -> e.getBoundingBox().expand(0.3).raycast(from, to).isPresent())
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(from))).orElse(null);
	}

	// ------------------------------------------------------------------ 공통

	/** 신디사이저로 때린다: 맞으면 공명 스택 (일렉기타·베이스가 터뜨린다) */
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
		SynthStandEntity stand = stand(player);
		return stand != null ? stand.getPos() : player.getPos();
	}

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == SynthSounds.GLISSANDO) {
			return SynthConfig.HEAL_GLISS;
		}
		if (sound == SynthSounds.DROP || sound == SynthSounds.CHECK) {
			return SynthConfig.HEAL_BIG;
		}
		if (sound == SynthSounds.SOLO || sound == SynthSounds.CHORD_STAB) {
			return 0.0F; // 코드 스탭은 따로 크게, 솔로는 마디마다
		}
		return SynthConfig.HEAL_NOTE;
	}

	/** 화면 표시 갱신 (flags 32 = 신디사이저, 16 = 펼침) */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = GuitarSkills.now(self.getServerWorld());
		boolean on = standing(player);
		boolean flowing = now - s.lastNote <= SynthConfig.LEAD_KEEP;
		int next = on ? (flowing ? s.lead : 0) : s.mini;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, SynthConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(next, on && flowing ? s.lead : 0,
				(performing(player) ? 2 : 0) | 32 | (on ? 16 : 0), Math.max(0, s.stabReady - now),
				Math.max(0, soloReady(player, performing(player)) - now), playing));
	}

	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + SynthConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + SynthConfig.SOLO_TICKS) : now + SynthConfig.SOLO_COOLDOWN;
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

	public static void clear() {
		SHOTS.clear();
	}
}
