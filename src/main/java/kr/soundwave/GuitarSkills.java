package kr.soundwave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import kr.soundwave.party.Party;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 좌클릭 파워코드, 우클릭 피치 하모닉스 / 팜 뮤트 / 초크 벤딩, 연주 텐션 */
public final class GuitarSkills {
	public static final RegistryKey<DamageType> SONIC = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, SoundwaveMod.id("sonic"));
	/** 방어구를 무시하는 공명 폭발 */
	public static final RegistryKey<DamageType> RESONANCE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, SoundwaveMod.id("resonance"));

	/** 플레이어마다의 연주 상태 */
	public static final class State {
		public int chord;
		public int tension;
		public boolean octave;
		int lastChord = -10000;
		int pinchReady;
		int chokeReady;
		/** 전투 솔로를 다시 칠 수 있는 틱 (모드를 바꿔도 줄지 않는다) */
		int soloReady;
		/** 공연 솔로(음악만)를 다시 칠 수 있는 틱 */
		int stageReady;
		int soloStart = -1;
	}

	private static final class Bolt {
		final ServerWorld world;
		final PlayerEntity owner;
		Vec3d pos;
		final Vec3d step;
		int age;
		WaveFx.Fx fx;
		/** 쏠 때 조준한 대상: 가축·주민이어도 맞는다. */
		LivingEntity aim;

		Bolt(ServerWorld world, PlayerEntity owner, Vec3d pos, Vec3d step) {
			this.world = world;
			this.owner = owner;
			this.pos = pos;
			this.step = step;
		}
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Bolt> BOLTS = new ArrayList<>();

	private GuitarSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GuitarSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			BOLTS.clear();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static State state(PlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	static int now(ServerWorld world) {
		return world.getServer().getTicks();
	}

	public static boolean holding(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR);
	}

	/** 손에 든 기타가 공연 모드인가: 피해 없이 음악과 빛만 */
	public static boolean performing(PlayerEntity player) {
		return holding(player) && DistortionGuitarItem.performance(player.getMainHandStack());
	}

	/** [J] 공연 모드 ↔ 전투 모드 */
	public static boolean toggleMode(ServerWorld world, PlayerEntity player) {
		if (!holding(player)) {
			return false;
		}
		if (OverdriveSolo.playing(player)) { // 솔로 도중에는 바꿀 수 없다 (시작할 때의 모드로 끝까지 친다)
			player.sendMessage(Text.translatable("message.soundwave.mode_locked").formatted(Formatting.GRAY), true);
			return false;
		}
		boolean on = !DistortionGuitarItem.performance(player.getMainHandStack());
		DistortionGuitarItem.setPerformance(player.getMainHandStack(), on);
		player.sendMessage(Text.translatable(on ? "message.soundwave.performance" : "message.soundwave.battle")
				.formatted(on ? Formatting.AQUA : Formatting.RED), true);
		play(world, player, GuitarSounds.POWER_CHORDS[on ? 2 : 0], 0.7F, 1.0F);
		sync(player);
		return true;
	}

	/** 공연 모드의 빛: 기타에서 하얀 고리가 가볍게 퍼지고 반짝임이 흩날린다 (아무도 다치지 않는다). */
	static void stage(ServerWorld world, PlayerEntity player, float size) {
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d at = player.getPos().add(look.x * 0.5, 1.0, look.z * 0.5);
		WaveFx.ring(world, at, 0.4F, size, 8, new org.joml.Quaternionf());
		world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, (int) (4 + size * 2), 0.4, 0.4, 0.4, 0.04);
		world.spawnParticles(ParticleTypes.NOTE, at.x, at.y + 1.2, at.z, 1, 0.5, 0.2, 0.5, world.random.nextDouble());
	}

	// ------------------------------------------------------------------ 좌클릭

	/** 좌클릭: E5→G5→A5→C5→D5→B5 순서로 파워코드를 치고, 시선 앞에 하얀 음파 구슬을 터뜨린다. */
	public static boolean chord(ServerWorld world, PlayerEntity player) {
		if (!holding(player) || player.isUsingItem()) {
			return false;
		}
		State s = state(player);
		int now = now(world);
		if (now - s.lastChord < GuitarConfig.CHORD_INTERVAL) {
			return false;
		}
		if (now - s.lastChord > GuitarConfig.TENSION_KEEP) { // 흐름이 끊기면 처음 코드부터
			s.tension = 0;
			s.chord = 0;
			s.octave = false;
		}
		Inspect.cancel(player);
		s.lastChord = now;
		s.tension = Math.min(GuitarConfig.MAX_TENSION, s.tension + 1);
		int index = s.chord;
		boolean octave = s.octave && index == 0;
		s.octave = index == GuitarSounds.POWER_CHORDS.length - 1;
		s.chord = (index + 1) % GuitarSounds.POWER_CHORDS.length;

		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			play(world, player, GuitarSounds.POWER_CHORDS[index], octave ? 2.0F : 1.6F, 1.0F);
			stage(world, player, octave ? 5.0F : 2.4F);
			anim(player, octave ? GuitarAnim.STRUM_BIG : GuitarAnim.STRUM);
			sync(player);
			return true;
		}
		double radius = (octave ? GuitarConfig.OCTAVE_RADIUS : GuitarConfig.CHORD_RADIUS)
				+ s.tension * GuitarConfig.TENSION_RADIUS;
		float damage = (octave ? GuitarConfig.OCTAVE_DAMAGE : GuitarConfig.CHORD_DAMAGE)
				* (1.0F + s.tension * GuitarConfig.TENSION_DAMAGE);
		Vec3d center = aimPoint(world, player, octave ? 4.2 : GuitarConfig.CHORD_DISTANCE);
		LivingEntity aim = aimed(world, player, (octave ? 4.2 : GuitarConfig.CHORD_DISTANCE) + radius);
		play(world, player, GuitarSounds.POWER_CHORDS[index], octave ? 2.4F : 1.6F, 1.0F);
		WaveFx.burst(world, center, radius, octave ? 7 : 4, octave);
		float knock = octave ? GuitarConfig.OCTAVE_KNOCKBACK : GuitarConfig.CHORD_KNOCKBACK;
		for (LivingEntity target : targets(world, player, center, radius, aim)) {
			if (hit(world, player, target, SONIC, damage)) {
				push(target, player.getPos(), knock);
				Resonance.add(target, octave ? 2 : 1);
			}
		}
		anim(player, octave ? GuitarAnim.STRUM_BIG : GuitarAnim.STRUM);
		sync(player);
		return true;
	}

	// ------------------------------------------------------------------ 우클릭

	/** 우클릭 탭: 피치 하모닉스. 날카로운 고음과 함께 고밀도 음파 구슬탄을 쏜다. */
	public static boolean pinch(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = now(world);
		if (!holding(player) || now < s.pinchReady) {
			return false;
		}
		s.pinchReady = now + GuitarConfig.PINCH_COOLDOWN;
		Inspect.cancel(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			play(world, player, GuitarSounds.PINCH_HARMONIC, 1.8F, 1.0F);
			stage(world, player, 1.6F);
			anim(player, GuitarAnim.PINCH);
			sync(player);
			return true;
		}
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d start = player.getEyePos().add(look.multiply(0.8)).add(0.0, -0.25, 0.0);
		Bolt bolt = new Bolt(world, player, start, look.multiply(GuitarConfig.PINCH_SPEED));
		bolt.aim = aimed(world, player, GuitarConfig.PINCH_SPEED * GuitarConfig.PINCH_RANGE);
		bolt.fx = WaveFx.bolt(world, start, GuitarConfig.PINCH_RANGE + 2);
		BOLTS.add(bolt);
		play(world, player, GuitarSounds.PINCH_HARMONIC, 1.8F, 1.0F);
		world.spawnParticles(ParticleTypes.END_ROD, start.x, start.y, start.z, 6, 0.1, 0.1, 0.1, 0.08);
		anim(player, GuitarAnim.PINCH);
		sync(player);
		return true;
	}

	/** 우클릭을 누르고 있는 동안: 일정 박자로 "찹!" 팜 뮤트 리프. 앞쪽 곳곳에 작은 음파 구슬이 터진다. */
	public static void chug(ServerWorld world, PlayerEntity player, int heldTicks) {
		if (!holding(player) || heldTicks < GuitarConfig.TAP_TICKS
				|| (heldTicks - GuitarConfig.TAP_TICKS) % GuitarConfig.CHUG_INTERVAL != 0) {
			return;
		}
		int beat = (heldTicks - GuitarConfig.TAP_TICKS) / GuitarConfig.CHUG_INTERVAL;
		Inspect.cancel(player);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			play(world, player, GuitarSounds.PALM_MUTE_CHUG, 1.3F, 0.96F + world.random.nextFloat() * 0.08F);
			if (beat % 2 == 0) {
				stage(world, player, 1.2F);
			}
			return;
		}
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d side = new Vec3d(-look.z, 0.0, look.x).normalize();
		double reach = 2.2 + (beat % 3) * 1.4 + world.random.nextDouble() * 0.6;
		double lateral = (beat % 2 == 0 ? 1 : -1) * (0.6 + world.random.nextDouble() * 0.9);
		Vec3d spot = aimPoint(world, player, Math.min(reach, GuitarConfig.CHUG_REACH)).add(side.multiply(lateral));
		play(world, player, GuitarSounds.PALM_MUTE_CHUG, 1.3F, 0.96F + world.random.nextFloat() * 0.08F);
		WaveFx.burst(world, spot, GuitarConfig.CHUG_RADIUS, 2, false);
		LivingEntity aim = aimed(world, player, GuitarConfig.CHUG_REACH + 1.0);
		for (LivingEntity target : targets(world, player, spot, GuitarConfig.CHUG_RADIUS, aim)) {
			if (hit(world, player, target, SONIC, GuitarConfig.CHUG_DAMAGE)) {
				push(target, player.getPos(), 0.15F);
				Resonance.add(target, 1);
			}
		}
	}

	/** 우클릭을 떼는 순간: 초크 벤딩. 범위 안 모든 적의 공명 스택이 하얀 구체 폭발로 한꺼번에 터진다. */
	public static int choke(ServerWorld world, PlayerEntity player) {
		State s = state(player);
		int now = now(world);
		if (!holding(player) || now < s.chokeReady) {
			return 0;
		}
		s.chokeReady = now + GuitarConfig.CHOKE_COOLDOWN;
		Inspect.cancel(player);
		play(world, player, GuitarSounds.CHOKE_BEND, 1.8F, 1.0F);
		anim(player, GuitarAnim.BEND);
		if (DistortionGuitarItem.performance(player.getMainHandStack())) {
			stage(world, player, 3.0F);
			return 0;
		}
		int popped = detonate(world, player, player.getPos(), GuitarConfig.CHOKE_RANGE, 0.0F);
		WaveFx.ring(world, player.getPos().add(0.0, 1.0, 0.0), 1.0F, (float) GuitarConfig.CHOKE_RANGE * 2.0F, 10,
				new org.joml.Quaternionf());
		return popped;
	}

	/** 반경 안의 공명 스택을 모두 터뜨린다: 스택당 방어구 무시 피해 + 스택 수만큼 큰 구체 */
	static int detonate(ServerWorld world, PlayerEntity player, Vec3d center, double range, float bonus) {
		int popped = 0;
		for (LivingEntity target : targets(world, player, center, range)) {
			int stacks = Resonance.consume(target);
			if (stacks <= 0) {
				continue;
			}
			Vec3d at = target.getPos().add(0.0, target.getHeight() * 0.5, 0.0);
			WaveFx.burst(world, at, 1.0 + stacks * 0.35, 3, stacks >= GuitarConfig.MAX_RESONANCE);
			hit(world, player, target, RESONANCE, stacks * GuitarConfig.RESONANCE_BURST + bonus);
			push(target, center, 0.25F + stacks * 0.08F);
			popped++;
		}
		return popped;
	}

	private static void tick(MinecraftServer server) {
		for (Bolt bolt : List.copyOf(BOLTS)) {
			bolt.age++;
			Vec3d from = bolt.pos;
			Vec3d to = from.add(bolt.step);
			BlockHitResult wall = bolt.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
					RaycastContext.FluidHandling.NONE, bolt.owner));
			if (wall.getType() == HitResult.Type.BLOCK) {
				to = wall.getPos();
			}
			LivingEntity struck = firstAlong(bolt.world, bolt.owner, from, to, bolt.aim);
			if (struck != null) {
				explodeBolt(bolt, struck.getPos().add(0.0, struck.getHeight() * 0.5, 0.0), struck);
				continue;
			}
			bolt.pos = to;
			if (bolt.fx != null) {
				bolt.fx.pos = to;
			}
			bolt.world.spawnParticles(WaveFx.PALE, to.x, to.y, to.z, 2, 0.05, 0.05, 0.05, 0.0);
			if (wall.getType() == HitResult.Type.BLOCK || bolt.age >= GuitarConfig.PINCH_RANGE) {
				explodeBolt(bolt, to, null);
			}
		}
	}

	private static void explodeBolt(Bolt bolt, Vec3d at, LivingEntity direct) {
		BOLTS.remove(bolt);
		if (bolt.fx != null) {
			bolt.fx.kill();
		}
		WaveFx.burst(bolt.world, at, GuitarConfig.PINCH_RADIUS, 3, false);
		for (LivingEntity target : targets(bolt.world, bolt.owner, at, GuitarConfig.PINCH_RADIUS, direct)) {
			if (hit(bolt.world, bolt.owner, target, SONIC, GuitarConfig.PINCH_DAMAGE * (target == direct ? 1.0F : 0.6F))) {
				Resonance.add(target, target == direct ? GuitarConfig.MAX_RESONANCE : 2);
			}
		}
		if (direct != null && Resonance.stacks(direct) < GuitarConfig.MAX_RESONANCE && direct.isAlive()) {
			Resonance.add(direct, GuitarConfig.MAX_RESONANCE);
		}
	}

	private static LivingEntity firstAlong(ServerWorld world, PlayerEntity owner, Vec3d from, Vec3d to, LivingEntity aim) {
		Box box = new Box(from, to).expand(0.6);
		return world.getEntitiesByClass(LivingEntity.class, box, e -> isFoe(owner, e) || (e == aim && e.isAlive())).stream()
				.filter(e -> e.getBoundingBox().expand(0.35).raycast(from, to).isPresent())
				.min(Comparator.comparingDouble(e -> e.squaredDistanceTo(from))).orElse(null);
	}

	// ------------------------------------------------------------------ 공통

	/** 시선 앞 distance 블록 (벽에 막히면 그 앞) */
	static Vec3d aimPoint(ServerWorld world, PlayerEntity player, double distance) {
		Vec3d eye = player.getEyePos();
		Vec3d end = eye.add(player.getRotationVec(1.0F).multiply(distance));
		BlockHitResult hit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		Vec3d at = hit.getType() == HitResult.Type.BLOCK ? hit.getPos().subtract(player.getRotationVec(1.0F).multiply(0.4)) : end;
		return at.add(0.0, -0.3, 0.0);
	}

	/**
	 * 범위 폭발이 저절로 휩쓰는 상대: 적대적인 몹, 나를 노리는 몹, 내가 방금 때린 상대.
	 * 가축·주민은 십자선으로 직접 조준해야 맞는다 (한 번 맞히면 그 뒤로는 "내가 때린 상대"라 계속 맞는다).
	 * 펫·친구(같은 팀, PvP 꺼짐)는 다치지 않는다.
	 */
	public static boolean isFoe(PlayerEntity owner, Entity e) {
		if (!(e instanceof LivingEntity target) || target == owner || !target.isAlive() || target.isSpectator()
				|| target instanceof ArmorStandEntity || owner.isTeammate(target) || Party.allies(owner, target)) {
			return false;
		}
		if (target instanceof TameableEntity pet && pet.isOwner(owner)) {
			return false;
		}
		if (target instanceof PlayerEntity other) {
			return (other == owner.getAttacking() || other == owner.getAttacker()) && owner.shouldDamagePlayer(other);
		}
		return target instanceof Monster || target == owner.getAttacking() || target == owner.getAttacker()
				|| (target instanceof MobEntity mob && mob.getTarget() == owner);
	}

	/** 조준한 대상(aim)은 가축·주민 같은 친화적인 몹이어도 범위 안에 있으면 함께 맞는다. */
	static List<LivingEntity> targets(ServerWorld world, PlayerEntity owner, Vec3d center, double radius,
			LivingEntity aim) {
		List<LivingEntity> list = new ArrayList<>(targets(world, owner, center, radius));
		if (aim != null && aim.isAlive() && !list.contains(aim)
				&& aim.getBoundingBox().getCenter().distanceTo(center) <= radius + aim.getWidth() + 0.5) {
			list.add(aim);
		}
		return list;
	}

	/** 십자선이 가리키는 생물 (벽 너머는 아님). 나, 같은 팀, 내 펫, 갑옷 거치대, PvP 가 꺼진 플레이어는 빼고 무엇이든 */
	static LivingEntity aimed(ServerWorld world, PlayerEntity player, double range) {
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVec(1.0F);
		Vec3d end = eye.add(look.multiply(range));
		BlockHitResult wall = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
		if (wall.getType() == HitResult.Type.BLOCK) {
			end = wall.getPos();
		}
		Box box = player.getBoundingBox().stretch(look.multiply(range)).expand(1.0);
		EntityHitResult hit = ProjectileUtil.raycast(player, eye, end, box,
				e -> e instanceof LivingEntity living && canAim(player, living), range * range);
		return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
	}

	static boolean canAim(PlayerEntity owner, LivingEntity target) {
		if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStandEntity
				|| owner.isTeammate(target) || (target instanceof TameableEntity pet && pet.isOwner(owner))
				|| Party.allies(owner, target)) {
			return false;
		}
		return !(target instanceof PlayerEntity other) || owner.shouldDamagePlayer(other);
	}

	static List<LivingEntity> targets(ServerWorld world, PlayerEntity owner, Vec3d center, double radius) {
		Box box = new Box(center, center).expand(radius + 1.0);
		double r2 = radius * radius;
		return world.getEntitiesByClass(LivingEntity.class, box, e -> isFoe(owner, e)
				&& e.getBoundingBox().getCenter().squaredDistanceTo(center) <= r2 + e.getWidth() * e.getWidth());
	}

	static boolean hit(ServerWorld world, PlayerEntity owner, LivingEntity target, RegistryKey<DamageType> type,
			float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type), owner);
		target.timeUntilRegen = 0;
		if (!target.damage(world, source, amount)) {
			return false;
		}
		owner.onAttacking(target);
		return true;
	}

	static void push(LivingEntity target, Vec3d from, float strength) {
		double dx = from.x - target.getX();
		double dz = from.z - target.getZ();
		if (dx * dx + dz * dz < 1.0E-4) {
			dx = target.getRandom().nextDouble() - 0.5;
			dz = target.getRandom().nextDouble() - 0.5;
		}
		target.takeKnockback(strength, dx, dz);
	}

	/** 기타 소리: 소리마다 들은 파티원이 회복되는 양 (솔로는 박자마다 따로) */
	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		Instruments.play(world, player, sound, volume, pitch, healOf(sound));
	}

	static float healOf(SoundEvent sound) {
		if (sound == GuitarSounds.PALM_MUTE_CHUG) {
			return GuitarConfig.HEAL_CHUG;
		}
		if (sound == GuitarSounds.CHOKE_BEND || sound == GuitarSounds.CHECK_STRUM) {
			return GuitarConfig.HEAL_BIG;
		}
		if (sound == GuitarSounds.OVERDRIVE_SOLO) {
			return 0.0F;
		}
		return GuitarConfig.HEAL_NOTE; // 파워코드, 하모닉스, 튜닝
	}

	/** 3인칭 연주 동작을 나와 주변 사람에게 알린다. */
	static void anim(PlayerEntity player, int anim) {
		GuitarAnimPayload payload = new GuitarAnimPayload(player.getId(), anim);
		if (player instanceof ServerPlayerEntity self && ServerPlayNetworking.canSend(self, GuitarAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, GuitarAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
	}

	/** 화면 표시 갱신 */
	static void sync(PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity self) || !ServerPlayNetworking.canSend(self, GuitarStatePayload.ID)) {
			return;
		}
		State s = state(player);
		int now = now(self.getServerWorld());
		int tension = now - s.lastChord > GuitarConfig.TENSION_KEEP ? 0 : s.tension;
		int playing = s.soloStart < 0 ? 0 : Math.max(0, GuitarConfig.SOLO_TICKS - (now - s.soloStart));
		ServerPlayNetworking.send(self, new GuitarStatePayload(tension == 0 ? 0 : s.chord, tension,
				(s.octave && tension > 0 ? 1 : 0) | (performing(player) ? 2 : 0), Math.max(0, s.pinchReady - now), Math.max(0, soloReady(player, performing(player)) - now),
				playing));
	}

	/** 솔로가 쓰는 상태 */
	/**
	 * 솔로 시작: 전투 솔로는 전투 대기(GuitarConfig.SOLO_COOLDOWN)를 건다. 공연 솔로는 음악만이라 공연 대기(솔로 길이)만 걸고,
	 * 전투 대기는 줄이지 않는다. J 로 모드를 오가도 두 대기는 그대로라 전투 솔로 대기를 건너뛸 수 없다.
	 */
	static void startSolo(PlayerEntity player, int now, boolean performance) {
		State s = state(player);
		s.soloStart = now;
		s.stageReady = now + GuitarConfig.SOLO_TICKS;
		s.soloReady = performance ? Math.max(s.soloReady, now + GuitarConfig.SOLO_TICKS) : now + GuitarConfig.SOLO_COOLDOWN;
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
